package com.dailyflow.domain

import com.dailyflow.domain.model.DomainValidationException
import com.dailyflow.domain.model.Task
import com.dailyflow.domain.model.TaskCategory
import com.dailyflow.domain.usecase.ObservePendingTasksUseCase
import com.dailyflow.domain.usecase.ObserveTasksUseCase
import com.dailyflow.domain.usecase.SaveTaskUseCase
import com.dailyflow.domain.usecase.SetTaskDoneUseCase
import com.dailyflow.testing.FakeTaskRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

class TaskUseCasesTest {
    private val repo = FakeTaskRepository()
    private val save = SaveTaskUseCase(repo)

    private fun t(id: Long, title: String, priority: Int, done: Boolean = false, created: Long = id) =
        Task(id, title, priority = priority, done = done, createdAt = Instant.ofEpochSecond(created))

    @Test fun `valid task is saved trimmed with category and priority`() = runTest {
        save(Task(title = "  Pay rent  ", note = "  due friday ", category = TaskCategory.FINANCE, priority = 2)).getOrThrow()
        val saved = repo.tasks.value.single()
        assertEquals("Pay rent", saved.title)
        assertEquals("due friday", saved.note)
        assertEquals(TaskCategory.FINANCE, saved.category)
        assertEquals(2, saved.priority)
    }

    @Test fun `blank title is rejected`() = runTest {
        assertTrue(save(Task(title = "   ")).exceptionOrNull() is DomainValidationException)
        assertTrue(repo.tasks.value.isEmpty())
    }

    @Test fun `priority must be 1 to 5`() = runTest {
        assertTrue(save(Task(title = "x", priority = 0)).isFailure)
        assertTrue(save(Task(title = "x", priority = 6)).isFailure)
        assertTrue(save(Task(title = "x", priority = 1)).isSuccess)
        assertTrue(save(Task(title = "x", priority = 5)).isSuccess)
    }

    @Test fun `list is ordered by priority 1 first, then oldest, with finished tasks last`() = runTest {
        repo.tasks.value = listOf(
            t(1, "p3 old", 3), t(2, "p1 newer", 1, created = 20), t(3, "p1 older", 1, created = 10),
            t(4, "p5", 5), t(5, "done p1", 1, done = true), t(6, "p2", 2),
        )
        val titles = ObserveTasksUseCase(repo)().first().map { it.title }
        assertEquals(listOf("p1 older", "p1 newer", "p2", "p3 old", "p5", "done p1"), titles)
    }

    @Test fun `pending list excludes finished tasks`() = runTest {
        repo.tasks.value = listOf(t(1, "a", 2), t(2, "b", 1, done = true), t(3, "c", 1))
        assertEquals(listOf("c", "a"), ObservePendingTasksUseCase(repo)().first().map { it.title })
    }

    @Test fun `marking a task done moves it out of the pending list`() = runTest {
        repo.tasks.value = listOf(t(1, "a", 1))
        SetTaskDoneUseCase(repo)(1, true)
        assertTrue(ObservePendingTasksUseCase(repo)().first().isEmpty())
    }
}
