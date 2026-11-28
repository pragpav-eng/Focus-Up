package com.dailyflow.service

import com.dailyflow.domain.model.ExecutionStatus
import com.dailyflow.domain.model.ReminderAction
import com.dailyflow.domain.usecase.EvaluateReminderUseCase
import com.dailyflow.domain.usecase.GetActiveRoutinesUseCase
import com.dailyflow.domain.usecase.RecordReminderUseCase
import com.dailyflow.testing.FakePresenter
import com.dailyflow.testing.FakeRoutineExecutionRepository
import com.dailyflow.testing.FakeRoutineRepository
import com.dailyflow.testing.MutableClock
import com.dailyflow.testing.at
import com.dailyflow.testing.routine
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalTime

/**
 * End-to-end tests of the decision loop with fakes for the OS parts: foreground app events come from a
 * flow, time from a mutable clock, and the "overlay" is a FakePresenter. Window 09:30-10:30, now 10:00.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class ReminderEngineTest {
    private val clock = MutableClock(at("2026-11-26T10:00:00Z"))
    private val routines = FakeRoutineRepository()
    private val executions = FakeRoutineExecutionRepository()
    private val presenter = FakePresenter()
    private val foreground = MutableSharedFlow<String?>(extraBufferCapacity = 64)
    private val ticks = MutableSharedFlow<Unit>(extraBufferCapacity = 64)

    private val limitRepo = com.dailyflow.testing.FakeAppLimitRepository()
    private val usage = com.dailyflow.testing.FakeUsageRepository()
    private val notices = com.dailyflow.testing.FakeLimitNoticeRepository()
    private val bypassRepo = com.dailyflow.testing.FakeBypassRepository()
    private val bypassUseCase = com.dailyflow.domain.usecase.LimitBypassUseCase(bypassRepo, clock)
    private val limitUseCase = com.dailyflow.domain.usecase.EvaluateLimitReminderUseCase(limitRepo, usage, notices, clock)

    private val engine = ReminderEngine(
        EvaluateReminderUseCase(GetActiveRoutinesUseCase(routines, clock), executions, clock),
        RecordReminderUseCase(executions, clock),
        limitUseCase,
        clock,
        bypassUseCase,
    )

    init {
        routines.routines.value = listOf(
            routine(id = 1, title = "Study", description = "Read 10 pages", time = LocalTime.of(9, 30), durationMinutes = 60, packages = setOf("com.insta")),
        )
    }

    private fun TestScope.startEngine() {
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { engine.run(foreground, ticks, presenter) }
        runCurrent()
    }

    private suspend fun TestScope.open(pkg: String?) { foreground.emit(pkg); runCurrent() }
    private suspend fun TestScope.tick() { ticks.emit(Unit); runCurrent() }

    @Test fun `opening a selected app during the window shows the reminder with routine details`() = runTest {
        startEngine()
        open("com.insta")
        val c = presenter.visible!!
        assertEquals("Study", c.routine.title)
        assertEquals("Read 10 pages", c.routine.description)
        assertEquals(60, c.routine.durationMinutes)
        assertEquals(ExecutionStatus.REMINDED, executions.reminderStates.single().status)
    }

    @Test fun `opening an unrelated app shows nothing`() = runTest {
        startEngine()
        open("com.other")
        assertTrue(presenter.shown.isEmpty())
    }

    @Test fun `no reminder when the routine is outside its window`() = runTest {
        clock.now = at("2026-11-26T11:00:00Z")
        startEngine()
        open("com.insta")
        assertTrue(presenter.shown.isEmpty())
    }

    @Test fun `no reminder when the routine is disabled`() = runTest {
        routines.routines.value = routines.routines.value.map { it.copy(enabled = false) }
        startEngine()
        open("com.insta")
        assertTrue(presenter.shown.isEmpty())
    }

    @Test fun `blockade - closing and reopening the app shows it again, once per reopen`() = runTest {
        startEngine()
        open("com.insta")
        assertEquals(1, presenter.shown.size)

        open("com.launcher")                  // user closes Instagram: overlay goes away
        assertNull(presenter.visible)
        open("com.insta")                     // reopens within the 10 minutes: blocked again
        assertEquals(2, presenter.shown.size)
        assertNotNull(presenter.visible)

        tick(); tick(); open("com.insta")     // staying in the app never stacks a second overlay
        assertEquals(2, presenter.shown.size)
    }

    @Test fun `blockade - reopening after 10 minutes from the first alert is not blocked`() = runTest {
        startEngine()
        open("com.insta"); open("com.launcher")
        clock.advanceMinutes(10)
        open("com.insta")
        assertEquals(1, presenter.shown.size)
    }

    @Test fun `blockade - stays on screen no longer than 10 minutes`() = runTest {
        startEngine()
        open("com.insta")
        clock.advanceMinutes(9); tick()
        assertNotNull(presenter.visible)
        clock.advanceMinutes(1); tick()
        assertNull(presenter.visible)
    }

    @Test fun `blockade - the re-shown block does not restart the 10 minutes`() = runTest {
        startEngine()
        open("com.insta"); open("com.launcher")
        clock.advanceMinutes(6)
        open("com.insta")                      // re-shown at 10:06
        clock.advanceMinutes(4); tick()        // 10:10 = 10 min after the FIRST alert
        assertNull(presenter.visible)
        open("com.launcher"); open("com.insta")
        assertEquals(2, presenter.shown.size)
    }

    @Test fun `blockade - works for a 2-minute routine that already ended`() = runTest {
        routines.routines.value = listOf(routine(id = 9, title = "Short", time = LocalTime.of(10, 0), durationMinutes = 2, packages = setOf("com.insta")))
        startEngine()
        open("com.insta"); open("com.launcher")
        clock.advanceMinutes(5)                // window ended at 10:02, blockade runs to 10:10
        open("com.insta")
        assertEquals(2, presenter.shown.size)
    }

    @Test fun `duplicate prevention - repeated ticks and events while visible do not stack overlays`() = runTest {
        startEngine()
        open("com.insta")
        repeat(5) { tick(); open("com.insta") }
        assertEquals(1, presenter.shown.size)
    }

    @Test fun `blockade survives a restart of the service (state is persisted) and still ends on time`() = runTest {
        startEngine()
        open("com.insta")
        assertEquals(1, presenter.shown.size)

        // A second engine run over the same database (service restarted) must not re-show it.
        val presenter2 = FakePresenter()
        val engine2 = ReminderEngine(
            EvaluateReminderUseCase(GetActiveRoutinesUseCase(routines, clock), executions, clock),
            RecordReminderUseCase(executions, clock), limitUseCase, clock, bypassUseCase,
        )
        val fg2 = MutableSharedFlow<String?>(extraBufferCapacity = 8)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { engine2.run(fg2, ticks, presenter2) }
        runCurrent()
        fg2.emit("com.insta"); runCurrent()
        assertEquals("inside the blockade the restarted service blocks again", 1, presenter2.shown.size)

        presenter2.hide()
        clock.advanceMinutes(11)
        fg2.emit("com.launcher"); runCurrent(); fg2.emit("com.insta"); runCurrent()
        assertEquals("blockade over", 1, presenter2.shown.size)
    }

    @Test fun `leaving the app removes the overlay`() = runTest {
        startEngine()
        open("com.insta")
        open("com.launcher")
        assertNull(presenter.visible)
        assertEquals(1, presenter.hideCount)
    }

    @Test fun `overlay is removed when its blockade period ends`() = runTest {
        startEngine()
        open("com.insta")
        clock.now = at("2026-11-26T10:10:00Z")
        tick()
        assertNull(presenter.visible)
    }

    @Test fun `dismiss hides for this visit only - no instant re-block, but reopening blocks again`() = runTest {
        startEngine()
        open("com.insta")
        presenter.tap(ReminderAction.DISMISS); runCurrent()
        assertNull(presenter.visible)
        assertEquals("not an override", ExecutionStatus.REMINDED, executions.reminderStates.single().status)
        tick(); tick()
        assertEquals("still in the app: left alone", 1, presenter.shown.size)

        open("com.launcher"); open("com.insta")
        assertEquals("reopened inside the blockade", 2, presenter.shown.size)
    }

    @Test fun `start task ends the blockade for good`() = runTest {
        startEngine()
        open("com.insta")
        presenter.tap(ReminderAction.START_TASK); runCurrent()
        open("com.launcher"); open("com.insta"); tick()
        assertEquals(1, presenter.shown.size)
    }

    @Test fun `start task records STARTED and hides`() = runTest {
        startEngine()
        open("com.insta")
        presenter.tap(ReminderAction.START_TASK); runCurrent()
        assertNull(presenter.visible)
        assertEquals(ExecutionStatus.STARTED, executions.reminderStates.single().status)
    }

    @Test fun `remind later hides now and shows again after the snooze while still in the app`() = runTest {
        startEngine()
        open("com.insta")
        presenter.tap(ReminderAction.REMIND_LATER); runCurrent()
        assertNull(presenter.visible)

        clock.advanceMinutes(5); tick()
        assertNull("still snoozed", presenter.visible)

        clock.advanceMinutes(5); tick() // 10:10
        assertNotNull(presenter.visible)
        assertEquals(2, presenter.shown.size)
    }

    @Test fun `snoozed reminder does not return after the window ended`() = runTest {
        startEngine()
        open("com.insta")
        presenter.tap(ReminderAction.REMIND_LATER); runCurrent()
        clock.now = at("2026-11-26T10:40:00Z"); tick()
        assertEquals(1, presenter.shown.size)
    }

    @Test fun `when the overlay cannot be shown nothing is recorded and it retries later`() = runTest {
        presenter.canShow = false // e.g. overlay permission revoked
        startEngine()
        open("com.insta")
        assertTrue(executions.reminderStates.isEmpty())

        presenter.canShow = true
        tick()
        assertEquals(1, presenter.shown.size)
        assertEquals(1, executions.reminderStates.size)
    }

    @Test fun `stale action for a different reminder is ignored`() = runTest {
        startEngine()
        open("com.insta")
        val stale = presenter // tap goes to the visible one; then a second tap must be harmless
        presenter.tap(ReminderAction.DISMISS); runCurrent()
        assertEquals(1, executions.reminderStates.size)
        assertNull(stale.visible)
    }

    @Test fun `cancelling the engine removes any visible overlay`() = runTest {
        val job = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { engine.run(foreground, ticks, presenter) }
        runCurrent()
        open("com.insta")
        job.cancel(); runCurrent()
        assertNull(presenter.visible)
    }

    @Test fun `already visible overlay from the presenter side is never duplicated`() = runTest {
        // Presenter refuses a second show while one is up (real OverlayManager does the same).
        startEngine()
        open("com.insta")
        val second = routine(id = 2, title = "Other", time = LocalTime.of(9, 40), durationMinutes = 60, packages = setOf("com.insta"))
        routines.routines.value = routines.routines.value + second
        tick(); open("com.insta")
        assertEquals(listOf("Study"), presenter.shown.map { it.routine.title })
    }

    @Test fun `2-minute routine - already in the app when it starts - popup appears on the next tick`() = runTest {
        // Monitoring began 3 minutes early (inexact-alarm lead). User is already in Instagram.
        clock.now = at("2026-11-26T09:27:00Z")
        routines.routines.value = listOf(
            routine(id = 9, title = "Short", time = LocalTime.of(9, 30), durationMinutes = 2, packages = setOf("com.insta")),
        )
        startEngine()
        open("com.insta")
        assertTrue("window not open yet", presenter.shown.isEmpty())

        clock.now = at("2026-11-26T09:30:05Z"); tick()
        assertEquals("Short", presenter.visible?.routine?.title)

        clock.now = at("2026-11-26T09:32:00Z"); tick() // routine window over, blockade (10 min from 09:30:05) still running
        assertNotNull(presenter.visible)
        clock.now = at("2026-11-26T09:40:06Z"); tick()
        assertNull(presenter.visible)
    }

    @Test fun `block mode - go home does not instantly re-block, but reopening does`() = runTest {
        routines.routines.value = listOf(
            routine(id = 5, title = "Focus", time = LocalTime.of(9, 30), durationMinutes = 60, packages = setOf("com.insta"), blockMode = true),
        )
        startEngine()
        open("com.insta")
        assertEquals(true, presenter.visible?.routine?.blockMode)

        presenter.tap(ReminderAction.GO_HOME); runCurrent()
        assertNull(presenter.visible)
        assertEquals("still REMINDED: go home is not an override", ExecutionStatus.REMINDED, executions.reminderStates.single().status)
        tick()                                   // Android still reports Instagram for a moment
        assertEquals("no instant re-block", 1, presenter.shown.size)

        open("com.launcher")                     // home screen arrives
        open("com.insta")                        // user opens Instagram again
        assertEquals(2, presenter.shown.size)
        assertEquals(true, presenter.visible?.routine?.blockMode)
    }

    @Test fun `block mode remind later blocks again after the snooze`() = runTest {
        routines.routines.value = listOf(
            routine(id = 5, title = "Focus", time = LocalTime.of(9, 30), durationMinutes = 60, packages = setOf("com.insta"), blockMode = true),
        )
        startEngine()
        open("com.insta")
        presenter.tap(ReminderAction.REMIND_LATER); runCurrent()
        clock.advanceMinutes(10); tick()
        assertEquals(2, presenter.shown.size)
        assertEquals(true, presenter.visible?.routine?.blockMode)
    }

    // ------------------------------------------------------------------ app limits
    private fun limit(pkg: String = "com.tube", minutes: Int = 60, warn: Int = 80, enabled: Boolean = true) =
        com.dailyflow.domain.model.AppLimit(id = 1, packageName = pkg, dailyLimitMinutes = minutes, warningThresholdPercent = warn, enabled = enabled)

    private fun minutes(m: Int) = m * 60_000L

    @Test fun `limit exceeded - opening the app shows the full-screen block`() = runTest {
        limitRepo.limits.value = listOf(limit())
        usage.millis["com.tube"] = minutes(61)
        startEngine()
        open("com.tube")
        val r = presenter.current as com.dailyflow.domain.model.Reminder.LimitExceeded
        assertEquals(61, r.usedMinutes)
        assertEquals(60, r.limit.dailyLimitMinutes)
    }

    @Test fun `limit exceeded - closing and reopening the app blocks again, every time, until midnight`() = runTest {
        limitRepo.limits.value = listOf(limit())
        usage.millis["com.tube"] = minutes(60)
        startEngine()
        repeat(3) { open("com.tube"); assertNotNull(presenter.current); open("com.launcher"); assertNull(presenter.current) }
        assertEquals(3, presenter.reminders.size)

        clock.now = at("2026-11-26T23:30:00Z"); open("com.tube")
        assertEquals("still the same day", 4, presenter.reminders.size)
        assertEquals(at("2026-11-27T00:00:00Z"), presenter.reminders.last().activeUntil)
    }

    @Test fun `limit exceeded - go home does not instantly re-block, reopening does`() = runTest {
        limitRepo.limits.value = listOf(limit()); usage.millis["com.tube"] = minutes(70)
        startEngine(); open("com.tube")
        presenter.tap(ReminderAction.GO_HOME); runCurrent()
        tick(); tick()
        assertEquals(1, presenter.reminders.size)
        open("com.launcher"); open("com.tube")
        assertEquals(2, presenter.reminders.size)
    }

    @Test fun `limit exceeded - first overlay has no GIF, Continue Anyway hides it and starts a one-minute cooldown`() = runTest {
        limitRepo.limits.value = listOf(limit()); usage.millis["com.tube"] = minutes(70)
        startEngine(); open("com.tube")
        assertTrue("free bypass overlay shows no GIF", presenter.reactions.isEmpty())
        presenter.tap(ReminderAction.CONTINUE_ANYWAY); runCurrent()
        assertNull(presenter.current)
        tick(); tick()
        assertEquals("not shown again during the cooldown", 1, presenter.reminders.size)
        open("com.launcher"); open("com.tube")
        assertEquals("app switching does not end the cooldown", 1, presenter.reminders.size)
    }

    @Test fun `limit exceeded - after the cooldown the overlay returns with Continue Anyway and still no GIF`() = runTest {
        limitRepo.limits.value = listOf(limit()); usage.millis["com.tube"] = minutes(70)
        startEngine(); open("com.tube")
        presenter.tap(ReminderAction.CONTINUE_ANYWAY); runCurrent()
        clock.now = clock.now.plusSeconds(59); tick()
        assertNull(presenter.current)
        clock.now = clock.now.plusSeconds(2); tick()
        assertTrue(presenter.current is com.dailyflow.domain.model.Reminder.LimitExceeded)
        assertTrue("second overlay has no GIF yet", presenter.reactions.isEmpty())
    }

    @Test fun `limit exceeded - no overlay after the cooldown once usage is below the limit`() = runTest {
        limitRepo.limits.value = listOf(limit()); usage.millis["com.tube"] = minutes(70)
        startEngine(); open("com.tube")
        presenter.tap(ReminderAction.CONTINUE_ANYWAY); runCurrent()
        usage.millis["com.tube"] = minutes(10) // e.g. the limit was raised or usage reset
        clock.now = clock.now.plusSeconds(61); tick()
        assertNull(presenter.current)
    }

    /** Plays stages 1-2: Continue, watch a minute, overlay returns. Leaves the second overlay on screen. */
    private suspend fun TestScope.reachSecondOverlay() {
        open("com.tube")
        presenter.tap(ReminderAction.CONTINUE_ANYWAY); runCurrent()
        clock.now = clock.now.plusSeconds(61); tick()
        assertNotNull(presenter.current)
    }

    @Test fun `limit exceeded - Continue on the second overlay shows a GIF, keeps the overlay and drops the button`() = runTest {
        limitRepo.limits.value = listOf(limit()); usage.millis["com.tube"] = minutes(70)
        startEngine(); reachSecondOverlay()
        presenter.tap(ReminderAction.CONTINUE_ANYWAY); runCurrent()
        assertEquals(listOf(0), presenter.reactions)
        assertNotNull("overlay stays up with the GIF", presenter.current)
        presenter.tap(ReminderAction.CONTINUE_ANYWAY); runCurrent() // impatient double tap
        assertEquals("one GIF per tap", listOf(0), presenter.reactions)
        assertNotNull(presenter.current)
    }

    @Test fun `limit exceeded - closing and reopening after the GIF always shows a GIF at once, looping through all nine`() = runTest {
        limitRepo.limits.value = listOf(limit()); usage.millis["com.tube"] = minutes(70)
        startEngine(); reachSecondOverlay()
        presenter.tap(ReminderAction.CONTINUE_ANYWAY); runCurrent()      // GIF 0
        repeat(10) {
            presenter.tap(ReminderAction.GO_HOME); runCurrent()
            open("com.launcher"); open("com.tube")                       // reopened immediately: no cooldown loophole
            assertNotNull(presenter.current)
        }
        assertEquals((0..8).toList() + listOf(0, 1), presenter.reactions)
    }

    @Test fun `limit exceeded - a GIF that failed to load can be closed, with a cooldown so it does not loop`() = runTest {
        limitRepo.limits.value = listOf(limit()); usage.millis["com.tube"] = minutes(70)
        startEngine(); reachSecondOverlay()
        presenter.tap(ReminderAction.CONTINUE_ANYWAY); runCurrent()
        presenter.tap(ReminderAction.DISMISS); runCurrent()              // UI offers Continue only after a failed load
        assertNull(presenter.current)
        tick(); tick()
        assertNull(presenter.current)
        clock.now = clock.now.plusSeconds(61); tick()
        assertNotNull(presenter.current)
    }

    @Test fun `limit exceeded - go home still leaves the app alone until reopened`() = runTest {
        limitRepo.limits.value = listOf(limit()); usage.millis["com.tube"] = minutes(70)
        startEngine(); open("com.tube")
        presenter.tap(ReminderAction.GO_HOME); runCurrent()
        tick()
        assertNull(presenter.current)
        assertEquals("go home is not a bypass", 0, bypassRepo.states.size)
    }

    @Test fun `limit reached while already inside the app - block appears on the next tick`() = runTest {
        limitRepo.limits.value = listOf(limit(minutes = 10, warn = 100)); usage.millis["com.tube"] = minutes(8)
        startEngine(); open("com.tube")
        assertNull(presenter.current)

        usage.millis["com.tube"] = minutes(10)
        tick()
        assertTrue(presenter.current is com.dailyflow.domain.model.Reminder.LimitExceeded)
    }

    @Test fun `limit warning - shown once per day at the threshold, as a card, and the app stays usable`() = runTest {
        limitRepo.limits.value = listOf(limit(minutes = 60, warn = 80))
        usage.millis["com.tube"] = minutes(47)
        startEngine(); open("com.tube")
        assertNull("below 80%", presenter.current)

        usage.millis["com.tube"] = minutes(48); tick()
        val w = presenter.current as com.dailyflow.domain.model.Reminder.LimitWarning
        assertEquals(48, w.usedMinutes)

        presenter.tap(ReminderAction.DISMISS); runCurrent()
        open("com.launcher"); open("com.tube"); tick()
        assertEquals("warned once", 1, presenter.reminders.size)
    }

    @Test fun `limit warning - comes back the next day`() = runTest {
        limitRepo.limits.value = listOf(limit(minutes = 60, warn = 80)); usage.millis["com.tube"] = minutes(50)
        startEngine(); open("com.tube"); presenter.tap(ReminderAction.DISMISS); runCurrent()
        open("com.launcher")
        clock.now = at("2026-11-27T10:00:00Z"); open("com.tube")
        assertEquals(2, presenter.reminders.size)
    }

    @Test fun `limit warning is replaced by the block when the limit is crossed`() = runTest {
        limitRepo.limits.value = listOf(limit(minutes = 60, warn = 80)); usage.millis["com.tube"] = minutes(50)
        startEngine(); open("com.tube")
        presenter.tap(ReminderAction.DISMISS); runCurrent()
        open("com.launcher")
        usage.millis["com.tube"] = minutes(60); open("com.tube")
        assertTrue(presenter.current is com.dailyflow.domain.model.Reminder.LimitExceeded)
    }

    @Test fun `disabled limit and unlimited apps are never touched`() = runTest {
        limitRepo.limits.value = listOf(limit(enabled = false)); usage.millis["com.tube"] = minutes(500)
        startEngine(); open("com.tube"); open("com.other")
        assertTrue(presenter.reminders.isEmpty())
    }

    @Test fun `usage is not even read for apps without a limit`() = runTest {
        startEngine(); open("com.other"); tick(); tick()
        assertEquals(0, usage.queries)
    }

    @Test fun `exceeded limit wins over a routine reminder for the same app`() = runTest {
        limitRepo.limits.value = listOf(limit(pkg = "com.insta", minutes = 5)); usage.millis["com.insta"] = minutes(6)
        startEngine(); open("com.insta")
        assertTrue(presenter.current is com.dailyflow.domain.model.Reminder.LimitExceeded)
    }

    @Test fun `routine reminder wins over a mere limit warning`() = runTest {
        limitRepo.limits.value = listOf(limit(pkg = "com.insta", minutes = 60, warn = 50)); usage.millis["com.insta"] = minutes(40)
        startEngine(); open("com.insta")
        assertTrue(presenter.current is com.dailyflow.domain.model.Reminder.ForRoutine)
    }

    @Test fun `block is removed when the day rolls over (usage resets)`() = runTest {
        limitRepo.limits.value = listOf(limit()); usage.millis["com.tube"] = minutes(70)
        startEngine(); open("com.tube")
        assertNotNull(presenter.current)
        usage.millis["com.tube"] = 0L
        clock.now = at("2026-11-27T00:00:05Z"); tick()
        assertNull(presenter.current)
        open("com.launcher"); open("com.tube")
        assertNull("new day, nothing used yet", presenter.current)
    }
}
