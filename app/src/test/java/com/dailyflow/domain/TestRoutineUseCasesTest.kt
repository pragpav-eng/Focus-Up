package com.dailyflow.domain

import com.dailyflow.domain.model.ExecutionStatus
import com.dailyflow.domain.schedule.RoutineSchedule
import com.dailyflow.domain.usecase.DisableFinishedTestRoutinesUseCase
import com.dailyflow.domain.usecase.StartTestRoutineUseCase
import com.dailyflow.domain.usecase.TEST_ROUTINE_TITLE
import com.dailyflow.testing.FakeRoutineExecutionRepository
import com.dailyflow.testing.FakeRoutineRepository
import com.dailyflow.testing.MutableClock
import com.dailyflow.testing.at
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalTime

class TestRoutineUseCasesTest {
    private val clock = MutableClock(at("2026-11-26T14:34:27Z")) // Thursday
    private val repo = FakeRoutineRepository()
    private val executions = FakeRoutineExecutionRepository()
    private fun start() = StartTestRoutineUseCase(repo, executions, clock)
    private fun disable() = DisableFinishedTestRoutinesUseCase(repo, executions, clock)

    @Test fun `test routine is active immediately for two minutes with the chosen app`() = runTest {
        start()("com.insta").getOrThrow()
        val r = repo.routines.value.single()
        assertEquals(TEST_ROUTINE_TITLE, r.title)
        assertEquals(LocalTime.of(14, 34), r.scheduledTime) // truncated to the minute => already inside its window
        assertEquals(2, r.durationMinutes)
        assertEquals(setOf("com.insta"), r.selectedPackages)
        assertEquals(setOf(DayOfWeek.THURSDAY), r.repeatDays.days)
        assertTrue(RoutineSchedule.activeOccurrences(r, clock.now, clock.zone).isNotEmpty())
    }

    @Test fun `starting again re-arms the SAME routine instead of replacing it`() = runTest {
        val first = start()("com.a").getOrThrow()
        clock.advanceMinutes(30)
        val second = start()("com.b", blockMode = true).getOrThrow()
        assertEquals(first, second)
        val r = repo.routines.value.single()
        assertEquals(setOf("com.b"), r.selectedPackages)
        assertEquals(LocalTime.of(15, 4), r.scheduledTime)
        assertTrue(r.blockMode)
    }

    @Test fun `re-arming clears old executions so the test can run again straight away`() = runTest {
        val id = start()("com.a").getOrThrow()
        executions.reminderStates += com.dailyflow.domain.model.RoutineExecution(id, at("2026-11-26T14:34:00Z"), ExecutionStatus.SKIPPED)
        start()("com.a")
        assertTrue(executions.reminderStates.isEmpty())
    }

    @Test fun `block mode flag is applied to the test routine`() = runTest {
        start()("com.insta", blockMode = true)
        assertTrue(repo.routines.value.single().blockMode)
        start()("com.insta")
        assertEquals(false, repo.routines.value.single().blockMode)
    }

    @Test fun `a finished test routine is switched off, not deleted, and Start test switches it back on`() = runTest {
        start()("com.insta")
        assertEquals(0, disable()())                    // still inside its window
        clock.now = at("2026-11-26T14:36:00Z")
        assertEquals(1, disable()())
        assertEquals(false, repo.routines.value.single().enabled)
        assertEquals(1, repo.routines.value.size)       // kept

        start()("com.insta")
        assertEquals(true, repo.routines.value.single().enabled)
    }

    @Test fun `it stays on while a blockade is still running after the window`() = runTest {
        val id = start()("com.insta").getOrThrow()
        executions.reminderStates += com.dailyflow.domain.model.RoutineExecution(
            id, at("2026-11-26T14:34:00Z"), ExecutionStatus.REMINDED, null, at("2026-11-26T14:35:00Z"),
        )
        clock.now = at("2026-11-26T14:40:00Z")           // window over, blockade runs to 14:45
        assertEquals(0, disable()())
        clock.now = at("2026-11-26T14:46:00Z")
        assertEquals(1, disable()())
    }

    @Test fun `a test routine created under an older app name is reused and renamed, not duplicated`() = runTest {
        repo.routines.value = listOf(com.dailyflow.testing.routine(id = 9, title = "DailyFlow test", enabled = false))
        val id = start()("com.insta").getOrThrow()
        assertEquals(9L, id)
        val r = repo.routines.value.single()
        assertEquals(TEST_ROUTINE_TITLE, r.title)
        assertTrue(r.enabled)
    }

    @Test fun `the FOCUSUP-titled test routine is also recognised`() = runTest {
        repo.routines.value = listOf(com.dailyflow.testing.routine(id = 4, title = "FOCUSUP test", enabled = false))
        assertEquals(4L, start()("com.insta").getOrThrow())
        assertEquals(TEST_ROUTINE_TITLE, repo.routines.value.single().title)
    }
}
