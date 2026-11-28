package com.dailyflow.domain.usecase

import com.dailyflow.domain.model.BypassState
import com.dailyflow.domain.repository.BypassRepository
import java.time.Clock
import java.time.Duration
import java.time.LocalDate
import javax.inject.Inject

/** What the overlay does after a tap on "Continue Anyway". */
sealed interface ContinueOutcome {
    /** Close the overlay; the 1-minute cooldown has started. */
    data object Dismiss : ContinueOutcome

    /** Keep the overlay, show bundled cat GIF number [index] and remove the Continue button. */
    data class ShowGif(val index: Int) : ContinueOutcome
}

/**
 * Rules for an exhausted app limit (per app, per day; persisted; reset daily like the usage they guard):
 *  1. First overlay: Continue Anyway. Tapping it closes the overlay and starts a 1-minute cooldown (watch freely).
 *  2. After the cooldown the overlay returns, again WITH Continue Anyway.
 *  3. Tapping it now shows a cat GIF in the overlay and the Continue button disappears.
 *  4. From then on every overlay (e.g. after closing and reopening the app) comes with a GIF and no Continue.
 */
class LimitBypassUseCase @Inject constructor(
    private val repository: BypassRepository,
    private val clock: Clock,
) {
    suspend fun isCoolingDown(packageName: String): Boolean =
        clock.millis() < repository.state(packageName, today()).cooldownUntilMs

    /** True from stage 4 on: the overlay is shown together with a GIF and without Continue Anyway. */
    suspend fun gifMode(packageName: String): Boolean = repository.state(packageName, today()).count >= GIF_AFTER

    suspend fun continueAnyway(packageName: String): ContinueOutcome {
        val day = today()
        val state = repository.state(packageName, day)
        return if (state.count == GIF_AFTER - 1) {
            // Stage 3: no cooldown, so closing and reopening the app can never skip the GIF overlay.
            repository.save(packageName, day, state.copy(count = state.count + 1))
            ContinueOutcome.ShowGif(nextReaction())
        } else {
            startCooldown(packageName)
            ContinueOutcome.Dismiss
        }
    }

    /** Closes a GIF overlay whose GIF failed to load (Continue is offered then), with a cooldown so it does not loop. */
    suspend fun dismissAfterFailure(packageName: String) = startCooldown(packageName)

    private suspend fun startCooldown(packageName: String) {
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

        /** Number of Continue taps before the GIF stage: the 2nd tap is the one that shows the first GIF. */
        private const val GIF_AFTER = 2
    }
}
