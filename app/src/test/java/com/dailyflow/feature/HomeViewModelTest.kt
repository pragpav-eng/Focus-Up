package com.dailyflow.feature

import com.dailyflow.core.ui.UiState
import com.dailyflow.domain.model.AppLimit
import com.dailyflow.domain.model.InstalledApp
import com.dailyflow.domain.model.RepeatDays
import com.dailyflow.domain.usecase.GetInstalledAppsUseCase
import com.dailyflow.domain.usecase.GetMonitoringReadinessUseCase
import com.dailyflow.testing.FakeSystemAccessChecker
import com.dailyflow.domain.model.MonitoringReadiness
import com.dailyflow.domain.usecase.ObserveAppLimitsUseCase
import com.dailyflow.domain.usecase.ObserveTodayRoutinesUseCase
import com.dailyflow.domain.usecase.SetRoutineCompletedTodayUseCase
import com.dailyflow.feature.home.HomeContent
import com.dailyflow.feature.home.HomeViewModel
import com.dailyflow.testing.FakeAppLimitRepository
import com.dailyflow.testing.FakeInstalledAppsRepository
import com.dailyflow.testing.FakeRoutineExecutionRepository
import com.dailyflow.testing.FakeRoutineRepository
import com.dailyflow.testing.FixedClock
import com.dailyflow.testing.MainDispatcherRule
import com.dailyflow.testing.keepActive
import com.dailyflow.testing.routine
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalTime

class HomeViewModelTest {
    @get:Rule val mainRule = MainDispatcherRule()
    private val routines = FakeRoutineRepository()
    private val limits = FakeAppLimitRepository()
    private val executions = FakeRoutineExecutionRepository()
    private val access = FakeSystemAccessChecker()
    private val tasks = com.dailyflow.testing.FakeTaskRepository()

    private fun vm() = HomeViewModel(
        ObserveTodayRoutinesUseCase(routines, executions, FixedClock),
        ObserveAppLimitsUseCase(limits),
        SetRoutineCompletedTodayUseCase(executions, FixedClock),
        GetMonitoringReadinessUseCase(access),
        com.dailyflow.domain.usecase.ObservePendingTasksUseCase(tasks),
        GetInstalledAppsUseCase(FakeInstalledAppsRepository(listOf(InstalledApp("com.a", "Alpha")))),
    )

    private fun HomeViewModel.content() = (uiState.value.content as UiState.Content<HomeContent>).data

    @Test fun `empty database gives zero counts, not an error`() = runTest {
        val vm = vm().also { keepActive(it.uiState) }
        val c = vm.content()
        assertEquals(0, c.pendingCount)
        assertEquals(0, c.completedCount)
        assertEquals(emptyList<Any>(), c.limits)
    }

    @Test fun `only enabled routines due today are listed in time order`() = runTest {
        // FixedClock is a Thursday.
        routines.routines.value = listOf(
            routine(id = 1, title = "Late", time = LocalTime.of(21, 0), days = RepeatDays(setOf(DayOfWeek.THURSDAY))),
            routine(id = 2, title = "Early", time = LocalTime.of(6, 0)),
            routine(id = 3, title = "Other day", days = RepeatDays(setOf(DayOfWeek.FRIDAY))),
            routine(id = 4, title = "Disabled", enabled = false),
        )
        val vm = vm().also { keepActive(it.uiState) }
        assertEquals(listOf("Early", "Late"), vm.content().todayRoutines.map { it.routine.title })
        assertEquals(2, vm.content().pendingCount)
    }

    @Test fun `completing and un-completing updates pending and completed counts`() = runTest {
        routines.routines.value = listOf(routine(id = 1), routine(id = 2))
        val vm = vm().also { keepActive(it.uiState) }

        vm.setRoutineCompleted(vm.content().todayRoutines.first(), true)
        assertEquals(1, vm.content().completedCount)
        assertEquals(1, vm.content().pendingCount)

        vm.setRoutineCompleted(vm.content().todayRoutines.first { it.completed }, false)
        assertEquals(0, vm.content().completedCount)
        assertEquals(2, vm.content().pendingCount)
    }

    @Test fun `limits are shown with resolved labels, falling back to package name`() = runTest {
        limits.limits.value = listOf(
            AppLimit(id = 1, packageName = "com.a", dailyLimitMinutes = 30),
            AppLimit(id = 2, packageName = "com.gone", dailyLimitMinutes = 10),
        )
        val vm = vm().also { keepActive(it.uiState) }
        assertEquals(listOf("Alpha", "com.gone"), vm.content().limits.map { it.label })
    }

    @Test fun `banner appears only when todays routines have apps and required access is missing`() = runTest {
        routines.routines.value = listOf(routine(id = 1, packages = setOf("com.a")))
        val vm = vm().also { keepActive(it.uiState) }
        assertEquals(false, vm.content().remindersBlocked)

        access.value = MonitoringReadiness(usageAccess = false, overlay = true, exactAlarms = true, notifications = true)
        vm.refreshReadiness()
        assertEquals(true, vm.content().remindersBlocked)

        routines.routines.value = listOf(routine(id = 1, packages = emptySet()))
        assertEquals(false, vm.content().remindersBlocked)
    }

    @Test fun `home lists pending tasks, most important first, and hides finished ones`() = runTest {
        tasks.tasks.value = listOf(
            com.dailyflow.domain.model.Task(id = 1, title = "Low", priority = 5, createdAt = java.time.Instant.ofEpochSecond(1)),
            com.dailyflow.domain.model.Task(id = 2, title = "Urgent", priority = 1, createdAt = java.time.Instant.ofEpochSecond(2)),
            com.dailyflow.domain.model.Task(id = 3, title = "Done", priority = 1, done = true, createdAt = java.time.Instant.ofEpochSecond(3)),
        )
        val vm = vm().also { keepActive(it.uiState) }
        assertEquals(listOf("Urgent", "Low"), vm.content().tasks.map { it.title })
    }
}
