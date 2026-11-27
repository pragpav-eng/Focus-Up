package com.dailyflow.domain.repository

interface UsageRepository {
    /** Foreground time today (since local midnight, up to now), in milliseconds, for each requested package. */
    suspend fun todayForegroundMillis(packages: Set<String>): Map<String, Long>
}

/** Remembers on which day a limit's warning was already shown, so it appears once per day. */
interface LimitNoticeRepository {
    suspend fun wasWarned(packageName: String, epochDay: Long): Boolean
    suspend fun markWarned(packageName: String, epochDay: Long)
}

/** Bypass count and cooldown per app (reset daily, like usage), plus the last cat GIF shown (never reset). */
interface BypassRepository {
    /** The stored state for [epochDay], or an empty state if it was stored for another day. */
    suspend fun state(packageName: String, epochDay: Long): com.dailyflow.domain.model.BypassState
    suspend fun save(packageName: String, epochDay: Long, state: com.dailyflow.domain.model.BypassState)
    /** Index (0-based) of the bundled cat GIF shown last, or null if none yet. */
    suspend fun lastReaction(): Int?
    suspend fun saveLastReaction(index: Int)
}

