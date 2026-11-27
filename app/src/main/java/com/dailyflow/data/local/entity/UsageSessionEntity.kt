package com.dailyflow.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/** A single foreground session of an app. Populated by the usage-monitoring phase. */
@Entity(tableName = "usage_sessions", indices = [Index("packageName", "startEpochMs")])
data class UsageSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val packageName: String,
    val startEpochMs: Long,
    val endEpochMs: Long,
)
