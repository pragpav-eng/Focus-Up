package com.dailyflow.service

import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.ServiceCompat
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Foreground service that runs ONLY while an enabled routine (with selected apps) is inside its time
 * window and the required accesses are granted. Declared as foregroundServiceType="specialUse" (no
 * standard type fits "watch which app is in front to show a reminder"). It stops itself as soon as
 * monitoring is no longer needed, so it is not a permanent background process.
 */
@AndroidEntryPoint
class RoutineMonitorService : Service() {

    @Inject lateinit var engine: ReminderEngine
    @Inject lateinit var usageMonitor: AppUsageMonitor
    @Inject lateinit var overlay: OverlayManager
    @Inject lateinit var coordinator: MonitoringCoordinator
    @Inject lateinit var state: MonitoringState

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var job: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // Must run promptly after startForegroundService(), every time.
        if (!enterForeground()) {
            stopSelf()
            return START_NOT_STICKY
        }
        if (job?.isActive != true) {
            state.setRunning(true)
            job = scope.launch { runMonitoring() }
            DfLog.i(LogTags.SERVICE, "Monitoring service started")
        }
        return START_STICKY
    }

    private fun enterForeground(): Boolean = try {
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
        } else {
            0 // types only exist from API 29 and are only enforced from API 34
        }
        ServiceCompat.startForeground(this, Notifications.MONITORING_ID, Notifications.monitoring(this), type)
        true
    } catch (e: RuntimeException) {
        // e.g. ForegroundServiceStartNotAllowedException, or the type/permission check failing.
        DfLog.e(LogTags.SERVICE, "startForeground failed", e)
        false
    }

    private suspend fun runMonitoring() {
        try {
            if (!coordinator.shouldMonitorNow()) {
                stopSelf()
                return
            }
            val power = getSystemService(PowerManager::class.java)
            coroutineScope {
                // Watchdog: stop when the window ends or an access is revoked.
                launch {
                    ticks(WATCHDOG_TICK_MS).collect {
                        if (!coordinator.shouldMonitorNow()) {
                            DfLog.i(LogTags.SERVICE, "No longer needed; stopping")
                            coordinator.cleanup()
                            stopSelf()
                        }
                    }
                }
                engine.run(
                    foreground = usageMonitor.foregroundApps(isPollingEnabled = { power.isInteractive }),
                    ticks = ticks(ENGINE_TICK_MS),
                    presenter = overlay,
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            DfLog.e(LogTags.SERVICE, "Monitoring failed", e)
            stopSelf()
        }
    }

    private fun ticks(periodMs: Long): Flow<Unit> = flow {
        while (true) {
            delay(periodMs)
            emit(Unit)
        }
    }

    override fun onDestroy() {
        scope.cancel()
        overlay.hide()
        state.setRunning(false)
        DfLog.i(LogTags.SERVICE, "Monitoring service destroyed")
        super.onDestroy()
    }

    private companion object {
        /** Re-evaluates reminders (window start, snooze expiry, window end): short so 2-minute routines are not missed. */
        const val ENGINE_TICK_MS = 10_000L
        const val WATCHDOG_TICK_MS = 30_000L
    }
}
