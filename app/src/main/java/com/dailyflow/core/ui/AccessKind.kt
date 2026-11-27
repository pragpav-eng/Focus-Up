package com.dailyflow.core.ui

import android.content.Context
import android.os.Build
import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Alarm
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.NotificationsNone
import androidx.compose.ui.graphics.vector.ImageVector
import com.dailyflow.R
import com.dailyflow.domain.model.MonitoringReadiness

/** The system accesses Focus Up asks for. Shared by first-launch onboarding and the Settings section. */
enum class AccessKind(
    @StringRes val title: Int,
    @StringRes val why: Int,
    @StringRes val impact: Int,
    val icon: ImageVector,
    /** Required accesses are needed for reminders/limits to work at all; the rest degrade gracefully. */
    val required: Boolean,
) {
    UsageAccess(R.string.access_usage_title, R.string.onb_usage_why, R.string.onb_usage_impact, Icons.Outlined.BarChart, true),
    Overlay(R.string.access_overlay_title, R.string.onb_overlay_why, R.string.onb_overlay_impact, Icons.Outlined.Layers, true),
    Notifications(R.string.access_notif_title, R.string.onb_notif_why, R.string.onb_notif_impact, Icons.Outlined.NotificationsNone, false),
    ExactAlarms(R.string.access_exact_title, R.string.onb_exact_why, R.string.onb_exact_impact, Icons.Outlined.Alarm, false);

    fun isGranted(r: MonitoringReadiness) = when (this) {
        UsageAccess -> r.usageAccess
        Overlay -> r.overlay
        Notifications -> r.notifications
        ExactAlarms -> r.exactAlarms
    }

    /** Exact-alarm access is a special access only on Android 12+; older versions have nothing to ask for. */
    val applicable: Boolean get() = this != ExactAlarms || Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

    /** Opens the Android screen where this access is managed. Returns false if the device has no handler. */
    fun openSystemSettings(context: Context): Boolean = when (this) {
        UsageAccess -> SystemSettings.launchUsageAccess(context)
        Overlay -> SystemSettings.launch(context, SystemSettings.overlay(context))
        Notifications -> SystemSettings.launch(context, SystemSettings.appNotifications(context))
        ExactAlarms -> SystemSettings.launch(context, SystemSettings.exactAlarm(context))
    }

    companion object {
        val applicableEntries: List<AccessKind> get() = entries.filter { it.applicable }
    }
}
