package com.dailyflow.domain.usecase

import com.dailyflow.domain.model.ExecutionStatus
import com.dailyflow.domain.model.MonitoringReadiness
import com.dailyflow.domain.model.Occurrence
import com.dailyflow.domain.schedule.ReminderPolicy
import com.dailyflow.domain.model.ReminderAction
import com.dailyflow.domain.model.ReminderCandidate
import com.dailyflow.domain.model.RoutineExecution
import com.dailyflow.domain.repository.RoutineExecutionRepository
import com.dailyflow.domain.repository.SystemAccessChecker
import java.time.Clock
import java.time.Duration
import java.time.Instant
import javax.inject.Inject

/**
 * Decides whether a reminder/block should be shown now for the app in the foreground.
 *
 * - First time: routine enabled, occurrence window open, app is one of the routine's selected apps.
 * - Blockade: once shown, it comes back whenever a matching app is (re)opened until
 *   [ReminderPolicy.BLOCKADE] after the first showing, even if the routine window has ended.
 * - Ended early only by Start task (or the occurrence being completed). Dismiss / Continue anyway / Go home
 *   hide the reminder for the current visit; it returns when the app is reopened.
 * - Snooze ("Remind later"): back after the snooze expires, if the routine window is still open.
 */
class EvaluateReminderUseCase @Inject constructor(
    private val getActiveRoutines: GetActiveRoutinesUseCase,
    private val executions: RoutineExecutionRepository,
    private val clock: Clock,
) {
    suspend operator fun invoke(foregroundPackage: String?): ReminderCandidate? {
        if (foregroundPackage == null) return null
        val now = clock.instant()
        for (active in getActiveRoutines(ReminderPolicy.BLOCKADE)) {
            if (foregroundPackage !in active.routine.selectedPackages) continue
            val rows = executions.getForOccurrence(active.routine.id, active.occurrence.start)
            val until = eligibleUntil(active.occurrence, rows, now) ?: continue
            return ReminderCandidate(active.routine, active.occurrence, until)
        }
        return null
    }

    /** End of the blockade if a reminder is due now, else null. */
    private fun eligibleUntil(occurrence: Occurrence, rows: List<RoutineExecution>, now: Instant): Instant? {
        val endedByUser = setOf(ExecutionStatus.COMPLETED, ExecutionStatus.STARTED, ExecutionStatus.SKIPPED)
        if (rows.any { it.status in endedByUser }) return null
        val windowOpen = occurrence.isActiveAt(now)
        val snoozed = rows.firstOrNull { it.status == ExecutionStatus.SNOOZED }
        val reminded = rows.firstOrNull { it.status == ExecutionStatus.REMINDED }
        return when {
            snoozed != null ->
                if (windowOpen && (snoozed.snoozedUntil == null || !now.isBefore(snoozed.snoozedUntil))) now.plus(ReminderPolicy.BLOCKADE) else null
            reminded != null -> reminded.remindedAt?.plus(ReminderPolicy.BLOCKADE)?.takeIf { now.isBefore(it) }
            windowOpen -> now.plus(ReminderPolicy.BLOCKADE)
            else -> null
        }
    }
}

/** Persists what happened with a reminder. */
class RecordReminderUseCase @Inject constructor(
    private val executions: RoutineExecutionRepository,
    private val clock: Clock,
) {
    /** Marks the occurrence as reminded. Re-showing inside the blockade keeps the ORIGINAL start of the blockade. */
    suspend fun shown(c: ReminderCandidate) {
        val existing = executions.getForOccurrence(c.routine.id, c.occurrence.start).firstOrNull { it.status == ExecutionStatus.REMINDED }
        val now = clock.instant()
        executions.recordReminderState(c.routine.id, c.occurrence.start, ExecutionStatus.REMINDED, null, existing?.remindedAt ?: now, now)
    }

    suspend fun action(c: ReminderCandidate, action: ReminderAction) {
        when (action) {
            ReminderAction.START_TASK -> record(c, ExecutionStatus.STARTED)
            ReminderAction.REMIND_LATER -> record(c, ExecutionStatus.SNOOZED, snoozedUntil = clock.instant().plus(SNOOZE))
            // Go home / Dismiss / Continue anyway only hide it for this visit. The blockade keeps running and
            // returns when the app is reopened, until ReminderPolicy.BLOCKADE after the first alert.
            ReminderAction.GO_HOME, ReminderAction.DISMISS, ReminderAction.CONTINUE_ANYWAY -> Unit
        }
    }

    private suspend fun record(c: ReminderCandidate, status: ExecutionStatus, snoozedUntil: Instant? = null) =
        executions.recordReminderState(c.routine.id, c.occurrence.start, status, snoozedUntil, null, clock.instant())

    companion object {
        val SNOOZE: Duration = Duration.ofMinutes(10)
    }
}

class GetMonitoringReadinessUseCase @Inject constructor(private val checker: SystemAccessChecker) {
    operator fun invoke(): MonitoringReadiness = checker.readiness()
}
