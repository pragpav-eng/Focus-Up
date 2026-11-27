package com.dailyflow.domain.usecase

import com.dailyflow.domain.model.RepeatDays
import com.dailyflow.domain.model.Routine
import com.dailyflow.domain.repository.RoutineExecutionRepository
import com.dailyflow.domain.repository.RoutineRepository
import com.dailyflow.domain.schedule.ReminderPolicy
import com.dailyflow.domain.schedule.RoutineSchedule
import kotlinx.coroutines.flow.first
import java.time.Clock
import java.time.Duration
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit
import javax.inject.Inject

const val TEST_ROUTINE_TITLE = "Focus Up test"

/** Titles the test routine had before the renames; still recognised so an existing one is reused, not duplicated. */
private val LEGACY_TEST_ROUTINE_TITLES = setOf("DailyFlow test", "FOCUSUP test")

fun isTestRoutine(title: String) = title == TEST_ROUTINE_TITLE || title in LEGACY_TEST_ROUTINE_TITLES
const val TEST_ROUTINE_MINUTES = 2

/**
 * (Re)arms the permanent test routine: it stays in the routine list and each call moves it to
 * "active right now for [TEST_ROUTINE_MINUTES] minutes" with the chosen app and reminder style, and
 * forgets its earlier executions so it can be tried again immediately.
 */
class StartTestRoutineUseCase @Inject constructor(
    private val routines: RoutineRepository,
    private val executions: RoutineExecutionRepository,
    private val clock: Clock,
) {
    suspend operator fun invoke(packageName: String, blockMode: Boolean = false): Result<Long> = runCatching {
        val existing = routines.observeRoutines().first().filter { isTestRoutine(it.title) }
        existing.drop(1).forEach { routines.deleteRoutine(it.id) } // only one test routine may exist
        val start = LocalDateTime.now(clock).truncatedTo(ChronoUnit.MINUTES)
        val id = routines.saveRoutine(
            Routine(
                id = existing.firstOrNull()?.id ?: 0,
                title = TEST_ROUTINE_TITLE,
                description = "Permanent test routine. Re-armed from Settings > Test reminders.",
                scheduledTime = start.toLocalTime(),
                durationMinutes = TEST_ROUTINE_MINUTES,
                selectedPackages = setOf(packageName),
                repeatDays = RepeatDays(setOf(start.dayOfWeek)),
                enabled = true,
                blockMode = blockMode,
            ),
        )
        executions.clearForRoutine(id)
        id
    }
}

/**
 * The test routine is kept, never deleted. Once its window and blockade are over it is only switched
 * off, so it does not fire again next week on its weekday; "Start test" switches it back on.
 */
class DisableFinishedTestRoutinesUseCase @Inject constructor(
    private val routines: RoutineRepository,
    private val executions: RoutineExecutionRepository,
    private val clock: Clock,
) {
    suspend operator fun invoke(): Int {
        val now = clock.instant()
        val finished = routines.observeRoutines().first().filter { r ->
            isTestRoutine(r.title) && r.enabled &&
                RoutineSchedule.occurrencesNear(r, now, Duration.ZERO, clock.zone, ReminderPolicy.BLOCKADE).none { o ->
                    o.end.isAfter(now) || ReminderPolicy.isBlockadeOpen(executions.getForOccurrence(r.id, o.start), now)
                }
        }
        finished.forEach { routines.saveRoutine(it.copy(enabled = false)) }
        return finished.size
    }
}
