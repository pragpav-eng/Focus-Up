package com.dailyflow.service

import android.Manifest
import android.app.AlarmManager
import android.app.AppOpsManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Process
import android.provider.Settings
import androidx.core.app.NotificationManagerCompat
import com.dailyflow.domain.model.MonitoringReadiness
import com.dailyflow.domain.repository.SystemAccessChecker
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

class AndroidSystemAccessChecker @Inject constructor(
    @ApplicationContext private val context: Context,
) : SystemAccessChecker {

    override fun readiness() = MonitoringReadiness(
        usageAccess = hasUsageAccess(),
        overlay = Settings.canDrawOverlays(context),
        exactAlarms = Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
            context.getSystemService(AlarmManager::class.java).canScheduleExactAlarms(),
        notifications = NotificationManagerCompat.from(context).areNotificationsEnabled(),
    )

    /** Usage Access is an app-op, not a runtime permission, so PackageManager's permission check is not enough. */
    private fun hasUsageAccess(): Boolean {
        val appOps = context.getSystemService(AppOpsManager::class.java)
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            appOps.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName)
        } else {
            @Suppress("DEPRECATION") // unsafeCheckOpNoThrow only exists on API 29+
            appOps.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName)
        }
        return if (mode == AppOpsManager.MODE_DEFAULT) {
            context.checkCallingOrSelfPermission(Manifest.permission.PACKAGE_USAGE_STATS) == PackageManager.PERMISSION_GRANTED
        } else {
            mode == AppOpsManager.MODE_ALLOWED
        }
    }
}
