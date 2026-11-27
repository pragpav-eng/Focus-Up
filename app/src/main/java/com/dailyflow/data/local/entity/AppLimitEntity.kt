package com.dailyflow.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "app_limits", indices = [Index(value = ["packageName"], unique = true)])
data class AppLimitEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val packageName: String,
    val dailyLimitMinutes: Int,
    val warningThresholdPercent: Int,
    val enabled: Boolean,
)
