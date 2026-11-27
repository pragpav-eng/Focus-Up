package com.dailyflow.data

import com.dailyflow.data.local.entity.TaskEntity
import com.dailyflow.data.repository.TaskRepositoryImpl
import com.dailyflow.domain.model.Task
import com.dailyflow.domain.model.TaskCategory
import com.dailyflow.testing.MutableClock
import com.dailyflow.testing.at
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TaskDaoTest : DaoTestBase() {
    private fun e(title: String, priority: Int, done: Boolean = false, created: Long = 1) =
        TaskEntity(title = title, note = "", category = "WORK", priority = priority, done = done, createdAtEpochMs = created)

    @Test fun `query orders pending by priority then age, finished last`() = runTest {
        val dao = db.taskDao()
        dao.insert(e("p3", 3, created = 1)); dao.insert(e("p1 late", 1, created = 9)); dao.insert(e("p1 early", 1, created = 2))
        dao.insert(e("done", 1, done = true))
        assertEquals(listOf("p1 early", "p1 late", "p3", "done"), dao.observeAll().first().map { it.title })
    }

    @Test fun `set done records the completion time and undo clears it`() = runTest {
        val dao = db.taskDao(); val id = dao.insert(e("a", 2))
        dao.setDone(id, true, 500L)
        assertEquals(500L, dao.getById(id)!!.completedAtEpochMs)
        dao.setDone(id, false, null)
        assertNull(dao.getById(id)!!.completedAtEpochMs)
    }

    @Test fun `delete removes only that task`() = runTest {
        val dao = db.taskDao(); val a = dao.insert(e("a", 1)); dao.insert(e("b", 1))
        dao.delete(a)
        assertEquals(listOf("b"), dao.observeAll().first().map { it.title })
    }

    @Test fun `repository keeps creation time on edit and maps category and priority`() = runTest {
        val clock = MutableClock(at("2026-11-26T10:00:00Z"))
        val repo = TaskRepositoryImpl(db.taskDao(), clock)
        val id = repo.saveTask(Task(title = "Read", category = TaskCategory.STUDY, priority = 2))
        clock.advanceMinutes(60)
        repo.saveTask(Task(id = id, title = "Read more", category = TaskCategory.HEALTH, priority = 4))
        val t = repo.getTask(id)!!
        assertEquals("Read more", t.title)
        assertEquals(TaskCategory.HEALTH, t.category)
        assertEquals(4, t.priority)
        assertEquals(at("2026-11-26T10:00:00Z"), t.createdAt)
    }

    @Test fun `an unknown stored category degrades to OTHER instead of crashing`() = runTest {
        val id = db.taskDao().insert(e("legacy", 3).copy(category = "REMOVED_CATEGORY"))
        val repo = TaskRepositoryImpl(db.taskDao(), MutableClock(at("2026-11-26T10:00:00Z")))
        assertEquals(TaskCategory.OTHER, repo.getTask(id)!!.category)
    }
}
