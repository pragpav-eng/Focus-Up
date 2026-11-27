package com.dailyflow.domain.usecase

import com.dailyflow.domain.model.LimitStatus
import com.dailyflow.domain.model.Reminder
import com.dailyflow.domain.repository.AppLimitRepository
import com.dailyflow.domain.repository.LimitNoticeRepository
import com.dailyflow.domain.repository.UsageRepository
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import javax.inject.Inject

/**
 * App-limit reminders for the app in the foreground.
 *  - Exceeded (usage >= daily limit): a full-screen block, every time the app is opened, until midnight.
 *  - Warning (usage >= warning threshold, still under the limit): a small card, once per day.
 * Only enabled limits count. Usage comes from the OS usage log, so it needs Usage access.
 */
class EvaluateLimitReminderUseCase @Inject constructor(
    private val limits: AppLimitRepository,
    private val usage: UsageRepository,
    private val notices: LimitNoticeRepository,
    private val clock: Clock,
) {
    /** Today's usage against the app's enabled limit, or null if the app has no enabled limit. */
    suspend fun status(packageName: String?): LimitStatus? {
        if (packageName == null) return null
        val limit = limits.getLimitFor(packageName)?.takeIf { it.enabled } ?: return null
        val used = usage.todayForegroundMillis(setOf(packageName))[packageName] ?: 0L
        return LimitStatus(limit, used)
    }

    fun exceeded(status: LimitStatus): Reminder.LimitExceeded? =
        if (status.exceeded) Reminder.LimitExceeded(status.limit, status.usedMinutes, endOfToday()) else null

    suspend fun warning(status: LimitStatus): Reminder.LimitWarning? {
        if (status.exceeded || !status.warningReached) return null
        if (notices.wasWarned(status.limit.packageName, today().toEpochDay())) return null
        return Reminder.LimitWarning(status.limit, status.usedMinutes, endOfToday())
    }

    suspend fun markWarned(warning: Reminder.LimitWarning) =
        notices.markWarned(warning.limit.packageName, today().toEpochDay())

    private fun today(): LocalDate = LocalDate.now(clock)
    private fun endOfToday(): Instant = today().plusDays(1).atStartOfDay(clock.zone).toInstant()
}

/** Today's foreground minutes per app, for showing progress on the App Limits screen. */
class GetTodayUsageUseCase @Inject constructor(private val usage: UsageRepository) {
    suspend operator fun invoke(packages: Set<String>): Map<String, Int> =
        usage.todayForegroundMillis(packages).mapValues { (it.value / 60_000L).toInt() }
}
