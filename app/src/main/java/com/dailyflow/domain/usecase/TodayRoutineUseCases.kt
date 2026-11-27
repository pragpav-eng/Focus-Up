package com.dailyflow.domain.usecase

import com.dailyflow.domain.model.TodayRoutine
import com.dailyflow.domain.repository.RoutineExecutionRepository
import com.dailyflow.domain.repository.RoutineRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import javax.inject.Inject

/** [startOfDay, startOfNextDay) of the clock's current local date. */
internal fun Clock.todayWindow(): Triple<LocalDate, Instant, Instant> {
    val today = LocalDate.now(this)
    return Triple(today, today.atStartOfDay(zone).toInstant(), today.plusDays(1).atStartOfDay(zone).toInstant())
}

/** Enabled routines that repeat on today's weekday, ordered by time, with today's completion state. */
class ObserveTodayRoutinesUseCase @Inject constructor(
    private val routines: RoutineRepository,
    private val executions: RoutineExecutionRepository,
    private val clock: Clock,
) {
    operator fun invoke(): Flow<List<TodayRoutine>> {
        val (today, from, to) = clock.todayWindow()
        return combine(routines.observeRoutines(), executions.observeCompletedRoutineIds(from, to)) { all, done ->
            all.filter { it.enabled && today.dayOfWeek in it.repeatDays }
                .sortedBy { it.scheduledTime }
                .map { TodayRoutine(it, completed = it.id in done) }
        }
    }
}

class SetRoutineCompletedTodayUseCase @Inject constructor(
    private val executions: RoutineExecutionRepository,
    private val clock: Clock,
) {
    suspend operator fun invoke(routineId: Long, scheduledTime: LocalTime, completed: Boolean): Result<Unit> =
        runCatching {
            val (today, from, to) = clock.todayWindow()
            if (completed) {
                val scheduledAt = today.atTime(scheduledTime).atZone(clock.zone).toInstant()
                executions.markCompleted(routineId, scheduledAt, clock.instant())
            } else {
                executions.clearCompleted(routineId, from, to)
            }
        }
}
