package com.dailyflow.service

import com.dailyflow.domain.model.Reminder
import com.dailyflow.domain.model.ReminderAction
import com.dailyflow.domain.usecase.EvaluateLimitReminderUseCase
import com.dailyflow.domain.usecase.EvaluateReminderUseCase
import com.dailyflow.domain.usecase.ContinueOutcome
import com.dailyflow.domain.usecase.LimitBypassUseCase
import com.dailyflow.domain.usecase.RecordReminderUseCase
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.receiveAsFlow
import java.time.Clock
import javax.inject.Inject

/** Whatever actually puts the reminder on screen (a WindowManager overlay in production). */
interface ReminderPresenter {
    /** Shows the reminder; returns false if it cannot or must not be shown (no permission, already showing). */
    fun show(reminder: Reminder, onAction: (ReminderAction) -> Unit): Boolean
    fun hide()

    /** Shows the bundled cat GIF number [index] (0-based) above the tasks of the visible limit overlay. */
    fun showReaction(index: Int)
}

/**
 * Decision loop of the monitoring service. Pure Kotlin so it can be unit-tested; all Android parts
 * are injected as flows and a [ReminderPresenter]. Events are processed one at a time, which also
 * serialises show/record and prevents duplicate popups.
 *
 * What can be shown for the app in front, in priority order:
 *  1. app limit EXCEEDED  -> full-screen block, every time the app is opened until midnight, except during
 *     the 1-minute cooldown that every "Continue Anyway" starts (persisted, see [LimitBypassUseCase])
 *  2. a routine reminder  -> card or block (see RoutineReminder rules)
 *  3. app limit WARNING   -> small card, once per day
 */
class ReminderEngine @Inject constructor(
    private val evaluate: EvaluateReminderUseCase,
    private val record: RecordReminderUseCase,
    private val limits: EvaluateLimitReminderUseCase,
    private val clock: Clock,
    private val bypass: LimitBypassUseCase,
) {
    private sealed interface Event {
        data class Foreground(val packageName: String?) : Event
        data object Tick : Event
        data class UserAction(val reminder: Reminder, val action: ReminderAction) : Event
    }

    private fun Reminder.describe() = when (this) {
        is Reminder.ForRoutine -> "routine '${candidate.routine.title}'"
        is Reminder.LimitWarning -> "limit WARNING ${limit.packageName} (${usedMinutes}/${limit.dailyLimitMinutes} min)"
        is Reminder.LimitExceeded -> "limit EXCEEDED ${limit.packageName} (${usedMinutes}/${limit.dailyLimitMinutes} min)"
    }

    /** Runs until cancelled. [ticks] drive time-based re-evaluation (snooze expiry, window end, usage growing). */
    suspend fun run(foreground: Flow<String?>, ticks: Flow<Unit>, presenter: ReminderPresenter) {
        val actions = Channel<Event.UserAction>(Channel.UNLIMITED)
        var currentApp: String? = null
        var shown: Reminder? = null
        var lastLoggedMiss: String? = null
        // After "Go to home" / "Continue anyway" the app is still reported as foreground for a moment (or the user
        // chose to stay): leave it alone until the foreground app changes.
        var suppressedApp: String? = null
        // The limit overlay that already switched to its GIF: further Continue taps on it are ignored (no double count).
        var gifFor: Reminder? = null

        suspend fun nextReminder(app: String): Reminder? {
            val status = limits.status(app)
            return status?.let { limits.exceeded(it) }?.takeUnless { bypass.isCoolingDown(app) }
                ?: evaluate(app)?.let { Reminder.ForRoutine(it) }
                ?: status?.let { limits.warning(it) }
        }

        suspend fun reconcile() {
            shown?.let { s ->
                val left = !s.appliesTo(currentApp)
                val over = !clock.instant().isBefore(s.activeUntil)
                if (left || over) {
                    DfLog.d(LogTags.ENGINE, "Removing ${s.describe()} (leftApp=$left expired=$over)")
                    presenter.hide()
                    shown = null
                    gifFor = null
                } else {
                    return
                }
            }
            val app = currentApp ?: return
            if (app == suppressedApp) return
            val reminder = nextReminder(app)
            if (reminder == null) {
                if (app != lastLoggedMiss) {
                    lastLoggedMiss = app
                    DfLog.d(LogTags.ENGINE, "No reminder for $app (no matching routine window or limit, or already handled)")
                }
                return
            }
            val onAction = { action: ReminderAction -> actions.trySend(Event.UserAction(reminder, action)); Unit }
            if (presenter.show(reminder, onAction)) {
                shown = reminder
                DfLog.i(LogTags.ENGINE, "Reminder shown: ${reminder.describe()}")
                when (reminder) {
                    is Reminder.ForRoutine -> record.shown(reminder.candidate)
                    is Reminder.LimitWarning -> limits.markWarned(reminder)
                    is Reminder.LimitExceeded -> {
                        // Both Continue chances used: this overlay comes with a cat GIF and without Continue Anyway.
                        if (bypass.gifMode(reminder.limit.packageName)) {
                            gifFor = reminder
                            presenter.showReaction(bypass.nextReaction())
                        }
                    }
                }
            } else {
                DfLog.w(LogTags.ENGINE, "Reminder ${reminder.describe()} could not be shown; will retry")
            }
        }

        try {
            merge(
                foreground.map<String?, Event> { Event.Foreground(it) },
                ticks.map { Event.Tick },
                actions.receiveAsFlow(),
            ).collect { event ->
                try {
                    when (event) {
                        is Event.Foreground -> {
                            currentApp = event.packageName
                            if (event.packageName != suppressedApp) suppressedApp = null
                        }
                        Event.Tick -> Unit
                        is Event.UserAction -> if (event.reminder == shown) {
                            val r = event.reminder
                            DfLog.i(LogTags.ENGINE, "User action ${event.action} on ${r.describe()}")
                            if (event.action == ReminderAction.CONTINUE_ANYWAY && r is Reminder.LimitExceeded) {
                                if (r != gifFor) {
                                    when (val outcome = bypass.continueAnyway(r.limit.packageName)) {
                                        // Persisted 1-minute cooldown: the block stays away even if the user switches apps
                                        // or the service restarts. `shown` is cleared at once, so a double tap is ignored.
                                        ContinueOutcome.Dismiss -> { presenter.hide(); shown = null }
                                        is ContinueOutcome.ShowGif -> { gifFor = r; presenter.showReaction(outcome.index) }
                                    }
                                }
                            } else {
                                // DISMISS on a limit only comes from a GIF that failed to load: close it, with a cooldown.
                                if (r is Reminder.LimitExceeded && event.action == ReminderAction.DISMISS) bypass.dismissAfterFailure(r.limit.packageName)
                                (r as? Reminder.ForRoutine)?.let { record.action(it.candidate, event.action) }
                                // An exhausted limit is held back by its cooldown, not by "ignore this app until it changes".
                                val leaveAlone = event.action == ReminderAction.GO_HOME ||
                                    (event.action == ReminderAction.DISMISS && r !is Reminder.LimitExceeded)
                                if (leaveAlone) suppressedApp = currentApp
                                presenter.hide()
                                shown = null
                                gifFor = null
                            }
                        }
                    }
                    reconcile()
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    // One bad event (e.g. a transient DB error) must not stop monitoring.
                    DfLog.e(LogTags.ENGINE, "Error handling $event", e)
                }
            }
        } finally {
            presenter.hide()
        }
    }
}
