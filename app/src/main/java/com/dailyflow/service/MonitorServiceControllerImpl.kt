package com.dailyflow.service

import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import com.dailyflow.domain.repository.MonitorServiceController
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

class MonitorServiceControllerImpl @Inject constructor(
    @ApplicationContext private val context: Context,
) : MonitorServiceController {

    private val intent get() = Intent(context, RoutineMonitorService::class.java)

    override fun start(): Boolean = try {
        ContextCompat.startForegroundService(context, intent)
        true
    } catch (e: IllegalStateException) {
        // Android 12+: ForegroundServiceStartNotAllowedException (a subclass) when started from the
        // background without an exemption. Opening the app lifts the restriction, so tell the user.
        DfLog.w(LogTags.SERVICE, "Foreground service start refused by Android: ${e.javaClass.simpleName}")
        Notifications.postMonitoringBlocked(context)
        false
    } catch (e: SecurityException) {
        DfLog.e(LogTags.SERVICE, "Foreground service start not permitted", e)
        false
    }

    override fun stop() {
        context.stopService(intent)
    }
}
