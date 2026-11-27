package com.dailyflow.domain.model

import java.time.Instant

/** Anything the overlay can show: a routine reminder, or an app-limit warning / block. */
sealed interface Reminder {
    /** Until when it may stay on screen (end of its blockade, or end of the day for a limit). */
    val activeUntil: Instant

    /** True while [packageName] is an app this reminder is about; leaving it removes the reminder. */
    fun appliesTo(packageName: String?): Boolean

    data class ForRoutine(val candidate: ReminderCandidate) : Reminder {
        override val activeUntil: Instant get() = candidate.activeUntil
        override fun appliesTo(packageName: String?) = packageName in candidate.routine.selectedPackages
    }

    sealed interface Limit : Reminder {
        val limit: AppLimit
        val usedMinutes: Int
        override fun appliesTo(packageName: String?) = packageName == limit.packageName
    }

    /** The warning threshold was reached (shown once per day, as a small card). */
    data class LimitWarning(
        override val limit: AppLimit,
        override val usedMinutes: Int,
        override val activeUntil: Instant,
    ) : Limit

    /** The daily limit is used up: full-screen block every time the app is opened until midnight. */
    data class LimitExceeded(
        override val limit: AppLimit,
        override val usedMinutes: Int,
        override val activeUntil: Instant,
    ) : Limit
}

/** How much of an app's daily limit has been used today. */
data class LimitStatus(val limit: AppLimit, val usedMillis: Long) {
    val limitMillis: Long get() = limit.dailyLimitMinutes * 60_000L
    val usedMinutes: Int get() = (usedMillis / 60_000L).toInt()
    val exceeded: Boolean get() = usedMillis >= limitMillis
    val warningReached: Boolean get() = usedMillis >= limitMillis * limit.warningThresholdPercent / 100
    val remainingMinutes: Int get() = ((limitMillis - usedMillis).coerceAtLeast(0) / 60_000L).toInt()
}
