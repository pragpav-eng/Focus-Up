package com.dailyflow.service

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.dailyflow.domain.repository.ActivationAlarmScheduler
import com.dailyflow.domain.schedule.RoutineSchedule
import com.dailyflow.receiver.RoutineSchedulingReceiver
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.Instant
import javax.inject.Inject

/**
 * One alarm = "the next time any enabled routine starts". When it fires the receiver re-syncs, which
 * schedules the following one. A single alarm needs no per-routine bookkeeping or cancellation.
 *
 * Exact alarms need SCHEDULE_EXACT_ALARM, which Android 13+ does not grant by default. Without it we
 * fall back to setAndAllowWhileIdle (inexact: may fire late, especially in Doze) rather than failing.
 */
class AlarmManagerScheduler @Inject constructor(
    @ApplicationContext private val context: Context,
) : ActivationAlarmScheduler {

    private val alarmManager = context.getSystemService(AlarmManager::class.java)

    private fun pendingIntent(): PendingIntent = PendingIntent.getBroadcast(
        context,
        0,
        Intent(context, RoutineSchedulingReceiver::class.java).setAction(RoutineSchedulingReceiver.ACTION_ACTIVATE),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    override fun schedule(at: Instant?): Boolean {
        val pi = pendingIntent()
        if (at == null) {
            alarmManager.cancel(pi)
            DfLog.i(LogTags.ALARM, "No upcoming routine: alarm cancelled")
            return true
        }
        val canExact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarmManager.canScheduleExactAlarms()
        val trigger = RoutineSchedule.alarmTime(at, Instant.now(), canExact)
        val ms = trigger.toEpochMilli()
        if (canExact) {
            try {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, ms, pi)
                DfLog.i(LogTags.ALARM, "Exact alarm set for $trigger (routine starts $at)")
                return true
            } catch (e: SecurityException) {
                DfLog.w(LogTags.ALARM, "Exact alarm permission revoked; falling back", e)
            }
        }
        alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, ms, pi)
        DfLog.w(LogTags.ALARM, "INEXACT alarm set for $trigger, routine starts $at (exact alarms not allowed: fired early to absorb delay)")
        return false
    }
}
