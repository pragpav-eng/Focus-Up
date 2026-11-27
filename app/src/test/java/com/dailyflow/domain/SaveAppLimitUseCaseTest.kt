package com.dailyflow.domain

import com.dailyflow.domain.model.AppLimit
import com.dailyflow.domain.usecase.SaveAppLimitUseCase
import com.dailyflow.testing.FakeAppLimitRepository
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SaveAppLimitUseCaseTest {
    private val repo = FakeAppLimitRepository()
    private val useCase = SaveAppLimitUseCase(repo)

    @Test fun `valid limit is saved`() = runTest {
        assertTrue(useCase(AppLimit(packageName = "com.example.app", dailyLimitMinutes = 60)).isSuccess)
        assertEquals(1, repo.limits.value.size)
    }

    @Test fun `blank package is rejected`() = runTest {
        assertTrue(useCase(AppLimit(packageName = " ", dailyLimitMinutes = 60)).isFailure)
    }

    @Test fun `limit out of range is rejected`() = runTest {
        assertTrue(useCase(AppLimit(packageName = "a.b", dailyLimitMinutes = 0)).isFailure)
        assertTrue(useCase(AppLimit(packageName = "a.b", dailyLimitMinutes = 24 * 60 + 1)).isFailure)
    }

    @Test fun `warning threshold must be within 1 to 100`() = runTest {
        assertTrue(useCase(AppLimit(packageName = "a.b", dailyLimitMinutes = 30, warningThresholdPercent = 0)).isFailure)
        assertTrue(useCase(AppLimit(packageName = "a.b", dailyLimitMinutes = 30, warningThresholdPercent = 101)).isFailure)
    }

    @Test fun `creating a second limit for the same app is rejected`() = runTest {
        useCase(AppLimit(packageName = "a.b", dailyLimitMinutes = 30))
        val result = useCase(AppLimit(packageName = "a.b", dailyLimitMinutes = 45))
        assertTrue(result.isFailure)
        assertEquals(30, repo.limits.value.single().dailyLimitMinutes)
    }

    @Test fun `editing an existing limit updates it`() = runTest {
        val id = useCase(AppLimit(packageName = "a.b", dailyLimitMinutes = 30)).getOrThrow()
        assertTrue(useCase(AppLimit(id = id, packageName = "a.b", dailyLimitMinutes = 45)).isSuccess)
        assertEquals(45, repo.limits.value.single().dailyLimitMinutes)
    }
}
