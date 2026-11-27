package com.dailyflow.domain.usecase

import com.dailyflow.domain.model.DomainValidationException
import com.dailyflow.domain.model.Task
import com.dailyflow.domain.repository.TaskRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject

/** All tasks in display order (pending by priority, then done). */
class ObserveTasksUseCase @Inject constructor(private val repository: TaskRepository) {
    operator fun invoke(): Flow<List<Task>> = repository.observeTasks().map { it.sortedWith(Task.DISPLAY_ORDER) }
}

/** Only unfinished tasks, most important first. Used by Home and the full-screen block. */
class ObservePendingTasksUseCase @Inject constructor(private val repository: TaskRepository) {
    operator fun invoke(): Flow<List<Task>> =
        repository.observeTasks().map { list -> list.filterNot { it.done }.sortedWith(Task.DISPLAY_ORDER) }
}

class GetTaskUseCase @Inject constructor(private val repository: TaskRepository) {
    suspend operator fun invoke(id: Long): Task? = repository.getTask(id)
}

class SaveTaskUseCase @Inject constructor(private val repository: TaskRepository) {
    suspend operator fun invoke(task: Task): Result<Long> {
        val error = when {
            task.title.isBlank() -> "Task title must not be blank."
            task.priority !in Task.MIN_PRIORITY..Task.MAX_PRIORITY ->
                "Priority must be between ${Task.MIN_PRIORITY} and ${Task.MAX_PRIORITY}."
            else -> null
        }
        if (error != null) return Result.failure(DomainValidationException(error))
        return runCatching { repository.saveTask(task.copy(title = task.title.trim(), note = task.note.trim())) }
    }
}

class SetTaskDoneUseCase @Inject constructor(private val repository: TaskRepository) {
    suspend operator fun invoke(id: Long, done: Boolean): Result<Unit> = runCatching { repository.setDone(id, done) }
}

class DeleteTaskUseCase @Inject constructor(private val repository: TaskRepository) {
    suspend operator fun invoke(id: Long): Result<Unit> = runCatching { repository.deleteTask(id) }
}
