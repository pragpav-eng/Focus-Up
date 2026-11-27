package com.dailyflow.data

import com.dailyflow.data.local.entity.RoutineEntity
import com.dailyflow.data.local.entity.RoutineExecutionEntity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RoutineDaoTest : DaoTestBase() {
    private fun entity(id: Long = 0, title: String = "R", minute: Int = 420) = RoutineEntity(
        id = id, title = title, description = "", scheduledMinuteOfDay = minute, durationMinutes = 30,
        repeatDaysMask = 127, enabled = true, createdAtEpochMs = 1, updatedAtEpochMs = 1,
    )

    @Test fun `insert returns generated id and stores apps`() = runTest {
        val id = db.routineDao().upsertRoutine(entity(), setOf("com.a", "com.b"))
        assertTrue(id > 0)
        val loaded = db.routineDao().getRoutineWithApps(id)!!
        assertEquals("R", loaded.routine.title)
        assertEquals(setOf("com.a", "com.b"), loaded.apps.map { it.packageName }.toSet())
    }

    @Test fun `update replaces the selected apps`() = runTest {
        val dao = db.routineDao()
        val id = dao.upsertRoutine(entity(), setOf("com.a", "com.b"))
        dao.upsertRoutine(entity(id = id, title = "Renamed"), setOf("com.b", "com.c"))

        val loaded = dao.getRoutineWithApps(id)!!
        assertEquals("Renamed", loaded.routine.title)
        assertEquals(setOf("com.b", "com.c"), loaded.apps.map { it.packageName }.toSet())
        assertEquals(1, dao.observeRoutinesWithApps().first().size)
    }

    @Test fun `routines are ordered by time then title`() = runTest {
        val dao = db.routineDao()
        dao.upsertRoutine(entity(title = "B", minute = 600), emptySet())
        dao.upsertRoutine(entity(title = "A", minute = 600), emptySet())
        dao.upsertRoutine(entity(title = "Z", minute = 60), emptySet())
        assertEquals(listOf("Z", "A", "B"), dao.observeRoutinesWithApps().first().map { it.routine.title })
    }

    @Test fun `delete cascades to apps and executions`() = runTest {
        val id = db.routineDao().upsertRoutine(entity(), setOf("com.a"))
        db.routineExecutionDao().insert(RoutineExecutionEntity(routineId = id, scheduledAtEpochMs = 5))

        db.routineDao().deleteRoutine(id)

        assertNull(db.routineDao().getRoutineWithApps(id))
        assertTrue(db.routineExecutionDao().observeForRoutine(id).first().isEmpty())
        val orphanApps = db.query("SELECT COUNT(*) FROM routine_apps", null).use { it.moveToFirst(); it.getInt(0) }
        assertEquals(0, orphanApps)
    }

    @Test fun `duplicate package names collapse to one row`() = runTest {
        val id = db.routineDao().upsertRoutine(entity(), setOf("com.a"))
        db.routineDao().upsertRoutine(entity(id = id), setOf("com.a"))
        assertEquals(1, db.routineDao().getRoutineWithApps(id)!!.apps.size)
    }

    @Test fun `block mode persists and defaults to off`() = runTest {
        val dao = db.routineDao()
        val off = dao.upsertRoutine(entity(title = "Off"), emptySet())
        val on = dao.upsertRoutine(entity(title = "On").copy(blockMode = true), emptySet())
        assertEquals(false, dao.getRoutineWithApps(off)!!.routine.blockMode)
        assertEquals(true, dao.getRoutineWithApps(on)!!.routine.blockMode)
    }
}
