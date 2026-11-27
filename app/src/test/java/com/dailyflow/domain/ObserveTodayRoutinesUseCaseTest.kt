package com.dailyflow.domain

import com.dailyflow.domain.model.RepeatDays
import com.dailyflow.domain.usecase.ObserveTodayRoutinesUseCase
import com.dailyflow.domain.usecase.SetRoutineCompletedTodayUseCase
import com.dailyflow.testing.FakeRoutineExecutionRepository
import com.dailyflow.testing.FakeRoutineRepository
import com.dailyflow.testing.FixedClock
import com.dailyflow.testing.routine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalTime

class ObserveTodayRoutinesUseCaseTest {
    private val routines = FakeRoutineRepository()
    private val executions = FakeRoutineExecutionRepository()
    private val observe = ObserveTodayRoutinesUseCase(routines, executions, FixedClock)
    private val setCompleted = SetRoutineCompletedTodayUseCase(executions, FixedClock)

    @Test fun `completion from a different day does not count today`() = runTest {
        routines.routines.value = listOf(routine(id = 1))
        executions.completed.value = listOf(1L to Instant.parse("2026-11-25T07:00:00Z")) // yesterday
        assertTrue(observe().first().none { it.completed })
    }

    @Test fun `marking completed stores the routine's scheduled time today, and clearing removes it`() = runTest {
        routines.routines.value = listOf(routine(id = 1, time = LocalTime.of(7, 30)))
        setCompleted(1, LocalTime.of(7, 30), true)
        assertEquals(Instant.parse("2026-11-26T07:30:00Z"), executions.completed.value.single().second)
        assertTrue(observe().first().single().completed)

        setCompleted(1, LocalTime.of(7, 30), false)
        assertTrue(observe().first().none { it.completed })
    }

    @Test fun `routines with no repeat days are never due`() = runTest {
        routines.routines.value = listOf(routine(id = 1, days = RepeatDays.None), routine(id = 2, days = RepeatDays(setOf(DayOfWeek.THURSDAY))))
        assertEquals(listOf(2L), observe().first().map { it.routine.id })
    }
}
