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
