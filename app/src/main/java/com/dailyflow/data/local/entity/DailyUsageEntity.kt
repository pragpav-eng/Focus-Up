package com.dailyflow.data.local.entity

import androidx.room.Entity

/** Aggregated usage for one app on one local date. */
@Entity(tableName = "daily_usage", primaryKeys = ["packageName", "epochDay"])
data class DailyUsageEntity(
    val packageName: String,
    /** [java.time.LocalDate.toEpochDay] of the local date. */
    val epochDay: Long,
    val totalTimeMs: Long,
    val launchCount: Int,
)
