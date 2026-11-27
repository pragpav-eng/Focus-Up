package com.dailyflow.service

import com.dailyflow.domain.repository.ForegroundEvent
import com.dailyflow.domain.repository.ForegroundEventSource
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import java.time.Clock
import javax.inject.Inject

/**
 * Turns the OS usage-events log into a stream of "which package is in the foreground".
 *
 * Android offers no push callback for foreground changes to a normal app (that would need an
 * AccessibilityService, which we deliberately do not use), so this polls the event log — but gently:
 *  - every [pollIntervalMs] (default 2 s), never milliseconds;
 *  - only queries the delta since the previous poll;
 *  - skips querying entirely while the screen is off ([isPollingEnabled] = false), and catches up
 *    from the last queried time when the screen comes back;
 *  - runs only while the monitoring service runs, i.e. while a routine window is active.
 *
 * The foreground app is tracked as the set of currently-resumed activities, so a switch between two
 * activities of the same app (B resumed, then A paused) is not mistaken for leaving the app.
 */
class AppUsageMonitor @Inject constructor(
    private val source: ForegroundEventSource,
    private val clock: Clock,
) {
    /** Emits the foreground package whenever it changes; null = no app (e.g. all paused). */
    fun foregroundApps(
        pollIntervalMs: Long = POLL_INTERVAL_MS,
        idleIntervalMs: Long = IDLE_INTERVAL_MS,
        isPollingEnabled: () -> Boolean = { true },
    ): Flow<String?> = flow {
        // Insertion-ordered: last entry = most recently resumed activity.
        val resumed = LinkedHashMap<String, String>() // "pkg/class" -> pkg
        // The current app may have been in front for a long time with no new event, so look back.
        var from = clock.millis() - INITIAL_LOOKBACK_MS
        var last: String? = null
        var first = true

        while (true) {
            if (isPollingEnabled()) {
                val to = clock.millis()
                source.query(from, to).forEach { e -> apply(resumed, e) }
                from = to
                val foreground = resumed.values.lastOrNull()
                if (first || foreground != last) {
                    DfLog.d(LogTags.MONITOR, "foreground=$foreground")
                    first = false
                    last = foreground
                    emit(foreground)
                }
                delay(pollIntervalMs)
            } else {
                delay(idleIntervalMs)
            }
        }
    }

    private fun apply(resumed: MutableMap<String, String>, e: ForegroundEvent) {
        val key = "${e.packageName}/${e.className}"
        when (e) {
            is ForegroundEvent.Resumed -> { resumed.remove(key); resumed[key] = e.packageName }
            is ForegroundEvent.Paused -> resumed.remove(key)
        }
    }

    companion object {
        const val POLL_INTERVAL_MS = 2_000L
        const val IDLE_INTERVAL_MS = 5_000L
        const val INITIAL_LOOKBACK_MS = 2 * 60 * 60 * 1_000L
    }
}
