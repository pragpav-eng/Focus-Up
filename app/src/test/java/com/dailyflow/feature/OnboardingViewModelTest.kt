package com.dailyflow.feature

import com.dailyflow.core.ui.AccessKind
import com.dailyflow.domain.model.MonitoringReadiness
import com.dailyflow.domain.usecase.GetMonitoringReadinessUseCase
import com.dailyflow.feature.onboarding.OnboardingViewModel
import com.dailyflow.testing.FakeOnboardingRepository
import com.dailyflow.testing.FakeSystemAccessChecker
import com.dailyflow.testing.MainDispatcherRule
import com.dailyflow.testing.keepActive
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class OnboardingViewModelTest {
    @get:Rule val mainRule = MainDispatcherRule()
    private val access = FakeSystemAccessChecker(MonitoringReadiness(false, false, false, false))
    private val repo = FakeOnboardingRepository()

    private fun vm() = OnboardingViewModel(GetMonitoringReadinessUseCase(access), repo)

    @Test fun `tapping Allow never marks a permission granted - only the system state does`() = runTest {
        val vm = vm().also { keepActive(it.uiState) }
        vm.allowTapped(AccessKind.UsageAccess)
        assertFalse(vm.uiState.value.granted(AccessKind.UsageAccess))
        assertTrue(AccessKind.UsageAccess in vm.uiState.value.attempted)

        access.value = access.value.copy(usageAccess = true)
        assertFalse("stale until the screen re-checks on resume", vm.uiState.value.granted(AccessKind.UsageAccess))
        vm.refresh()
        assertTrue(vm.uiState.value.granted(AccessKind.UsageAccess))
    }

    @Test fun `required granted before optional ones`() = runTest {
        val vm = vm().also { keepActive(it.uiState) }
        access.value = access.value.copy(usageAccess = true, overlay = true)
        vm.refresh()
        assertTrue(vm.uiState.value.requiredGranted)
        assertFalse(vm.uiState.value.allGranted)
    }

    @Test fun `revoking after granting is picked up on refresh`() = runTest {
        access.value = MonitoringReadiness(true, true, true, true)
        val vm = vm().also { keepActive(it.uiState) }
        assertTrue(vm.uiState.value.allGranted)
        access.value = access.value.copy(overlay = false)
        vm.refresh()
        assertFalse(vm.uiState.value.requiredGranted)
    }

    @Test fun `finish persists the flag so onboarding is not shown again`() = runTest {
        val vm = vm().also { keepActive(it.completed) }
        assertEquals(false, vm.completed.value)
        var done = false
        vm.finish { done = true }
        assertTrue(done)
        assertEquals(true, vm.completed.value)
        assertEquals(true, vm().also { keepActive(it.completed) }.completed.value)
    }

    @Test fun `denied notification result is remembered`() = runTest {
        val vm = vm().also { keepActive(it.uiState) }
        vm.notificationResult(false)
        assertTrue(vm.uiState.value.notificationDenied)
    }
}
