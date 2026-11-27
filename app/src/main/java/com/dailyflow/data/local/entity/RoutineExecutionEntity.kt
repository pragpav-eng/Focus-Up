package com.dailyflow.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/** One occurrence of a routine (scheduled, started, completed, skipped...). */
@Entity(
    tableName = "routine_executions",
    foreignKeys = [
        ForeignKey(
            entity = RoutineEntity::class,
            parentColumns = ["id"],
            childColumns = ["routineId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("routineId")],
)
data class RoutineExecutionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val routineId: Long,
    val scheduledAtEpochMs: Long,
    val startedAtEpochMs: Long? = null,
    val completedAtEpochMs: Long? = null,
    /** One of [RoutineExecutionStatus] names; stored as text so new states need no migration. */
    val status: String = RoutineExecutionStatus.SCHEDULED.name,
    /** Set while a reminder is snoozed ("Remind later"). Added in DB version 2. */
    val snoozedUntilEpochMs: Long? = null,
    /** When the first reminder of this occurrence was shown. Added in DB version 4. */
    val remindedAtEpochMs: Long? = null,
)

enum class RoutineExecutionStatus { SCHEDULED, REMINDED, STARTED, COMPLETED, SNOOZED, SKIPPED }
