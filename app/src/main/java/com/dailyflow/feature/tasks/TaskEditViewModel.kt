package com.dailyflow.feature.tasks

import androidx.annotation.StringRes
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dailyflow.R
import com.dailyflow.app.navigation.Routes
import com.dailyflow.domain.model.Task
import com.dailyflow.domain.model.TaskCategory
import com.dailyflow.domain.usecase.DeleteTaskUseCase
import com.dailyflow.domain.usecase.GetTaskUseCase
import com.dailyflow.domain.usecase.SaveTaskUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class TaskEditUiState(
    val isEditing: Boolean = false,
    val isLoading: Boolean = false,
    val isSaving: Boolean = false,
    val loadError: String? = null,
    val saveError: String? = null,
    val title: String = "",
    val note: String = "",
    val category: TaskCategory = TaskCategory.PERSONAL,
    val priority: Int = Task.DEFAULT_PRIORITY,
    val done: Boolean = false,
    @StringRes val titleError: Int? = null,
    val finished: Boolean = false,
)

@HiltViewModel
class TaskEditViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val getTask: GetTaskUseCase,
    private val saveTask: SaveTaskUseCase,
    private val deleteTask: DeleteTaskUseCase,
) : ViewModel() {

    private val taskId: Long = savedStateHandle[Routes.ARG_TASK_ID] ?: Routes.NEW_ID
    private val isEditing = taskId != Routes.NEW_ID

    private val _uiState = MutableStateFlow(TaskEditUiState(isEditing = isEditing, isLoading = isEditing))
    val uiState: StateFlow<TaskEditUiState> = _uiState.asStateFlow()

    init { if (isEditing) load() }

    private fun load() {
        viewModelScope.launch {
            runCatching { getTask(taskId) }.fold(
                onSuccess = { t ->
                    if (t == null) {
                        _uiState.update { it.copy(isLoading = false, loadError = "This task no longer exists.") }
                    } else {
                        _uiState.update {
                            it.copy(isLoading = false, title = t.title, note = t.note, category = t.category, priority = t.priority, done = t.done)
                        }
                    }
                },
                onFailure = { e -> _uiState.update { it.copy(isLoading = false, loadError = e.message ?: "Could not load task.") } },
            )
        }
    }

    fun onTitleChange(v: String) = _uiState.update { it.copy(title = v, titleError = null) }
    fun onNoteChange(v: String) = _uiState.update { it.copy(note = v) }
    fun onCategoryChange(v: TaskCategory) = _uiState.update { it.copy(category = v) }
    fun onPriorityChange(v: Int) = _uiState.update { it.copy(priority = v.coerceIn(Task.MIN_PRIORITY, Task.MAX_PRIORITY)) }

    fun save() {
        val s = _uiState.value
        if (s.isSaving) return
        if (s.title.isBlank()) {
            _uiState.update { it.copy(titleError = R.string.error_title_required) }
            return
        }
        _uiState.update { it.copy(isSaving = true, saveError = null) }
        viewModelScope.launch {
            val task = Task(
                id = if (isEditing) taskId else 0,
                title = s.title, note = s.note, category = s.category, priority = s.priority, done = s.done,
            )
            saveTask(task).fold(
                onSuccess = { _uiState.update { it.copy(isSaving = false, finished = true) } },
                onFailure = { e -> _uiState.update { it.copy(isSaving = false, saveError = e.message ?: "Could not save task.") } },
            )
        }
    }

    fun delete() {
        if (!isEditing || _uiState.value.isSaving) return
        _uiState.update { it.copy(isSaving = true, saveError = null) }
        viewModelScope.launch {
            deleteTask(taskId).fold(
                onSuccess = { _uiState.update { it.copy(isSaving = false, finished = true) } },
                onFailure = { e -> _uiState.update { it.copy(isSaving = false, saveError = e.message ?: "Could not delete task.") } },
            )
        }
    }
}
