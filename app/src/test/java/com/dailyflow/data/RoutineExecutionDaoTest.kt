package com.dailyflow.data

import com.dailyflow.data.local.entity.RoutineEntity
import com.dailyflow.data.local.entity.RoutineExecutionEntity
import com.dailyflow.data.local.entity.RoutineExecutionStatus
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class RoutineExecutionDaoTest : DaoTestBase() {
    private suspend fun routineId(): Long = db.routineDao().upsertRoutine(
        RoutineEntity(0, "R", "", 420, 30, 127, true, 1, 1), emptySet(),
    )

    private val done = RoutineExecutionStatus.COMPLETED.name

    @Test fun `completed ids are limited to the time window and status`() = runTest {
        val a = routineId(); val b = routineId(); val c = routineId()
        val dao = db.routineExecutionDao()
        dao.insert(RoutineExecutionEntity(routineId = a, scheduledAtEpochMs = 100, status = done))
        dao.insert(RoutineExecutionEntity(routineId = b, scheduledAtEpochMs = 200, status = done)) // end is exclusive
        dao.insert(RoutineExecutionEntity(routineId = c, scheduledAtEpochMs = 150, status = RoutineExecutionStatus.SKIPPED.name))

        assertEquals(listOf(a), dao.observeRoutineIdsWithStatus(done, 100, 200).first())
    }

    @Test fun `duplicate completions are reported once`() = runTest {
        val a = routineId()
        val dao = db.routineExecutionDao()
        repeat(2) { dao.insert(RoutineExecutionEntity(routineId = a, scheduledAtEpochMs = 150, status = done)) }
        assertEquals(listOf(a), dao.observeRoutineIdsWithStatus(done, 100, 200).first())
    }

    @Test fun `delete clears only matching routine, status and window`() = runTest {
        val a = routineId(); val b = routineId()
        val dao = db.routineExecutionDao()
        dao.insert(RoutineExecutionEntity(routineId = a, scheduledAtEpochMs = 150, status = done))
        dao.insert(RoutineExecutionEntity(routineId = a, scheduledAtEpochMs = 500, status = done)) // other day
        dao.insert(RoutineExecutionEntity(routineId = b, scheduledAtEpochMs = 150, status = done))

        dao.deleteWithStatus(a, done, 100, 200)

        assertEquals(listOf(b), dao.observeRoutineIdsWithStatus(done, 100, 200).first())
        assertEquals(listOf(a), dao.observeRoutineIdsWithStatus(done, 400, 600).first())
    }
}
