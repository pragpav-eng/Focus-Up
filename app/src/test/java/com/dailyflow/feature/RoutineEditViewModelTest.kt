package com.dailyflow.feature

import androidx.lifecycle.SavedStateHandle
import com.dailyflow.R
import com.dailyflow.app.navigation.Routes
import com.dailyflow.domain.model.InstalledApp
import com.dailyflow.domain.usecase.DeleteRoutineUseCase
import com.dailyflow.domain.usecase.GetInstalledAppsUseCase
import com.dailyflow.domain.usecase.GetRoutineUseCase
import com.dailyflow.domain.usecase.SaveRoutineUseCase
import com.dailyflow.feature.routines.RoutineEditViewModel
import com.dailyflow.testing.FakeInstalledAppsRepository
import com.dailyflow.testing.FakeRoutineRepository
import com.dailyflow.testing.MainDispatcherRule
import com.dailyflow.testing.routine
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalTime

class RoutineEditViewModelTest {
    @get:Rule val mainRule = MainDispatcherRule()
    private val repo = FakeRoutineRepository()
    private val apps = FakeInstalledAppsRepository(listOf(InstalledApp("com.a", "Alpha")))

    private fun vm(id: Long? = null) = RoutineEditViewModel(
        SavedStateHandle(if (id == null) emptyMap() else mapOf(Routes.ARG_ROUTINE_ID to id)),
        GetRoutineUseCase(repo), SaveRoutineUseCase(repo), DeleteRoutineUseCase(repo), GetInstalledAppsUseCase(apps),
    )

    @Test fun `new routine starts with sensible defaults and app labels`() {
        val s = vm().uiState.value
        assertFalse(s.isEditing)
        assertFalse(s.isLoading)
        assertEquals(7, s.repeatDays.size)
        assertEquals("Alpha", s.appLabels["com.a"])
    }

    @Test fun `blank title and bad duration are reported and nothing is saved`() = runTest {
        val vm = vm()
        vm.onDurationChange("0")
        vm.save()
        val s = vm.uiState.value
        assertEquals(R.string.error_title_required, s.titleError)
        assertEquals(R.string.error_duration_invalid, s.durationError)
        assertTrue(repo.routines.value.isEmpty())
        assertFalse(s.finished)
    }

    @Test fun `no repeat days is reported`() {
        val vm = vm()
        DayOfWeek.entries.forEach(vm::onDayToggle)
        vm.onTitleChange("x")
        vm.save()
        assertEquals(R.string.error_days_required, vm.uiState.value.daysError)
    }

    @Test fun `editing a field clears its error`() {
        val vm = vm()
        vm.save()
        assertNotNull(vm.uiState.value.titleError)
        vm.onTitleChange("Gym")
        assertNull(vm.uiState.value.titleError)
    }

    @Test fun `valid form saves routine with apps and finishes`() = runTest {
        val vm = vm()
        vm.onTitleChange("  Morning  ")
        vm.onTimeChange(LocalTime.of(6, 45))
        vm.onDurationChange("45")
        vm.onAppsSelected(setOf("com.a"))
        vm.save()

        val saved = repo.routines.value.single()
        assertEquals("Morning", saved.title)
        assertEquals(LocalTime.of(6, 45), saved.scheduledTime)
        assertEquals(45, saved.durationMinutes)
        assertEquals(setOf("com.a"), saved.selectedPackages)
        assertTrue(vm.uiState.value.finished)
    }

    @Test fun `duration input keeps digits only`() {
        val vm = vm()
        vm.onDurationChange("4a5-")
        assertEquals("45", vm.uiState.value.durationText)
    }

    @Test fun `editing loads the existing routine and saves in place`() = runTest {
        repo.routines.value = listOf(routine(id = 5, title = "Old", packages = setOf("com.a")))
        val vm = vm(5)
        assertEquals("Old", vm.uiState.value.title)
        assertEquals(setOf("com.a"), vm.uiState.value.selectedPackages)

        vm.onTitleChange("New")
        vm.save()
        assertEquals(listOf("New"), repo.routines.value.map { it.title })
        assertEquals(5L, repo.routines.value.single().id)
    }

    @Test fun `missing routine produces a load error`() {
        val s = vm(99).uiState.value
        assertNotNull(s.loadError)
        assertFalse(s.isLoading)
    }

    @Test fun `save failure is exposed and does not finish`() {
        repo.failOnSave = true
        val vm = vm()
        vm.onTitleChange("x")
        vm.save()
        assertNotNull(vm.uiState.value.saveError)
        assertFalse(vm.uiState.value.finished)
        assertFalse(vm.uiState.value.isSaving)
    }

    @Test fun `delete removes the routine and finishes`() {
        repo.routines.value = listOf(routine(id = 5))
        val vm = vm(5)
        vm.delete()
        assertTrue(repo.routines.value.isEmpty())
        assertTrue(vm.uiState.value.finished)
    }

    @Test fun `unresolvable app labels do not break the form`() {
        apps.fail = true
        assertTrue(vm().uiState.value.appLabels.isEmpty())
    }

    @Test fun `block mode is off by default, saved when turned on, and reloaded when editing`() = runTest {
        val vm = vm()
        assertFalse(vm.uiState.value.blockMode)
        vm.onTitleChange("Focus")
        vm.onBlockModeChange(true)
        vm.save()
        assertTrue(repo.routines.value.single().blockMode)

        val reopened = vm(repo.routines.value.single().id)
        assertTrue(reopened.uiState.value.blockMode)
    }
}
