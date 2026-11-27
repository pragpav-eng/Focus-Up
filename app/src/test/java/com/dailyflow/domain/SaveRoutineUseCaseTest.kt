package com.dailyflow.domain

import com.dailyflow.domain.model.DomainValidationException
import com.dailyflow.domain.model.RepeatDays
import com.dailyflow.domain.model.Routine
import com.dailyflow.domain.usecase.SaveRoutineUseCase
import com.dailyflow.testing.FakeRoutineRepository
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalTime

class SaveRoutineUseCaseTest {
    private val repo = FakeRoutineRepository()
    private val useCase = SaveRoutineUseCase(repo)
    private fun routine(title: String = "Morning", duration: Int = 30) =
        Routine(title = title, scheduledTime = LocalTime.of(7, 0), durationMinutes = duration, repeatDays = RepeatDays.EveryDay)

    @Test fun `valid routine is saved with trimmed title`() = runTest {
        val result = useCase(routine(title = "  Morning  "))
        assertTrue(result.isSuccess)
        assertEquals("Morning", repo.routines.value.single().title)
    }

    @Test fun `blank title is rejected and nothing is saved`() = runTest {
        val result = useCase(routine(title = "   "))
        assertTrue(result.exceptionOrNull() is DomainValidationException)
        assertTrue(repo.routines.value.isEmpty())
    }

    @Test fun `non positive or oversized duration is rejected`() = runTest {
        assertTrue(useCase(routine(duration = 0)).isFailure)
        assertTrue(useCase(routine(duration = SaveRoutineUseCase.MAX_DURATION_MINUTES + 1)).isFailure)
        assertTrue(useCase(routine(duration = SaveRoutineUseCase.MAX_DURATION_MINUTES)).isSuccess)
    }

    @Test fun `routine without repeat days is rejected`() = runTest {
        assertTrue(useCase(routine().copy(repeatDays = RepeatDays.None)).exceptionOrNull() is DomainValidationException)
    }

    @Test fun `repository failure is returned as a failed result`() = runTest {
        repo.failOnSave = true
        assertTrue(useCase(routine()).exceptionOrNull() is IllegalStateException)
    }
}
