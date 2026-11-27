package com.dailyflow.feature

import androidx.lifecycle.SavedStateHandle
import com.dailyflow.R
import com.dailyflow.app.navigation.Routes
import com.dailyflow.core.ui.UiState
import com.dailyflow.domain.model.Task
import com.dailyflow.domain.model.TaskCategory
import com.dailyflow.domain.usecase.DeleteTaskUseCase
import com.dailyflow.domain.usecase.GetTaskUseCase
import com.dailyflow.domain.usecase.ObserveTasksUseCase
import com.dailyflow.domain.usecase.SaveTaskUseCase
import com.dailyflow.domain.usecase.SetTaskDoneUseCase
import com.dailyflow.feature.tasks.TaskEditViewModel
import com.dailyflow.feature.tasks.TasksViewModel
import com.dailyflow.testing.FakeTaskRepository
import com.dailyflow.testing.MainDispatcherRule
import com.dailyflow.testing.keepActive
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class TasksViewModelTest {
    @get:Rule val mainRule = MainDispatcherRule()
    private val repo = FakeTaskRepository()

    private fun list() = TasksViewModel(ObserveTasksUseCase(repo), SetTaskDoneUseCase(repo), DeleteTaskUseCase(repo))
    private fun edit(id: Long? = null) = TaskEditViewModel(
        SavedStateHandle(if (id == null) emptyMap() else mapOf(Routes.ARG_TASK_ID to id)),
        GetTaskUseCase(repo), SaveTaskUseCase(repo), DeleteTaskUseCase(repo),
    )

    // ---- list ----
    @Test fun `empty then content ordered by priority`() = runTest {
        val vm = list().also { keepActive(it.uiState) }
        assertEquals(UiState.Empty, vm.uiState.value.list)
        repo.tasks.value = listOf(Task(1, "low", priority = 5), Task(2, "high", priority = 1))
        val s = vm.uiState.value.list as UiState.Content
        assertEquals(listOf("high", "low"), s.data.map { it.title })
    }

    @Test fun `checking a task finishes it and delete removes it`() = runTest {
        repo.tasks.value = listOf(Task(1, "a", priority = 1), Task(2, "b", priority = 2))
        val vm = list().also { keepActive(it.uiState) }
        vm.setDone(repo.tasks.value.first { it.id == 1L }, true)
        assertTrue(repo.tasks.value.first { it.id == 1L }.done)
        vm.delete(2)
        assertEquals(listOf(1L), repo.tasks.value.map { it.id })
    }

    // ---- edit ----
    @Test fun `new task defaults to priority 3 and a basic category`() {
        val s = edit().uiState.value
        assertEquals(3, s.priority)
        assertEquals(TaskCategory.PERSONAL, s.category)
        assertFalse(s.isEditing)
    }

    @Test fun `blank title shows an error and saves nothing`() {
        val vm = edit(); vm.save()
        assertEquals(R.string.error_title_required, vm.uiState.value.titleError)
        assertTrue(repo.tasks.value.isEmpty())
    }

    @Test fun `saving stores title, note, category and chosen priority then finishes`() {
        val vm = edit()
        vm.onTitleChange("Finish report"); vm.onNoteChange("by 5pm")
        vm.onCategoryChange(TaskCategory.WORK); vm.onPriorityChange(1)
        vm.save()
        val t = repo.tasks.value.single()
        assertEquals("Finish report", t.title); assertEquals("by 5pm", t.note)
        assertEquals(TaskCategory.WORK, t.category); assertEquals(1, t.priority)
        assertTrue(vm.uiState.value.finished)
    }

    @Test fun `priority is clamped to 1 until 5`() {
        val vm = edit(); vm.onPriorityChange(9)
        assertEquals(5, vm.uiState.value.priority)
        vm.onPriorityChange(-3)
        assertEquals(1, vm.uiState.value.priority)
    }

    @Test fun `editing loads the task and updates it in place`() {
        repo.tasks.value = listOf(Task(7, "Old", category = TaskCategory.HOME, priority = 4))
        val vm = edit(7)
        assertEquals("Old", vm.uiState.value.title); assertEquals(TaskCategory.HOME, vm.uiState.value.category)
        vm.onTitleChange("New"); vm.save()
        assertEquals(listOf("New"), repo.tasks.value.map { it.title })
        assertEquals(7L, repo.tasks.value.single().id)
    }

    @Test fun `missing task gives a load error and delete works`() {
        assertNotNull(edit(99).uiState.value.loadError)
        repo.tasks.value = listOf(Task(3, "x"))
        val vm = edit(3); vm.delete()
        assertTrue(repo.tasks.value.isEmpty()); assertTrue(vm.uiState.value.finished)
    }
}
