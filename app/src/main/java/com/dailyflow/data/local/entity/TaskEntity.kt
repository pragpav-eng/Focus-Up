package com.dailyflow.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "tasks")
data class TaskEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val note: String,
    /** [com.dailyflow.domain.model.TaskCategory] name; text so categories can grow without a migration. */
    val category: String,
    /** 1 (most important) .. 5. */
    val priority: Int,
    val done: Boolean,
    val createdAtEpochMs: Long,
    val completedAtEpochMs: Long? = null,
)
