package com.dailyflow.domain.repository

import com.dailyflow.domain.model.MonitoringReadiness
import java.time.Instant

/** Schedules the single "next routine activation" alarm. */
interface ActivationAlarmScheduler {
    /** Replaces any pending alarm; null cancels it. Returns true if the alarm is exact. */
    fun schedule(at: Instant?): Boolean
}

/** Starts/stops the foreground monitoring service. */
interface MonitorServiceController {
    /** Returns false if Android refused (e.g. background-start restriction). */
    fun start(): Boolean
    fun stop()
}

/** Reads the current state of special accesses from the system. */
interface SystemAccessChecker {
    fun readiness(): MonitoringReadiness
}

/** A foreground transition of an app, as reported by the OS usage-events log. */
sealed interface ForegroundEvent {
    val timeMs: Long
    val packageName: String
    val className: String?

    data class Resumed(override val timeMs: Long, override val packageName: String, override val className: String?) : ForegroundEvent
    data class Paused(override val timeMs: Long, override val packageName: String, override val className: String?) : ForegroundEvent
}

interface ForegroundEventSource {
    /** Events in [fromMs, toMs], oldest first. Throws SecurityException if usage access is missing. */
    fun query(fromMs: Long, toMs: Long): List<ForegroundEvent>
}
