package com.dailyflow.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "routines")
data class RoutineEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val description: String,
    /** Minutes since midnight (0..1439), local time. */
    val scheduledMinuteOfDay: Int,
    val durationMinutes: Int,
    /** Bitmask of repeat weekdays; bit 0 = Monday. 0 = does not repeat. */
    val repeatDaysMask: Int,
    val enabled: Boolean,
    val createdAtEpochMs: Long,
    val updatedAtEpochMs: Long,
    /** Full-screen block instead of the small reminder card. Added in DB version 3. */
    @ColumnInfo(defaultValue = "0") val blockMode: Boolean = false,
)
