package com.dailyflow.testing

import com.dailyflow.domain.model.RepeatDays
import com.dailyflow.domain.model.Routine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import java.time.Clock
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneOffset

/** Thursday 2026-11-26, 10:00 UTC. */
val FixedClock: Clock = Clock.fixed(Instant.parse("2026-11-26T10:00:00Z"), ZoneOffset.UTC)

/** A clock the test can move forward. */
class MutableClock(var now: Instant, private val zone: java.time.ZoneId = ZoneOffset.UTC) : Clock() {
    override fun instant(): Instant = now
    override fun getZone(): java.time.ZoneId = zone
    override fun withZone(zone: java.time.ZoneId): Clock = MutableClock(now, zone)
    fun advanceMinutes(m: Long) { now = now.plusSeconds(m * 60) }
}

fun at(iso: String): Instant = Instant.parse(iso)

fun routine(
    id: Long = 0,
    title: String = "Routine",
    time: LocalTime = LocalTime.of(7, 0),
    days: RepeatDays = RepeatDays.EveryDay,
    enabled: Boolean = true,
    packages: Set<String> = emptySet(),
    durationMinutes: Int = 30,
    description: String = "",
    blockMode: Boolean = false,
) = Routine(id, title, description, time, durationMinutes, packages, days, enabled, blockMode)

/** Keeps a `stateIn(WhileSubscribed)` flow active for the duration of the test. */
@OptIn(ExperimentalCoroutinesApi::class)
fun TestScope.keepActive(flow: StateFlow<*>) {
    flow.onEach { }.launchIn(CoroutineScope(UnconfinedTestDispatcher(testScheduler)))
}
