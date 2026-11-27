package com.dailyflow.feature

import com.dailyflow.core.ui.UiState
import com.dailyflow.domain.model.AppLimit
import com.dailyflow.domain.model.MonitoringReadiness
import com.dailyflow.domain.usecase.DeleteAppLimitUseCase
import com.dailyflow.domain.usecase.GetInstalledAppsUseCase
import com.dailyflow.domain.usecase.GetMonitoringReadinessUseCase
import com.dailyflow.domain.usecase.GetTodayUsageUseCase
import com.dailyflow.domain.usecase.ObserveAppLimitsUseCase
import com.dailyflow.domain.usecase.SaveAppLimitUseCase
import com.dailyflow.feature.applimits.AppLimitsViewModel
import com.dailyflow.testing.FakeAppLimitRepository
import com.dailyflow.testing.FakeInstalledAppsRepository
import com.dailyflow.testing.FakeSystemAccessChecker
import com.dailyflow.testing.FakeUsageRepository
import com.dailyflow.testing.MainDispatcherRule
import com.dailyflow.testing.keepActive
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class AppLimitsViewModelTest {
    @get:Rule val mainRule = MainDispatcherRule()
    private val limits = FakeAppLimitRepository()
    private val usage = FakeUsageRepository()
    private val access = FakeSystemAccessChecker()

    private fun vm() = AppLimitsViewModel(
        ObserveAppLimitsUseCase(limits), SaveAppLimitUseCase(limits), DeleteAppLimitUseCase(limits),
        GetInstalledAppsUseCase(FakeInstalledAppsRepository()), GetTodayUsageUseCase(usage), GetMonitoringReadinessUseCase(access),
    )

    private fun items(vm: AppLimitsViewModel) = (vm.uiState.value.list as UiState.Content).data

    @Test fun `empty then content`() = runTest {
        val vm = vm().also { keepActive(it.uiState) }
        assertEquals(UiState.Empty, vm.uiState.value.list)
        limits.limits.value = listOf(AppLimit(id = 1, packageName = "com.a", dailyLimitMinutes = 30))
        assertEquals(1, items(vm).size)
    }

    @Test fun `todays usage is shown in whole minutes once refreshed`() = runTest {
        limits.limits.value = listOf(AppLimit(id = 1, packageName = "com.a", dailyLimitMinutes = 30))
        usage.millis["com.a"] = 12 * 60_000L + 59_000L
        val vm = vm().also { keepActive(it.uiState) }
        assertNull("unknown until refreshed", items(vm).single().usedMinutes)
        vm.refresh()
        assertEquals(12, items(vm).single().usedMinutes)
    }

    @Test fun `without usage access usage stays unknown instead of showing zero`() = runTest {
        access.value = MonitoringReadiness(usageAccess = false, overlay = true, exactAlarms = true, notifications = true)
        limits.limits.value = listOf(AppLimit(id = 1, packageName = "com.a", dailyLimitMinutes = 30))
        val vm = vm().also { keepActive(it.uiState) }
        vm.refresh()
        assertNull(items(vm).single().usedMinutes)
        assertEquals(0, usage.queries)
        assertFalse(vm.uiState.value.accessReady)
    }

    @Test fun `access banner state follows both required accesses and updates on refresh`() = runTest {
        access.value = MonitoringReadiness(usageAccess = true, overlay = false, exactAlarms = true, notifications = true)
        val vm = vm().also { keepActive(it.uiState) }
        assertFalse(vm.uiState.value.accessReady)
        access.value = access.value.copy(overlay = true)
        vm.refresh()
        assertTrue(vm.uiState.value.accessReady)
    }

    @Test fun `toggle and delete work`() = runTest {
        limits.limits.value = listOf(AppLimit(id = 1, packageName = "com.a", dailyLimitMinutes = 30))
        val vm = vm().also { keepActive(it.uiState) }
        vm.setEnabled(limits.limits.value.single(), false)
        assertFalse(limits.limits.value.single().enabled)
        vm.delete(1)
        assertTrue(limits.limits.value.isEmpty())
    }
}
