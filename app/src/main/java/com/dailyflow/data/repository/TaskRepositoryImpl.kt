package com.dailyflow.data.repository

import com.dailyflow.data.local.dao.TaskDao
import com.dailyflow.data.local.entity.TaskEntity
import com.dailyflow.domain.model.Task
import com.dailyflow.domain.model.TaskCategory
import com.dailyflow.domain.repository.TaskRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.Clock
import java.time.Instant
import javax.inject.Inject

class TaskRepositoryImpl @Inject constructor(
    private val dao: TaskDao,
    private val clock: Clock,
) : TaskRepository {

    override fun observeTasks(): Flow<List<Task>> = dao.observeAll().map { list -> list.map { it.toDomain() } }

    override suspend fun getTask(id: Long): Task? = dao.getById(id)?.toDomain()

    override suspend fun saveTask(task: Task): Long {
        if (task.id == 0L) {
            return dao.insert(task.toEntity(createdAtEpochMs = clock.millis(), completedAt = null))
        }
        val existing = dao.getById(task.id)
        dao.update(
            task.toEntity(
                createdAtEpochMs = existing?.createdAtEpochMs ?: clock.millis(),
                // Keep the original completion time unless the done flag changed.
                completedAt = when {
                    !task.done -> null
                    existing?.done == true -> existing.completedAtEpochMs
                    else -> clock.millis()
                },
            ),
        )
        return task.id
    }

    override suspend fun setDone(id: Long, done: Boolean) = dao.setDone(id, done, if (done) clock.millis() else null)

    override suspend fun deleteTask(id: Long) = dao.delete(id)

    private fun Task.toEntity(createdAtEpochMs: Long, completedAt: Long?) = TaskEntity(
        id = id, title = title, note = note, category = category.name, priority = priority,
        done = done, createdAtEpochMs = createdAtEpochMs, completedAtEpochMs = completedAt,
    )

    private fun TaskEntity.toDomain() = Task(
        id = id, title = title, note = note,
        // An unknown stored name (e.g. a category removed in a future version) degrades to OTHER, never crashes.
        category = runCatching { TaskCategory.valueOf(category) }.getOrDefault(TaskCategory.OTHER),
        priority = priority.coerceIn(Task.MIN_PRIORITY, Task.MAX_PRIORITY),
        done = done, createdAt = Instant.ofEpochMilli(createdAtEpochMs),
    )
}
