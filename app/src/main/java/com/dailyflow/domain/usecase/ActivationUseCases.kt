package com.dailyflow.domain.usecase

import com.dailyflow.domain.model.ActiveRoutine
import com.dailyflow.domain.repository.RoutineExecutionRepository
import com.dailyflow.domain.repository.RoutineRepository
import com.dailyflow.domain.schedule.ReminderPolicy
import com.dailyflow.domain.schedule.RoutineSchedule
import kotlinx.coroutines.flow.first
import java.time.Clock
import java.time.Duration
import java.time.Instant
import javax.inject.Inject

/** Enabled routines whose occurrence window contains "now". Disabled routines never activate. */
class GetActiveRoutinesUseCase @Inject constructor(
    private val routines: RoutineRepository,
    private val clock: Clock,
) {
    /** [lookBack] also returns occurrences that ended up to that long ago (for the post-window blockade). */
    suspend operator fun invoke(lookBack: Duration = Duration.ZERO): List<ActiveRoutine> {
        val now = clock.instant()
        return routines.observeRoutines().first()
            .filter { it.enabled }
            .flatMap { r ->
                RoutineSchedule.occurrencesNear(r, now, Duration.ZERO, clock.zone, lookBack).map { ActiveRoutine(r, it) }
            }
            .sortedBy { it.occurrence.start }
    }
}

/**
 * Enabled routines that are active now or start within [RoutineSchedule.INEXACT_LEAD]: the set that
 * justifies keeping the monitoring service alive. (Reminders themselves still need a strictly active routine.)
 */
class GetMonitoringWindowsUseCase @Inject constructor(
    private val routines: RoutineRepository,
    private val executions: RoutineExecutionRepository,
    private val clock: Clock,
) {
    suspend operator fun invoke(): List<ActiveRoutine> {
        val now = clock.instant()
        return routines.observeRoutines().first()
            .filter { it.enabled }
            .flatMap { r ->
                RoutineSchedule.occurrencesNear(r, now, RoutineSchedule.INEXACT_LEAD, clock.zone, ReminderPolicy.BLOCKADE)
                    .map { ActiveRoutine(r, it) }
            }
            // A window that already ended only counts while a reminder's blockade period is still running.
            .filter { it.occurrence.end.isAfter(now) || ReminderPolicy.isBlockadeOpen(executions.getForOccurrence(it.routine.id, it.occurrence.start), now) }
            .sortedBy { it.occurrence.start }
    }
}

/** Earliest upcoming start among enabled routines: when the next activation alarm should fire. */
class GetNextActivationUseCase @Inject constructor(
    private val routines: RoutineRepository,
    private val clock: Clock,
) {
    suspend operator fun invoke(): Instant? {
        val now = clock.instant()
        return routines.observeRoutines().first()
            .filter { it.enabled }
            .mapNotNull { RoutineSchedule.nextStart(it, now, clock.zone) }
            .minOrNull()
    }
}
