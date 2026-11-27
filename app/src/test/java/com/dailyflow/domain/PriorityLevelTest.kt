package com.dailyflow.domain

import com.dailyflow.domain.model.PriorityLevel
import com.dailyflow.domain.model.Task
import com.dailyflow.domain.usecase.ObservePendingTasksUseCase
import com.dailyflow.testing.FakeTaskRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class PriorityLevelTest {
    @Test fun `stored priorities map to HIGH MEDIUM LOW`() {
        assertEquals(listOf(PriorityLevel.HIGH, PriorityLevel.HIGH, PriorityLevel.MEDIUM, PriorityLevel.LOW, PriorityLevel.LOW),
            (1..5).map(PriorityLevel::of))
    }

    @Test fun `pending tasks come HIGH first, done tasks hidden, older first when equal`() = runTest {
        val repo = FakeTaskRepository()
        repo.saveTask(Task(title = "low", priority = 5))
        repo.saveTask(Task(title = "med", priority = 3))
        repo.saveTask(Task(title = "high-new", priority = 1))
        repo.saveTask(Task(title = "high-old", priority = 2))
        repo.saveTask(Task(title = "done", priority = 1, done = true))
        val titles = ObservePendingTasksUseCase(repo)().first().map { it.title }
        // the fake stamps creation order by insert order; priority number decides first
        assertEquals(listOf("high-new", "high-old", "med", "low"), titles)
    }
}
