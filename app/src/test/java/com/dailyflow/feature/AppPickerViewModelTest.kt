package com.dailyflow.feature

import com.dailyflow.core.ui.UiState
import com.dailyflow.domain.model.InstalledApp
import com.dailyflow.domain.usecase.GetInstalledAppsUseCase
import com.dailyflow.feature.apppicker.AppPickerViewModel
import com.dailyflow.testing.FakeInstalledAppsRepository
import com.dailyflow.testing.MainDispatcherRule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class AppPickerViewModelTest {
    @get:Rule val mainRule = MainDispatcherRule()
    private val repo = FakeInstalledAppsRepository(
        listOf(InstalledApp("com.a", "Alpha"), InstalledApp("com.b", "Beta Browser")),
    )

    private fun content(vm: AppPickerViewModel) = (vm.uiState.value.content as UiState.Content).data.map { it.packageName }

    @Test fun `loads all apps`() = assertEquals(listOf("com.a", "com.b"), content(AppPickerViewModel(GetInstalledAppsUseCase(repo))))

    @Test fun `query filters by label case-insensitively and by package`() {
        val vm = AppPickerViewModel(GetInstalledAppsUseCase(repo))
        vm.onQueryChange("brow")
        assertEquals(listOf("com.b"), content(vm))
        vm.onQueryChange("COM.A")
        assertEquals(listOf("com.a"), content(vm))
    }

    @Test fun `no match yields Empty and clearing the query restores the list`() {
        val vm = AppPickerViewModel(GetInstalledAppsUseCase(repo))
        vm.onQueryChange("zzz")
        assertEquals(UiState.Empty, vm.uiState.value.content)
        vm.onQueryChange("")
        assertEquals(2, content(vm).size)
    }

    @Test fun `no installed apps yields Empty`() {
        assertEquals(UiState.Empty, AppPickerViewModel(GetInstalledAppsUseCase(FakeInstalledAppsRepository())).uiState.value.content)
    }

    @Test fun `failure yields Error and refresh recovers`() {
        repo.fail = true
        val vm = AppPickerViewModel(GetInstalledAppsUseCase(repo))
        assertTrue(vm.uiState.value.content is UiState.Error)
        repo.fail = false
        vm.refresh()
        assertEquals(2, content(vm).size)
    }
}
