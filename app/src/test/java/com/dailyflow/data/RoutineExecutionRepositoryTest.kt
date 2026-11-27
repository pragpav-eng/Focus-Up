package com.dailyflow.data

import com.dailyflow.data.local.entity.RoutineEntity
import com.dailyflow.data.repository.RoutineExecutionRepositoryImpl
import com.dailyflow.domain.model.ExecutionStatus
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Instant

class RoutineExecutionRepositoryTest : DaoTestBase() {
    private val occurrence = Instant.parse("2026-11-26T09:30:00Z")
    private val now = Instant.parse("2026-11-26T10:00:00Z")

    private suspend fun routineId() = db.routineDao().upsertRoutine(RoutineEntity(0, "R", "", 570, 60, 127, true, 1, 1), emptySet())
    private fun repo() = RoutineExecutionRepositoryImpl(db.routineExecutionDao())

    @Test fun `reminder lifecycle updates one row instead of adding rows`() = runTest {
        val id = routineId(); val repo = repo()
        repo.recordReminderState(id, occurrence, ExecutionStatus.REMINDED, null, null, now)
        repo.recordReminderState(id, occurrence, ExecutionStatus.SNOOZED, now.plusSeconds(600), null, now)
        repo.recordReminderState(id, occurrence, ExecutionStatus.REMINDED, null, null, now)

        val rows = repo.getForOccurrence(id, occurrence)
        assertEquals(1, rows.size)
        assertEquals(ExecutionStatus.REMINDED, rows.single().status)
        assertNull(rows.single().snoozedUntil)
    }

    @Test fun `snooze time round-trips`() = runTest {
        val id = routineId(); val repo = repo()
        repo.recordReminderState(id, occurrence, ExecutionStatus.SNOOZED, now.plusSeconds(600), null, now)
        assertEquals(now.plusSeconds(600), repo.getForOccurrence(id, occurrence).single().snoozedUntil)
    }

    @Test fun `started time is kept when the status later changes`() = runTest {
        val id = routineId(); val repo = repo()
        repo.recordReminderState(id, occurrence, ExecutionStatus.STARTED, null, null, now)
        repo.recordReminderState(id, occurrence, ExecutionStatus.SKIPPED, null, null, now.plusSeconds(5))
        val entity = db.routineExecutionDao().getForOccurrence(id, occurrence.toEpochMilli()).single()
        assertEquals(now.toEpochMilli(), entity.startedAtEpochMs)
    }

    @Test fun `completion rows from Home are never overwritten by reminder state`() = runTest {
        val id = routineId(); val repo = repo()
        repo.markCompleted(id, occurrence, now)
        repo.recordReminderState(id, occurrence, ExecutionStatus.REMINDED, null, null, now)

        val statuses = repo.getForOccurrence(id, occurrence).map { it.status }.toSet()
        assertEquals(setOf(ExecutionStatus.COMPLETED, ExecutionStatus.REMINDED), statuses)
    }

    @Test fun `occurrences are independent per routine and per start time`() = runTest {
        val a = routineId(); val b = routineId(); val repo = repo()
        repo.recordReminderState(a, occurrence, ExecutionStatus.REMINDED, null, null, now)
        assertEquals(0, repo.getForOccurrence(b, occurrence).size)
        assertEquals(0, repo.getForOccurrence(a, occurrence.plusSeconds(86_400)).size)
    }

    @Test fun `remindedAt is stored, kept across later updates, and can be cleared with the routine`() = runTest {
        val id = routineId(); val repo = repo()
        repo.recordReminderState(id, occurrence, ExecutionStatus.REMINDED, null, now, now)
        repo.recordReminderState(id, occurrence, ExecutionStatus.REMINDED, null, null, now.plusSeconds(300)) // re-show: null keeps it
        assertEquals(now, repo.getForOccurrence(id, occurrence).single().remindedAt)

        repo.clearForRoutine(id)
        assertEquals(0, repo.getForOccurrence(id, occurrence).size)
    }
}
