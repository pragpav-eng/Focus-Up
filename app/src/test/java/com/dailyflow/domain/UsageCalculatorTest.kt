package com.dailyflow.domain

import com.dailyflow.domain.repository.ForegroundEvent.Paused
import com.dailyflow.domain.repository.ForegroundEvent.Resumed
import com.dailyflow.domain.schedule.UsageCalculator
import com.dailyflow.testing.at
import org.junit.Assert.assertEquals
import org.junit.Test

/** Day = 2026-11-26 00:00..10:00 UTC for most cases. */
class UsageCalculatorTest {
    private val from = at("2026-11-26T00:00:00Z")
    private val to = at("2026-11-26T10:00:00Z")
    private fun t(hhmm: String, sec: Int = 0): Long = at("2026-11-26T${hhmm}:${"%02d".format(sec)}Z").toEpochMilli()
    private fun used(events: List<com.dailyflow.domain.repository.ForegroundEvent>, pkg: String = "a") =
        UsageCalculator.foregroundMillis(events, setOf(pkg), from, to)[pkg]!!

    @Test fun `a single session is counted`() =
        assertEquals(5 * 60_000L, used(listOf(Resumed(t("09:00"), "a", "A"), Paused(t("09:05"), "a", "A"))))

    @Test fun `several sessions add up`() = assertEquals(
        (5 + 10) * 60_000L,
        used(listOf(Resumed(t("08:00"), "a", "A"), Paused(t("08:05"), "a", "A"), Resumed(t("09:00"), "a", "A"), Paused(t("09:10"), "a", "A"))),
    )

    @Test fun `an app still open now is counted up to now`() =
        assertEquals(30 * 60_000L, used(listOf(Resumed(t("09:30"), "a", "A"))))

    @Test fun `switching between two activities of one app is one continuous session`() = assertEquals(
        10 * 60_000L,
        used(listOf(Resumed(t("09:00"), "a", "Feed"), Resumed(t("09:04"), "a", "Reels"), Paused(t("09:04", 1), "a", "Feed"), Paused(t("09:10"), "a", "Reels"))),
    )

    @Test fun `only time inside the window counts, an app already open at midnight counts from midnight`() = assertEquals(
        20 * 60_000L,
        used(listOf(Resumed(at("2026-11-25T23:50:00Z").toEpochMilli(), "a", "A"), Paused(t("00:20"), "a", "A"))),
    )

    @Test fun `other apps are ignored and each requested app is reported`() {
        val events = listOf(Resumed(t("09:00"), "a", "A"), Paused(t("09:05"), "a", "A"), Resumed(t("09:05", 1), "b", "B"), Paused(t("09:08"), "b", "B"))
        val r = UsageCalculator.foregroundMillis(events, setOf("a", "b", "c"), from, to)
        assertEquals(mapOf("a" to 5 * 60_000L, "b" to (3 * 60_000L - 1_000L), "c" to 0L), r)
    }

    @Test fun `a stray pause without a resume is harmless`() =
        assertEquals(0L, used(listOf(Paused(t("09:00"), "a", "A"))))

    @Test fun `events in the future are ignored`() =
        assertEquals(0L, used(listOf(Resumed(at("2026-11-26T11:00:00Z").toEpochMilli(), "a", "A"))))

    @Test fun `unordered input is handled`() =
        assertEquals(5 * 60_000L, used(listOf(Paused(t("09:05"), "a", "A"), Resumed(t("09:00"), "a", "A"))))
}
