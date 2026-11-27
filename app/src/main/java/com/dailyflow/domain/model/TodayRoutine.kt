package com.dailyflow.domain.model

/** A routine that is due today, with whether it has been completed today. */
data class TodayRoutine(val routine: Routine, val completed: Boolean)
