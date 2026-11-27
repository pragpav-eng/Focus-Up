package com.dailyflow.data.mapper

import com.dailyflow.data.local.entity.AppLimitEntity
import com.dailyflow.data.local.entity.RoutineEntity
import com.dailyflow.data.local.entity.RoutineWithApps
import com.dailyflow.domain.model.AppLimit
import com.dailyflow.domain.model.RepeatDays
import com.dailyflow.domain.model.Routine
import java.time.LocalTime

fun RoutineWithApps.toDomain() = Routine(
    id = routine.id,
    title = routine.title,
    description = routine.description,
    scheduledTime = LocalTime.of(routine.scheduledMinuteOfDay / 60, routine.scheduledMinuteOfDay % 60),
    durationMinutes = routine.durationMinutes,
    selectedPackages = apps.mapTo(linkedSetOf()) { it.packageName },
    repeatDays = RepeatDays.fromMask(routine.repeatDaysMask),
    enabled = routine.enabled,
    blockMode = routine.blockMode,
)

fun Routine.toEntity(createdAtEpochMs: Long, nowEpochMs: Long) = RoutineEntity(
    id = id,
    title = title,
    description = description,
    scheduledMinuteOfDay = scheduledTime.hour * 60 + scheduledTime.minute,
    durationMinutes = durationMinutes,
    repeatDaysMask = repeatDays.toMask(),
    enabled = enabled,
    createdAtEpochMs = createdAtEpochMs,
    updatedAtEpochMs = nowEpochMs,
    blockMode = blockMode,
)

fun AppLimitEntity.toDomain() = AppLimit(id, packageName, dailyLimitMinutes, warningThresholdPercent, enabled)

fun AppLimit.toEntity() = AppLimitEntity(id, packageName, dailyLimitMinutes, warningThresholdPercent, enabled)
