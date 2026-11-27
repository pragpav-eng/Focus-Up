package com.dailyflow.domain.model

import java.time.LocalTime

data class Routine(
    val id: Long = 0,
    val title: String,
    val description: String = "",
    val scheduledTime: LocalTime,
    val durationMinutes: Int,
    /** Package names of the apps this routine is associated with. Chosen by the user, never hardcoded. */
    val selectedPackages: Set<String> = emptySet(),
    val repeatDays: RepeatDays = RepeatDays.None,
    val enabled: Boolean = true,
    /** true = full-screen block over a matching app; false = small reminder card. */
    val blockMode: Boolean = false,
)
