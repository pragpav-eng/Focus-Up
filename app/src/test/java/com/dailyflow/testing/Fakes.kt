package com.dailyflow.testing

import com.dailyflow.domain.model.AppLimit
import com.dailyflow.domain.model.InstalledApp
import com.dailyflow.domain.repository.InstalledAppsRepository
import com.dailyflow.domain.repository.RoutineExecutionRepository
import java.time.Instant
import com.dailyflow.domain.model.Task
import com.dailyflow.domain.repository.TaskRepository
import com.dailyflow.domain.model.ExecutionStatus
import com.dailyflow.domain.model.MonitoringReadiness
import com.dailyflow.domain.model.Reminder
import com.dailyflow.domain.model.ReminderAction
import com.dailyflow.domain.repository.LimitNoticeRepository
import com.dailyflow.domain.repository.UsageRepository
import com.dailyflow.domain.model.ReminderCandidate
import com.dailyflow.domain.model.RoutineExecution
import com.dailyflow.domain.repository.ActivationAlarmScheduler
import com.dailyflow.domain.repository.ForegroundEvent
import com.dailyflow.domain.repository.ForegroundEventSource
import com.dailyflow.domain.repository.MonitorServiceController
import com.dailyflow.domain.repository.SystemAccessChecker
import com.dailyflow.service.ReminderPresenter
import com.dailyflow.domain.model.Routine
import com.dailyflow.domain.repository.AppLimitRepository
import com.dailyflow.domain.repository.RoutineRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

class FakeRoutineRepository : RoutineRepository {
    val routines = MutableStateFlow<List<Routine>>(emptyList())
    var failOnSave = false

    override fun observeRoutines(): Flow<List<Routine>> = routines
    override suspend fun getRoutine(id: Long) = routines.value.firstOrNull { it.id == id }
    override suspend fun saveRoutine(routine: Routine): Long {
        if (failOnSave) throw IllegalStateException("db down")
        val id = if (routine.id == 0L) routines.value.size + 1L else routine.id
        routines.value = routines.value.filterNot { it.id == id } + routine.copy(id = id)
        return id
    }
    override suspend fun deleteRoutine(id: Long) { routines.value = routines.value.filterNot { it.id == id } }
}

class FakeAppLimitRepository : AppLimitRepository {
    val limits = MutableStateFlow<List<AppLimit>>(emptyList())

    override fun observeAppLimits(): Flow<List<AppLimit>> = limits
    override suspend fun getAppLimit(id: Long) = limits.value.firstOrNull { it.id == id }
    override suspend fun getLimitFor(packageName: String) = limits.value.firstOrNull { it.packageName == packageName }
    override suspend fun saveAppLimit(limit: AppLimit): Long {
        val id = limits.value.firstOrNull { it.packageName == limit.packageName }?.id ?: (limits.value.size + 1L)
        limits.value = limits.value.filterNot { it.packageName == limit.packageName } + limit.copy(id = id)
        return id
    }
    override suspend fun deleteAppLimit(id: Long) { limits.value = limits.value.filterNot { it.id == id } }
}

class FakeInstalledAppsRepository(var apps: List<InstalledApp> = emptyList(), var fail: Boolean = false) : InstalledAppsRepository {
    override suspend fun getLaunchableApps(): List<InstalledApp> {
        if (fail) throw IllegalStateException("package manager unavailable")
        return apps
    }
}

class FakeRoutineExecutionRepository : RoutineExecutionRepository {
    /** (routineId, scheduledAt) of completed executions (written by the Home checkbox). */
    val completed = MutableStateFlow<List<Pair<Long, Instant>>>(emptyList())
    /** Reminder lifecycle rows written by RecordReminderUseCase. */
    val reminderStates = mutableListOf<RoutineExecution>()

    override fun observeCompletedRoutineIds(from: Instant, to: Instant): Flow<Set<Long>> =
        kotlinx.coroutines.flow.combine(completed) { (list) ->
            list.filter { it.second >= from && it.second < to }.map { it.first }.toSet()
        }
    override suspend fun markCompleted(routineId: Long, scheduledAt: Instant, completedAt: Instant) {
        completed.value = completed.value + (routineId to scheduledAt)
    }
    override suspend fun clearCompleted(routineId: Long, from: Instant, to: Instant) {
        completed.value = completed.value.filterNot { it.first == routineId && it.second >= from && it.second < to }
    }
    override suspend fun getForOccurrence(routineId: Long, scheduledAt: Instant): List<RoutineExecution> =
        reminderStates.filter { it.routineId == routineId && it.scheduledAt == scheduledAt } +
            completed.value.filter { it.first == routineId && it.second == scheduledAt }
                .map { RoutineExecution(routineId, scheduledAt, ExecutionStatus.COMPLETED) }

    override suspend fun recordReminderState(
        routineId: Long, scheduledAt: Instant, status: ExecutionStatus, snoozedUntil: Instant?, remindedAt: Instant?, now: Instant,
    ) {
        val old = reminderStates.firstOrNull { it.routineId == routineId && it.scheduledAt == scheduledAt }
        reminderStates.removeAll { it.routineId == routineId && it.scheduledAt == scheduledAt }
        reminderStates += RoutineExecution(routineId, scheduledAt, status, snoozedUntil, remindedAt ?: old?.remindedAt)
    }
    override suspend fun clearForRoutine(routineId: Long) {
        reminderStates.removeAll { it.routineId == routineId }
        completed.value = completed.value.filterNot { it.first == routineId }
    }
}

class FakeSystemAccessChecker(
    var value: MonitoringReadiness = MonitoringReadiness(usageAccess = true, overlay = true, exactAlarms = true, notifications = true),
) : SystemAccessChecker {
    override fun readiness() = value
}

class FakeAlarmScheduler : ActivationAlarmScheduler {
    val scheduled = mutableListOf<Instant?>()
    override fun schedule(at: Instant?): Boolean { scheduled += at; return true }
}

class FakeServiceController : MonitorServiceController {
    var starts = 0
    var stops = 0
    override fun start(): Boolean { starts++; return true }
    override fun stop() { stops++ }
}

class FakeForegroundEventSource : ForegroundEventSource {
    val events = mutableListOf<ForegroundEvent>()
    val queries = mutableListOf<Pair<Long, Long>>()
    override fun query(fromMs: Long, toMs: Long): List<ForegroundEvent> {
        queries += fromMs to toMs
        return events.filter { it.timeMs in fromMs until toMs }.sortedBy { it.timeMs }
    }
}

/** Records what the engine asked the overlay to do. At most one reminder may be visible, like the real OverlayManager. */
class FakePresenter(var canShow: Boolean = true) : ReminderPresenter {
    /** Every reminder shown, of any kind. */
    val reminders = mutableListOf<Reminder>()
    var current: Reminder? = null
        private set
    var hideCount = 0
    private var callback: ((ReminderAction) -> Unit)? = null

    /** Routine reminders only (what the routine tests care about). */
    val shown: List<ReminderCandidate> get() = reminders.filterIsInstance<Reminder.ForRoutine>().map { it.candidate }
    val visible: ReminderCandidate? get() = (current as? Reminder.ForRoutine)?.candidate

    override fun show(reminder: Reminder, onAction: (ReminderAction) -> Unit): Boolean {
        if (!canShow || current != null) return false
        current = reminder; reminders += reminder; callback = onAction
        return true
    }
    /** Reactions the engine asked to show, in order. */
    val reactions = mutableListOf<Int>()
    override fun showReaction(index: Int) { reactions += index }
    override fun hide() { if (current != null) hideCount++; current = null; callback = null }
    fun tap(action: ReminderAction) = callback!!.invoke(action)
}

class FakeUsageRepository : UsageRepository {
    /** Milliseconds used today per package. */
    val millis = mutableMapOf<String, Long>()
    var queries = 0
    override suspend fun todayForegroundMillis(packages: Set<String>): Map<String, Long> {
        queries++
        return packages.associateWith { millis[it] ?: 0L }
    }
}

class FakeBypassRepository : com.dailyflow.domain.repository.BypassRepository {
    val states = mutableMapOf<Pair<String, Long>, com.dailyflow.domain.model.BypassState>()
    var last: Int? = null
    override suspend fun state(packageName: String, epochDay: Long) =
        states[packageName to epochDay] ?: com.dailyflow.domain.model.BypassState()
    override suspend fun save(packageName: String, epochDay: Long, state: com.dailyflow.domain.model.BypassState) { states[packageName to epochDay] = state }
    override suspend fun lastReaction() = last
    override suspend fun saveLastReaction(index: Int) { last = index }
}

class FakeLimitNoticeRepository : LimitNoticeRepository {
    val warned = mutableSetOf<Pair<String, Long>>()
    override suspend fun wasWarned(packageName: String, epochDay: Long) = (packageName to epochDay) in warned
    override suspend fun markWarned(packageName: String, epochDay: Long) { warned += packageName to epochDay }
}

class FakeTaskRepository : TaskRepository {
    val tasks = MutableStateFlow<List<Task>>(emptyList())
    private var nextId = 1L

    override fun observeTasks(): Flow<List<Task>> = tasks
    override suspend fun getTask(id: Long) = tasks.value.firstOrNull { it.id == id }
    override suspend fun saveTask(task: Task): Long {
        val id = if (task.id == 0L) nextId++ else task.id
        tasks.value = tasks.value.filterNot { it.id == id } + task.copy(id = id, createdAt = Instant.ofEpochSecond(id))
        return id
    }
    override suspend fun setDone(id: Long, done: Boolean) {
        tasks.value = tasks.value.map { if (it.id == id) it.copy(done = done) else it }
    }
    override suspend fun deleteTask(id: Long) { tasks.value = tasks.value.filterNot { it.id == id } }
}

class FakeOnboardingRepository(initial: Boolean = false) : com.dailyflow.domain.repository.OnboardingRepository {
    val flag = kotlinx.coroutines.flow.MutableStateFlow(initial)
    override val completed: kotlinx.coroutines.flow.Flow<Boolean> = flag
    override suspend fun markCompleted() { flag.value = true }
}
