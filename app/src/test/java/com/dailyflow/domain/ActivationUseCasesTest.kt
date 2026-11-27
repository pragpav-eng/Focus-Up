package com.dailyflow.domain

import com.dailyflow.domain.usecase.GetActiveRoutinesUseCase
import com.dailyflow.domain.usecase.GetNextActivationUseCase
import com.dailyflow.testing.FakeRoutineRepository
import com.dailyflow.testing.FixedClock
import com.dailyflow.testing.at
import com.dailyflow.testing.routine
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalTime

/** FixedClock = Thursday 2026-11-26 10:00 UTC. */
class ActivationUseCasesTest {
    private val repo = FakeRoutineRepository()
    private val active = GetActiveRoutinesUseCase(repo, FixedClock)
    private val next = GetNextActivationUseCase(repo, FixedClock)

    @Test fun `only enabled routines inside their window are active`() = runTest {
        repo.routines.value = listOf(
            routine(id = 1, title = "In window", time = LocalTime.of(9, 45), durationMinutes = 30),
            routine(id = 2, title = "Disabled", time = LocalTime.of(9, 45), durationMinutes = 30, enabled = false),
            routine(id = 3, title = "Not yet", time = LocalTime.of(11, 0)),
            routine(id = 4, title = "Over", time = LocalTime.of(8, 0), durationMinutes = 30),
        )
        assertEquals(listOf("In window"), active().map { it.routine.title })
    }

    @Test fun `next activation is the earliest start among enabled routines`() = runTest {
        repo.routines.value = listOf(
            routine(id = 1, time = LocalTime.of(18, 0)),
            routine(id = 2, time = LocalTime.of(12, 0)),
            routine(id = 3, time = LocalTime.of(10, 30), enabled = false),
        )
        assertEquals(at("2026-11-26T12:00:00Z"), next())
    }

    @Test fun `no enabled routines means no alarm`() = runTest {
        repo.routines.value = listOf(routine(id = 1, enabled = false))
        assertNull(next())
    }
}
