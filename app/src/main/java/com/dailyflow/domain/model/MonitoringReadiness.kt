package com.dailyflow.domain.model

/** Which special accesses are currently granted. Reflects the real system state, never assumed. */
data class MonitoringReadiness(
    val usageAccess: Boolean,
    val overlay: Boolean,
    /** Optional: without it alarms are inexact (may be late). */
    val exactAlarms: Boolean,
    /** Recommended: without it the monitoring notification is hidden on Android 13+. */
    val notifications: Boolean,
) {
    /** Reminders can only work when both required accesses are granted. */
    val canMonitor: Boolean get() = usageAccess && overlay
}
