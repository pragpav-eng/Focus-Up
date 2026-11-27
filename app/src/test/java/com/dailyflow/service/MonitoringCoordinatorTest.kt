package com.dailyflow.service

import com.dailyflow.domain.model.MonitoringReadiness
import com.dailyflow.domain.usecase.GetMonitoringWindowsUseCase
import com.dailyflow.domain.usecase.DisableFinishedTestRoutinesUseCase
import com.dailyflow.domain.usecase.TEST_ROUTINE_TITLE
import com.dailyflow.domain.usecase.GetMonitoringReadinessUseCase
import com.dailyflow.domain.usecase.GetNextActivationUseCase
import com.dailyflow.domain.usecase.ObserveAppLimitsUseCase
import com.dailyflow.domain.usecase.ObserveRoutinesUseCase
import com.dailyflow.testing.FakeAlarmScheduler
import com.dailyflow.testing.FakeRoutineRepository
import com.dailyflow.testing.FakeServiceController
import com.dailyflow.testing.FakeSystemAccessChecker
import com.dailyflow.testing.FixedClock
import com.dailyflow.testing.at
import com.dailyflow.testing.routine
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.CoroutineScope
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalTime

/** FixedClock = Thursday 10:00 UTC. */
@OptIn(ExperimentalCoroutinesApi::class)
class MonitoringCoordinatorTest {
    private val repo = FakeRoutineRepository()
    private val limits = com.dailyflow.testing.FakeAppLimitRepository()
    private val access = FakeSystemAccessChecker()
    private val alarms = FakeAlarmScheduler()
    private val controller = FakeServiceController()
    private val executions = com.dailyflow.testing.FakeRoutineExecutionRepository()

    private fun coordinator(scope: CoroutineScope) = MonitoringCoordinator(
        GetNextActivationUseCase(repo, FixedClock), GetMonitoringWindowsUseCase(repo, executions, FixedClock),
        GetMonitoringReadinessUseCase(access), alarms, controller, ObserveRoutinesUseCase(repo),
        ObserveAppLimitsUseCase(limits), DisableFinishedTestRoutinesUseCase(repo, executions, FixedClock), scope,
    )

    private val activeWithApps = routine(id = 1, time = LocalTime.of(9, 45), durationMinutes = 60, packages = setOf("com.a"))

    @Test fun `schedules one alarm at the next routine start`() = runTest {
        repo.routines.value = listOf(routine(id = 1, time = LocalTime.of(18, 0)), routine(id = 2, time = LocalTime.of(12, 0)))
        coordinator(backgroundScope).sync("test")
        assertEquals(listOf(at("2026-11-26T12:00:00Z")), alarms.scheduled)
    }

    @Test fun `cancels the alarm when there is nothing to schedule`() = runTest {
        repo.routines.value = listOf(routine(id = 1, enabled = false))
        coordinator(backgroundScope).sync("test")
        assertEquals(listOf(null), alarms.scheduled)
    }

    @Test fun `starts monitoring for an active routine with apps when access is granted`() = runTest {
        repo.routines.value = listOf(activeWithApps)
        val c = coordinator(backgroundScope)
        c.sync("test")
        assertEquals(1, controller.starts)
        assertTrue(c.shouldMonitorNow())
    }

    @Test fun `does not claim to monitor when usage access is missing`() = runTest {
        repo.routines.value = listOf(activeWithApps)
        access.value = MonitoringReadiness(usageAccess = false, overlay = true, exactAlarms = true, notifications = true)
        val c = coordinator(backgroundScope)
        c.sync("test")
        assertEquals(0, controller.starts)
        assertEquals(1, controller.stops)
        assertFalse(c.shouldMonitorNow())
    }

    @Test fun `does not monitor when overlay access is missing`() = runTest {
        repo.routines.value = listOf(activeWithApps)
        access.value = MonitoringReadiness(usageAccess = true, overlay = false, exactAlarms = true, notifications = true)
        assertFalse(coordinator(backgroundScope).shouldMonitorNow())
    }

    @Test fun `exact alarm and notification access are optional`() = runTest {
        repo.routines.value = listOf(activeWithApps)
        access.value = MonitoringReadiness(usageAccess = true, overlay = true, exactAlarms = false, notifications = false)
        assertTrue(coordinator(backgroundScope).shouldMonitorNow())
    }

    @Test fun `no monitoring for an active routine without selected apps`() = runTest {
        repo.routines.value = listOf(activeWithApps.copy(selectedPackages = emptySet()))
        assertFalse(coordinator(backgroundScope).shouldMonitorNow())
    }

    @Test fun `no monitoring outside the window or for disabled routines`() = runTest {
        repo.routines.value = listOf(
            routine(id = 1, time = LocalTime.of(12, 0), packages = setOf("com.a")),
            activeWithApps.copy(id = 2, enabled = false),
        )
        val c = coordinator(backgroundScope)
        c.sync("test")
        assertFalse(c.shouldMonitorNow())
        assertEquals(0, controller.starts)
    }

    @Test fun `editing routines re-syncs automatically`() = runTest {
        val c = coordinator(CoroutineScope(UnconfinedTestDispatcher(testScheduler)))
        c.startObserving(); runCurrent()
        val before = alarms.scheduled.size
        repo.routines.value = listOf(routine(id = 1, time = LocalTime.of(18, 0)))
        runCurrent()
        assertTrue(alarms.scheduled.size > before)
        assertEquals(at("2026-11-26T18:00:00Z"), alarms.scheduled.last())
    }

    // ---- the "2-minute routine at 2:34 with a late inexact alarm" scenario ----

    @Test fun `monitoring is kept ready for a routine that starts within 5 minutes`() = runTest {
        // FixedClock = 10:00. Starts 10:03, lasts 2 minutes.
        repo.routines.value = listOf(routine(id = 1, time = LocalTime.of(10, 3), durationMinutes = 2, packages = setOf("com.a")))
        assertTrue(coordinator(backgroundScope).shouldMonitorNow())
    }

    @Test fun `not started earlier than 5 minutes before the routine`() = runTest {
        repo.routines.value = listOf(routine(id = 1, time = LocalTime.of(10, 6), durationMinutes = 2, packages = setOf("com.a")))
        assertFalse(coordinator(backgroundScope).shouldMonitorNow())
    }

    @Test fun `a routine that already ended is not monitored`() = runTest {
        repo.routines.value = listOf(routine(id = 1, time = LocalTime.of(9, 55), durationMinutes = 2, packages = setOf("com.a")))
        assertFalse(coordinator(backgroundScope).shouldMonitorNow())
    }

    @Test fun `finished test routine is switched off, never deleted, and active or user routines are untouched`() = runTest {
        repo.routines.value = listOf(
            routine(id = 1, title = TEST_ROUTINE_TITLE, time = LocalTime.of(9, 50), durationMinutes = 2),  // over
            routine(id = 2, title = TEST_ROUTINE_TITLE, time = LocalTime.of(9, 59), durationMinutes = 2, packages = setOf("com.a")), // active
            routine(id = 3, title = "Mine", time = LocalTime.of(9, 50), durationMinutes = 2),               // user routine
        )
        coordinator(backgroundScope).sync("test")
        assertEquals(listOf(1L, 2L, 3L), repo.routines.value.map { it.id }.sorted())
        assertEquals(mapOf(1L to false, 2L to true, 3L to true), repo.routines.value.associate { it.id to it.enabled })
    }

    @Test fun `monitoring continues after a window ends while a blockade is running, then stops`() = runTest {
        // 09:58-10:00 routine; first alert at 09:59 => blockade until 10:09. FixedClock is 10:00.
        repo.routines.value = listOf(routine(id = 1, time = LocalTime.of(9, 58), durationMinutes = 2, packages = setOf("com.a")))
        val c = coordinator(backgroundScope)
        assertFalse("window over, nothing reminded", c.shouldMonitorNow())

        executions.reminderStates += com.dailyflow.domain.model.RoutineExecution(
            1, at("2026-11-26T09:58:00Z"), com.dailyflow.domain.model.ExecutionStatus.REMINDED, null, at("2026-11-26T09:59:00Z"),
        )
        assertTrue("blockade still running", c.shouldMonitorNow())

        executions.reminderStates.clear()
        executions.reminderStates += com.dailyflow.domain.model.RoutineExecution(
            1, at("2026-11-26T09:58:00Z"), com.dailyflow.domain.model.ExecutionStatus.REMINDED, null, at("2026-11-26T09:45:00Z"),
        )
        assertFalse("blockade over", c.shouldMonitorNow())
    }

    // ---- app limits keep monitoring on all day ----
    private fun limit(enabled: Boolean = true) = com.dailyflow.domain.model.AppLimit(id = 1, packageName = "com.a", dailyLimitMinutes = 30, enabled = enabled)

    @Test fun `an enabled app limit keeps monitoring on even with no routines`() = runTest {
        limits.limits.value = listOf(limit())
        val c = coordinator(backgroundScope)
        assertTrue(c.shouldMonitorNow())
        c.sync("test")
        assertEquals(1, controller.starts)
    }

    @Test fun `a disabled limit does not`() = runTest {
        limits.limits.value = listOf(limit(enabled = false))
        assertFalse(coordinator(backgroundScope).shouldMonitorNow())
    }

    @Test fun `limits still need the required access`() = runTest {
        limits.limits.value = listOf(limit())
        access.value = MonitoringReadiness(usageAccess = false, overlay = true, exactAlarms = true, notifications = true)
        assertFalse(coordinator(backgroundScope).shouldMonitorNow())
    }

    @Test fun `adding a limit re-syncs automatically`() = runTest {
        val c = coordinator(CoroutineScope(UnconfinedTestDispatcher(testScheduler)))
        c.startObserving(); runCurrent()
        val before = controller.starts
        limits.limits.value = listOf(limit())
        runCurrent()
        assertTrue(controller.starts > before)
    }
}
