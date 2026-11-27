package com.dailyflow.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.dailyflow.service.DfLog
import com.dailyflow.core.common.ApplicationScope
import com.dailyflow.service.LogTags
import com.dailyflow.service.MonitoringCoordinator
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * Single entry point for everything that should make DailyFlow re-sync alarms and monitoring:
 * the activation alarm itself, reboot, app update, time/date/timezone changes and exact-alarm
 * permission changes. Alarms do not survive reboot, hence the boot handling.
 */
class RoutineSchedulingReceiver : BroadcastReceiver() {

    /** Plain EntryPoint (not @AndroidEntryPoint): Kotlin cannot call the generated super.onReceive. */
    @EntryPoint
    @InstallIn(SingletonComponent::class)
    interface Dependencies {
        fun coordinator(): MonitoringCoordinator
        @ApplicationScope fun scope(): CoroutineScope
    }

    override fun onReceive(context: Context, intent: Intent) {
        val deps = EntryPointAccessors.fromApplication(context.applicationContext, Dependencies::class.java)
        val coordinator = deps.coordinator()
        val scope = deps.scope()
        val action = intent.action ?: return
        DfLog.i(LogTags.RECEIVER, "Received $action")
        val pending = goAsync()
        scope.launch {
            try {
                coordinator.sync(action)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                DfLog.e(LogTags.RECEIVER, "sync failed for $action", e)
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        const val ACTION_ACTIVATE = "com.dailyflow.action.ACTIVATE_ROUTINE"
    }
}
