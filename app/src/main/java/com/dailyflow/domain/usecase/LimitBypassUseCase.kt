package com.dailyflow.domain.usecase

import com.dailyflow.domain.model.BypassState
import com.dailyflow.domain.repository.BypassRepository
import java.time.Clock
import java.time.Duration
import java.time.LocalDate
import javax.inject.Inject

/**
 * Rules for an exhausted app limit:
 *  - The first overlay of the day (per app) offers one free "Continue Anyway".
 *  - Tapping it starts a 1-minute cooldown (no overlay for that app), then the overlay may return.
 *  - Once the free bypass is used, every later overlay shows the next bundled cat GIF (a loop through all of them) and has NO Continue button.
 * Count and cooldown are persisted (survive restarts) and reset daily, like the usage they guard.
 */
class LimitBypassUseCase @Inject constructor(
    private val repository: BypassRepository,
    private val clock: Clock,
) {
    suspend fun isCoolingDown(packageName: String): Boolean =
        clock.millis() < repository.state(packageName, today()).cooldownUntilMs

    /** True once today's free bypass for this app has been used: the overlay then shows a GIF and no Continue. */
    suspend fun freeBypassUsed(packageName: String): Boolean = repository.state(packageName, today()).count > 0

    /** Records a "Continue Anyway" and starts the cooldown. */
    suspend fun register(packageName: String) {
        val day = today()
        val state = repository.state(packageName, day)
        repository.save(packageName, day, BypassState(state.count + 1, clock.millis() + COOLDOWN.toMillis()))
    }

    /** Index of the next cat GIF: 0, 1, ... [REACTION_COUNT]-1, then around again. Persisted, so restarts continue the loop. */
    suspend fun nextReaction(): Int {
        val next = ((repository.lastReaction() ?: -1) + 1).mod(REACTION_COUNT)
        repository.saveLastReaction(next)
        return next
    }

    private fun today(): Long = LocalDate.now(clock).toEpochDay()

    companion object {
        val COOLDOWN: Duration = Duration.ofMinutes(1)

        /** Number of bundled GIFs: res/raw/cat_1.gif .. cat_9.gif. */
        const val REACTION_COUNT = 9
    }
}
