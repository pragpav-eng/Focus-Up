package com.dailyflow.service

import android.content.Context
import android.graphics.ImageDecoder
import android.graphics.drawable.Animatable
import android.os.Build
import kotlinx.coroutines.withContext
import android.content.Intent
import android.graphics.PixelFormat
import android.provider.Settings
import android.view.Gravity
import android.view.WindowManager
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.ComposeView
import com.dailyflow.domain.model.Task
import com.dailyflow.domain.usecase.ObservePendingTasksUseCase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.dailyflow.BuildConfig
import com.dailyflow.R
import com.dailyflow.core.ui.formatMinutes
import com.dailyflow.core.ui.formatShort
import com.dailyflow.domain.model.Reminder
import com.dailyflow.domain.model.ReminderAction
import com.dailyflow.domain.model.ReminderCandidate
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Shows the floating reminder with WindowManager + TYPE_APPLICATION_OVERLAY (requires the
 * "Display over other apps" permission, SYSTEM_ALERT_WINDOW). At most one overlay exists at a time.
 * Must be used from the main thread.
 */
@Singleton
class OverlayManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val audioFocus: AudioFocusHolder,
    private val observePendingTasks: ObservePendingTasksUseCase,
) : ReminderPresenter {

    private val windowManager = context.getSystemService(WindowManager::class.java)
    private var view: ComposeView? = null
    private var owner: OverlayLifecycleOwner? = null
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val tasks = MutableStateFlow<List<Task>>(emptyList())
    private var tasksJob: Job? = null
    private val reaction = MutableStateFlow<ReactionUi?>(null)
    private var reactionJob: Job? = null

    val isShowing: Boolean get() = view != null

    private companion object {
        /** The bundled cat GIFs, in loop order (res/raw/cat_1.gif .. cat_9.gif). */
        val REACTION_RES = intArrayOf(
            R.raw.cat_1, R.raw.cat_2, R.raw.cat_3, R.raw.cat_4, R.raw.cat_5,
            R.raw.cat_6, R.raw.cat_7, R.raw.cat_8, R.raw.cat_9,
        )
    }

    override fun show(reminder: Reminder, onAction: (ReminderAction) -> Unit): Boolean {
        if (view != null) {
            DfLog.d(LogTags.OVERLAY, "show() ignored: an overlay is already visible")
            return false
        }
        if (!Settings.canDrawOverlays(context)) {
            DfLog.w(LogTags.OVERLAY, "show() refused: overlay permission not granted")
            return false
        }
        val content = contentFor(reminder)
        reaction.value = null
        val block = content is OverlayContent.Block
        val lifecycleOwner = OverlayLifecycleOwner()
        val handleAction: (ReminderAction) -> Unit = { action ->
            if (action == ReminderAction.GO_HOME) goHome()
            onAction(action)
        }
        val composeView = ComposeView(context).apply {
            setViewTreeLifecycleOwner(lifecycleOwner)
            setViewTreeSavedStateRegistryOwner(lifecycleOwner)
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
            setContent {
                val pending by tasks.collectAsState()
                val reactionState by reaction.collectAsState()
                when (content) {
                    is OverlayContent.Block -> BlockOverlayContent(content.model, pending, reactionState, handleAction)
                    is OverlayContent.RoutineCard -> ReminderOverlayContent(content.candidate, handleAction)
                    is OverlayContent.LimitWarning -> LimitWarningContent(content.title, content.detail, handleAction)
                }
            }
        }
        val params = if (block) {
            // Full screen: it covers the app and swallows touches, so the app underneath can't be used
            // until the user picks an option. The app itself is not touched, closed or controlled.
            WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT,
            )
        } else {
            WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                // Not focusable: never steals keyboard/back from the app underneath.
                // Not touch modal: touches outside the card go to the app underneath.
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
                PixelFormat.TRANSLUCENT,
            ).apply { gravity = Gravity.TOP }
        }

        return try {
            lifecycleOwner.resume()
            windowManager.addView(composeView, params)
            view = composeView
            owner = lifecycleOwner
            // The full-screen block hides the app but not its sound; take audio focus so it pauses.
            if (block) {
                audioFocus.acquire()
                // Live list of pending tasks for the glass panel; stops when the block goes away.
                tasksJob = scope.launch {
                    observePendingTasks().catch { DfLog.w(LogTags.OVERLAY, "Could not load tasks for the block screen", it) }.collect { tasks.value = it }
                }
            }
            DfLog.i(LogTags.OVERLAY, "Overlay added: ${content::class.simpleName}")
            true
        } catch (e: RuntimeException) {
            // BadTokenException / SecurityException, e.g. permission revoked between the check and addView.
            DfLog.e(LogTags.OVERLAY, "Could not add overlay", e)
            lifecycleOwner.destroy()
            false
        }
    }

    /** Decodes bundled cat GIF [index] and shows it. One at a time; any failure brings Continue Anyway back. */
    override fun showReaction(index: Int) {
        if (view == null || reactionJob?.isActive == true || this.reaction.value != null) return
        this.reaction.value = ReactionUi.Loading
        reactionJob = scope.launch {
            this@OverlayManager.reaction.value = loadReaction(index)
        }
    }

    private suspend fun loadReaction(index: Int): ReactionUi {
        // Animated GIFs need ImageDecoder (Android 9+); on older versions let the user continue instead.
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return ReactionUi.Failed
        return try {
            val drawable = withContext(Dispatchers.Default) {
                ImageDecoder.decodeDrawable(ImageDecoder.createSource(context.resources, REACTION_RES[index % REACTION_RES.size]))
            }
            ReactionUi.Loaded(drawable)
        } catch (e: Exception) {
            DfLog.w(LogTags.OVERLAY, "Could not decode the reaction GIF", e)
            ReactionUi.Failed
        }
    }

    /** Sends the user to the launcher. Android may refuse background activity starts; then the user uses the Home gesture. */
    private fun goHome() {
        try {
            context.startActivity(
                Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
            DfLog.i(LogTags.OVERLAY, "Go home requested")
        } catch (e: RuntimeException) {
            DfLog.w(LogTags.OVERLAY, "Could not open the home screen from the overlay", e)
        }
    }

    /** What to draw for a reminder. Texts are resolved here, in the UI layer, from string resources. */
    private sealed interface OverlayContent {
        data class RoutineCard(val candidate: ReminderCandidate) : OverlayContent
        data class Block(val model: BlockModel) : OverlayContent
        data class LimitWarning(val title: String, val detail: String) : OverlayContent
    }

    private fun appLabel(packageName: String): String = try {
        val pm = context.packageManager
        pm.getApplicationInfo(packageName, 0).loadLabel(pm).toString()
    } catch (_: Exception) {
        packageName // uninstalled or not visible: fall back to the package name
    }

    private fun contentFor(reminder: Reminder): OverlayContent = when (reminder) {
        is Reminder.ForRoutine -> {
            val r = reminder.candidate.routine
            if (r.blockMode) {
                OverlayContent.Block(
                    BlockModel(
                        header = context.getString(R.string.block_header),
                        title = r.title,
                        message = r.description.ifBlank {
                            context.getString(R.string.overlay_schedule, r.scheduledTime.formatShort(), r.durationMinutes.formatMinutes())
                        },
                        allowContinue = BuildConfig.ALLOW_CONTINUE_ANYWAY,
                        limitBypass = false,
                        allowSnooze = true,
                    ),
                )
            } else {
                OverlayContent.RoutineCard(reminder.candidate)
            }
        }
        is Reminder.LimitExceeded -> {
            OverlayContent.Block(
                BlockModel(
                    header = context.getString(R.string.limit_block_header),
                    title = context.getString(R.string.limit_block_title),
                    message = context.getString(R.string.limit_block_message),
                    allowContinue = true,
                    limitBypass = true,
                    allowSnooze = false,
                ),
            )
        }
        is Reminder.LimitWarning -> {
            val app = appLabel(reminder.limit.packageName)
            OverlayContent.LimitWarning(
                title = context.getString(R.string.limit_warn_title, app, reminder.usedMinutes, reminder.limit.dailyLimitMinutes),
                detail = context.getString(
                    R.string.limit_warn_detail,
                    reminder.limit.warningThresholdPercent,
                    (reminder.limit.dailyLimitMinutes - reminder.usedMinutes).coerceAtLeast(0),
                ),
            )
        }
    }

    override fun hide() {
        val v = view ?: return
        view = null
        try {
            windowManager.removeViewImmediate(v)
        } catch (e: IllegalArgumentException) {
            DfLog.w(LogTags.OVERLAY, "Overlay was already removed", e) // view not attached
        }
        owner?.destroy()
        owner = null
        tasksJob?.cancel()
        tasksJob = null
        reactionJob?.cancel()
        reactionJob = null
        (reaction.value as? ReactionUi.Loaded)?.let { (it.drawable as? Animatable)?.stop() }
        reaction.value = null
        audioFocus.releaseSoon()
        DfLog.i(LogTags.OVERLAY, "Overlay removed")
    }
}
