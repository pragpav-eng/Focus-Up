package com.dailyflow.data.local.entity

import androidx.room.Embedded
import androidx.room.Relation

data class RoutineWithApps(
    @Embedded val routine: RoutineEntity,
    @Relation(parentColumn = "id", entityColumn = "routineId")
    val apps: List<RoutineAppEntity>,
)
