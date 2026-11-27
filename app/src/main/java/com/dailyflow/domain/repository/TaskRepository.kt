package com.dailyflow.domain.repository

import com.dailyflow.domain.model.Task
import kotlinx.coroutines.flow.Flow

interface TaskRepository {
    fun observeTasks(): Flow<List<Task>>
    suspend fun getTask(id: Long): Task?
    /** Inserts (id == 0) or updates; returns the task id. */
    suspend fun saveTask(task: Task): Long
    suspend fun setDone(id: Long, done: Boolean)
    suspend fun deleteTask(id: Long)
}
