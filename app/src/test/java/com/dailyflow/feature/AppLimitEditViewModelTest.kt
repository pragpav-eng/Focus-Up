package com.dailyflow.feature

import androidx.lifecycle.SavedStateHandle
import com.dailyflow.R
import com.dailyflow.app.navigation.Routes
import com.dailyflow.domain.model.AppLimit
import com.dailyflow.domain.usecase.DeleteAppLimitUseCase
import com.dailyflow.domain.usecase.GetAppLimitUseCase
import com.dailyflow.domain.usecase.GetInstalledAppsUseCase
import com.dailyflow.domain.usecase.SaveAppLimitUseCase
import com.dailyflow.feature.applimits.AppLimitEditViewModel
import com.dailyflow.testing.FakeAppLimitRepository
import com.dailyflow.testing.FakeInstalledAppsRepository
import com.dailyflow.testing.MainDispatcherRule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class AppLimitEditViewModelTest {
    @get:Rule val mainRule = MainDispatcherRule()
    private val repo = FakeAppLimitRepository()

    private fun vm(id: Long? = null) = AppLimitEditViewModel(
        SavedStateHandle(if (id == null) emptyMap() else mapOf(Routes.ARG_LIMIT_ID to id)),
        GetAppLimitUseCase(repo), SaveAppLimitUseCase(repo), DeleteAppLimitUseCase(repo),
        GetInstalledAppsUseCase(FakeInstalledAppsRepository()),
    )

    @Test fun `saving without an app or valid limit reports errors`() {
        val vm = vm()
        vm.onLimitChange("")
        vm.save()
        assertEquals(R.string.error_app_required, vm.uiState.value.appError)
        assertEquals(R.string.error_limit_invalid, vm.uiState.value.limitError)
        assertTrue(repo.limits.value.isEmpty())
    }

    @Test fun `threshold is clamped to 1 until 100`() {
        val vm = vm()
        vm.onThresholdChange(0)
        assertEquals(1, vm.uiState.value.thresholdPercent)
        vm.onThresholdChange(500)
        assertEquals(100, vm.uiState.value.thresholdPercent)
    }

    @Test fun `valid new limit is saved`() {
        val vm = vm()
        vm.onAppSelected("com.a")
        vm.onLimitChange("90")
        vm.onThresholdChange(70)
        vm.save()
        assertEquals(AppLimit(id = 1, packageName = "com.a", dailyLimitMinutes = 90, warningThresholdPercent = 70), repo.limits.value.single())
        assertTrue(vm.uiState.value.finished)
    }

    @Test fun `duplicate app is rejected with a message`() {
        repo.limits.value = listOf(AppLimit(id = 1, packageName = "com.a", dailyLimitMinutes = 30))
        val vm = vm()
        vm.onAppSelected("com.a")
        vm.save()
        assertNotNull(vm.uiState.value.saveError)
        assertFalse(vm.uiState.value.finished)
        assertEquals(30, repo.limits.value.single().dailyLimitMinutes)
    }

    @Test fun `editing loads values, fixes the app, and updates in place`() {
        repo.limits.value = listOf(AppLimit(id = 4, packageName = "com.a", dailyLimitMinutes = 30, warningThresholdPercent = 60))
        val vm = vm(4)
        assertEquals("com.a", vm.uiState.value.packageName)
        assertEquals("30", vm.uiState.value.limitText)

        vm.onAppSelected("com.other") // must be ignored while editing
        assertEquals("com.a", vm.uiState.value.packageName)

        vm.onLimitChange("45")
        vm.save()
        assertEquals(45, repo.limits.value.single().dailyLimitMinutes)
        assertEquals(4L, repo.limits.value.single().id)
    }

    @Test fun `missing limit produces a load error`() = assertNotNull(vm(77).uiState.value.loadError)

    @Test fun `delete removes the limit`() {
        repo.limits.value = listOf(AppLimit(id = 4, packageName = "com.a", dailyLimitMinutes = 30))
        val vm = vm(4)
        vm.delete()
        assertTrue(repo.limits.value.isEmpty())
        assertNull(vm.uiState.value.saveError)
    }
}
