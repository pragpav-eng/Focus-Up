package com.dailyflow.data.repository

import com.dailyflow.core.common.IoDispatcher
import com.dailyflow.domain.repository.ForegroundEventSource
import com.dailyflow.domain.repository.UsageRepository
import com.dailyflow.domain.schedule.UsageCalculator
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import java.time.Clock
import java.time.LocalDate
import javax.inject.Inject

/**
 * Today's per-app usage from the OS usage-events log (UsageStatsManager). Reads from a little before
 * midnight so an app that was already open at 00:00 is counted from midnight.
 */
class UsageRepositoryImpl @Inject constructor(
    private val source: ForegroundEventSource,
    private val clock: Clock,
    @IoDispatcher private val io: CoroutineDispatcher,
) : UsageRepository {

    override suspend fun todayForegroundMillis(packages: Set<String>): Map<String, Long> {
        if (packages.isEmpty()) return emptyMap()
        return withContext(io) {
            val now = clock.instant()
            val dayStart = LocalDate.now(clock).atStartOfDay(clock.zone).toInstant()
            val events = source.query(dayStart.minusSeconds(LOOKBACK_SECONDS).toEpochMilli(), now.toEpochMilli())
            UsageCalculator.foregroundMillis(events, packages, dayStart, now)
        }
    }

    private companion object {
        const val LOOKBACK_SECONDS = 2 * 60 * 60L
    }
}
