package com.dailyflow.feature

import com.dailyflow.core.ui.UiState
import com.dailyflow.domain.usecase.DeleteRoutineUseCase
import com.dailyflow.domain.usecase.GetInstalledAppsUseCase
import com.dailyflow.domain.usecase.ObserveRoutinesUseCase
import com.dailyflow.domain.usecase.SaveRoutineUseCase
import com.dailyflow.feature.routines.RoutinesViewModel
import com.dailyflow.testing.FakeInstalledAppsRepository
import com.dailyflow.testing.FakeRoutineRepository
import com.dailyflow.testing.MainDispatcherRule
import com.dailyflow.testing.keepActive
import com.dailyflow.testing.routine
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class RoutinesViewModelTest {
    @get:Rule val mainRule = MainDispatcherRule()
    private val repo = FakeRoutineRepository()

    private fun vm() = RoutinesViewModel(ObserveRoutinesUseCase(repo), SaveRoutineUseCase(repo), DeleteRoutineUseCase(repo), GetInstalledAppsUseCase(FakeInstalledAppsRepository()))

    @Test fun `no routines yields Empty then Content once one exists`() = runTest {
        val vm = vm().also { keepActive(it.uiState) }
        assertEquals(UiState.Empty, vm.uiState.value.list)

        repo.routines.value = listOf(routine(id = 1, title = "Run"))
        val list = vm.uiState.value.list
        assertTrue(list is UiState.Content && list.data.single().title == "Run")
    }

    @Test fun `toggling enabled persists`() = runTest {
        repo.routines.value = listOf(routine(id = 1))
        val vm = vm().also { keepActive(it.uiState) }
        vm.setEnabled(repo.routines.value.single(), false)
        assertFalse(repo.routines.value.single().enabled)
    }

    @Test fun `delete removes routine`() = runTest {
        repo.routines.value = listOf(routine(id = 1), routine(id = 2))
        val vm = vm().also { keepActive(it.uiState) }
        vm.delete(1)
        assertEquals(listOf(2L), repo.routines.value.map { it.id })
    }

    @Test fun `failed toggle surfaces a message that can be cleared`() = runTest {
        repo.routines.value = listOf(routine(id = 1))
        val vm = vm().also { keepActive(it.uiState) }
        repo.failOnSave = true
        vm.setEnabled(repo.routines.value.single(), false)
        assertNotNull(vm.uiState.value.userMessage)
        vm.messageShown()
        assertNull(vm.uiState.value.userMessage)
    }
}
