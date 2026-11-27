package com.dailyflow.domain

import com.dailyflow.domain.model.ReminderAction
import com.dailyflow.domain.usecase.EvaluateReminderUseCase
import com.dailyflow.domain.usecase.GetActiveRoutinesUseCase
import com.dailyflow.domain.usecase.RecordReminderUseCase
import com.dailyflow.testing.FakeRoutineExecutionRepository
import com.dailyflow.testing.FakeRoutineRepository
import com.dailyflow.testing.MutableClock
import com.dailyflow.testing.at
import com.dailyflow.testing.routine
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Instant
import java.time.LocalTime

/** Clock 10:00 UTC Thursday; routine 09:30-10:30 on com.insta. */
class EvaluateReminderUseCaseTest {
    private val clock = MutableClock(at("2026-11-26T10:00:00Z"))
    private val repo = FakeRoutineRepository()
    private val executions = FakeRoutineExecutionRepository()
    private val evaluate = EvaluateReminderUseCase(GetActiveRoutinesUseCase(repo, clock), executions, clock)
    private val record = RecordReminderUseCase(executions, clock)
    private val base = routine(id = 1, title = "Study", time = LocalTime.of(9, 30), durationMinutes = 60, packages = setOf("com.insta", "com.tube"))

    init { repo.routines.value = listOf(base) }

    @Test fun `matching foreground app of an active routine yields a candidate`() = runTest {
        val c = evaluate("com.insta")!!
        assertEquals("Study", c.routine.title)
        assertEquals(at("2026-11-26T09:30:00Z"), c.occurrence.start)
    }

    @Test fun `any of the selected apps matches`() = runTest { assertNotNull(evaluate("com.tube")) }

    @Test fun `app that is not selected does not match`() = runTest { assertNull(evaluate("com.other")) }

    @Test fun `no foreground app does not match`() = runTest { assertNull(evaluate(null)) }

    @Test fun `disabled routine never matches`() = runTest {
        repo.routines.value = listOf(base.copy(enabled = false))
        assertNull(evaluate("com.insta"))
    }

    @Test fun `outside the window nothing matches`() = runTest {
        clock.now = at("2026-11-26T10:30:00Z") // end is exclusive
        assertNull(evaluate("com.insta"))
        clock.now = at("2026-11-26T09:29:59Z")
        assertNull(evaluate("com.insta"))
    }

    @Test fun `once shown, reopening the app is blocked again during the 10 minute blockade`() = runTest {
        record.shown(evaluate("com.insta")!!) // first alert at 10:00
        assertNotNull(evaluate("com.insta"))
        clock.advanceMinutes(9)
        assertNotNull("still inside the blockade", evaluate("com.insta"))
        assertNotNull("any app of the routine is blocked", evaluate("com.tube"))
    }

    @Test fun `blockade ends 10 minutes after the first alert, not after each re-show`() = runTest {
        record.shown(evaluate("com.insta")!!)            // 10:00 first alert
        clock.advanceMinutes(6)
        record.shown(evaluate("com.insta")!!)            // 10:06 re-shown; must NOT extend the blockade
        clock.advanceMinutes(4)                           // 10:10
        assertNull(evaluate("com.insta"))
    }

    @Test fun `blockade outlasts the routine window`() = runTest {
        // 2-minute routine 10:00-10:02: first alert at 10:00, still blocked at 10:08.
        repo.routines.value = listOf(base.copy(scheduledTime = LocalTime.of(10, 0), durationMinutes = 2))
        record.shown(evaluate("com.insta")!!)
        clock.advanceMinutes(8)
        assertNotNull(evaluate("com.insta"))
        clock.advanceMinutes(2)
        assertNull(evaluate("com.insta"))
    }

    @Test fun `without a first alert a finished window never produces one`() = runTest {
        repo.routines.value = listOf(base.copy(scheduledTime = LocalTime.of(10, 0), durationMinutes = 2))
        clock.advanceMinutes(5)
        assertNull(evaluate("com.insta"))
    }

    @Test fun `candidate lasts until the end of its blockade`() = runTest {
        assertEquals(at("2026-11-26T10:10:00Z"), evaluate("com.insta")!!.activeUntil)
        record.shown(evaluate("com.insta")!!)
        clock.advanceMinutes(3)
        assertEquals(at("2026-11-26T10:10:00Z"), evaluate("com.insta")!!.activeUntil)
    }

    @Test fun `go home keeps the blockade running`() = runTest {
        val c = evaluate("com.insta")!!
        record.shown(c)
        record.action(c, ReminderAction.GO_HOME)
        assertNotNull(evaluate("com.insta"))
    }

    @Test fun `dismiss and continue-anyway do not end the blockade`() = runTest {
        val c = evaluate("com.insta")!!
        record.shown(c)
        record.action(c, ReminderAction.DISMISS)
        assertNotNull(evaluate("com.insta"))
    }

    @Test fun `start task ends the blockade early`() = runTest {
        val c = evaluate("com.insta")!!
        record.shown(c)
        record.action(c, ReminderAction.START_TASK)
        assertNull(evaluate("com.insta"))
    }

    @Test fun `started occurrences stay finished`() = runTest {
        repo.routines.value = listOf(base.copy(id = 7))
        record.action(evaluate("com.insta")!!, ReminderAction.START_TASK)
        assertNull(evaluate("com.insta"))
    }

    @Test fun `completed occurrence is not reminded`() = runTest {
        executions.completed.value = listOf(1L to at("2026-11-26T09:30:00Z"))
        assertNull(evaluate("com.insta"))
    }

    @Test fun `snoozed occurrence returns after the snooze expires and not before`() = runTest {
        record.action(evaluate("com.insta")!!, ReminderAction.REMIND_LATER) // snooze 10 min -> 10:10
        assertNull(evaluate("com.insta"))
        clock.advanceMinutes(9)
        assertNull(evaluate("com.insta"))
        clock.advanceMinutes(1)
        assertNotNull(evaluate("com.insta"))
    }

    @Test fun `a new occurrence on another day is a fresh reminder`() = runTest {
        val c = evaluate("com.insta")!!
        record.shown(c); record.action(c, ReminderAction.START_TASK)
        clock.now = at("2026-11-27T09:45:00Z")
        assertNotNull(evaluate("com.insta"))
    }

    @Test fun `two routines for one app are offered one after another`() = runTest {
        repo.routines.value = listOf(
            base,
            routine(id = 2, title = "Second", time = LocalTime.of(9, 45), durationMinutes = 60, packages = setOf("com.insta")),
        )
        val first = evaluate("com.insta")!!
        assertEquals("Study", first.routine.title) // earliest start first
        record.shown(first)
        assertEquals("first stays in force while its blockade runs", "Study", evaluate("com.insta")!!.routine.title)
        record.action(first, ReminderAction.START_TASK)
        assertEquals("Second", evaluate("com.insta")!!.routine.title)
    }

    @Test fun `snooze duration is ten minutes`() = runTest {
        record.action(evaluate("com.insta")!!, ReminderAction.REMIND_LATER)
        val state = executions.reminderStates.single()
        assertEquals(Instant.parse("2026-11-26T10:10:00Z"), state.snoozedUntil)
    }
}
