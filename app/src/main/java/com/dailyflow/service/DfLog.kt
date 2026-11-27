package com.dailyflow.service

import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import androidx.core.content.FileProvider
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.Executors

/**
 * DailyFlow logger: writes to Logcat AND to a rotating file (files/logs/dailyflow.log, ~1 MB x 2),
 * so problems can be read later without a computer attached. Share it from Settings > Diagnostics,
 * or: adb exec-out run-as com.dailyflow cat files/logs/dailyflow.log
 * Contains only routine titles, package names and event timings; never leaves the device unless you share it.
 */
object DfLog {
    private const val MAX_BYTES = 1_000_000L
    private var dir: File? = null
    private val io = Executors.newSingleThreadExecutor { r -> Thread(r, "DfLog").apply { isDaemon = true } }
    private val format get() = SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.US)

    fun init(context: Context) {
        dir = File(context.filesDir, "logs").apply { mkdirs() }
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, e ->
            write("E", "DailyFlow.Crash", "Uncaught exception on ${thread.name}: ${Log.getStackTraceString(e)}", sync = true)
            previous?.uncaughtException(thread, e)
        }
        i("DailyFlow.App", "Process start. app=${context.packageName} sdk=${Build.VERSION.SDK_INT} device=${Build.MANUFACTURER} ${Build.MODEL}")
    }

    fun d(tag: String, msg: String) { Log.d(tag, msg); write("D", tag, msg) }
    fun i(tag: String, msg: String) { Log.i(tag, msg); write("I", tag, msg) }
    fun w(tag: String, msg: String, t: Throwable? = null) {
        Log.w(tag, msg, t); write("W", tag, msg + t.trace())
    }
    fun e(tag: String, msg: String, t: Throwable? = null) {
        Log.e(tag, msg, t); write("E", tag, msg + t.trace())
    }

    private fun Throwable?.trace() = if (this == null) "" else "\n" + Log.getStackTraceString(this)

    private fun write(level: String, tag: String, msg: String, sync: Boolean = false) {
        val folder = dir ?: return
        val line = "${format.format(Date())} $level/$tag: $msg\n"
        val task = Runnable {
            try {
                val file = File(folder, "dailyflow.log")
                if (file.length() > MAX_BYTES) file.renameTo(File(folder, "dailyflow.log.1"))
                file.appendText(line)
            } catch (_: Exception) {
                // Logging must never crash the app.
            }
        }
        if (sync) task.run() else io.execute(task)
    }

    fun logFile(context: Context) = File(File(context.filesDir, "logs"), "dailyflow.log")

    fun clear(context: Context) {
        io.execute { File(context.filesDir, "logs").listFiles()?.forEach { it.delete() } }
    }

    /** Share-sheet intent for the log file (via FileProvider), or null if nothing has been logged yet. */
    fun shareIntent(context: Context): Intent? {
        val file = logFile(context).takeIf { it.exists() && it.length() > 0 } ?: return null
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.logs", file)
        return Intent.createChooser(
            Intent(Intent.ACTION_SEND)
                .setType("text/plain")
                .putExtra(Intent.EXTRA_STREAM, uri)
                .putExtra(Intent.EXTRA_SUBJECT, "Focus Up log")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION),
            "Share Focus Up log",
        )
    }
}
