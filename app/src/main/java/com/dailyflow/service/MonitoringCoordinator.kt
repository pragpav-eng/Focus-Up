package com.dailyflow.service

import com.dailyflow.core.common.ApplicationScope
import com.dailyflow.domain.repository.ActivationAlarmScheduler
import com.dailyflow.domain.repository.MonitorServiceController
import com.dailyflow.domain.schedule.RoutineSchedule
import com.dailyflow.domain.usecase.GetMonitoringWindowsUseCase
import com.dailyflow.domain.usecase.GetMonitoringReadinessUseCase
import com.dailyflow.domain.usecase.GetNextActivationUseCase
import com.dailyflow.domain.usecase.ObserveAppLimitsUseCase
import com.dailyflow.domain.usecase.ObserveRoutinesUseCase
import com.dailyflow.domain.usecase.DisableFinishedTestRoutinesUseCase
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Keeps the OS in line with the routines in the database. [sync] is idempotent and is called when:
 * routines change, the activation alarm fires, the device reboots, the clock/zone/date changes,
 * the app is updated, exact-alarm permission changes, and the app opens.
 */
@Singleton
class MonitoringCoordinator @Inject constructor(
    private val getNextActivation: GetNextActivationUseCase,
    private val getMonitoringWindows: GetMonitoringWindowsUseCase,
    private val readiness: GetMonitoringReadinessUseCase,
    private val alarms: ActivationAlarmScheduler,
    private val serviceController: MonitorServiceController,
    private val observeRoutines: ObserveRoutinesUseCase,
    private val observeAppLimits: ObserveAppLimitsUseCase,
    private val disableFinishedTestRoutines: DisableFinishedTestRoutinesUseCase,
    @ApplicationScope private val scope: CoroutineScope,
) {
    private val mutex = Mutex()

    /** Re-syncs whenever routines are created, edited, toggled or deleted. Call once from Application. */
    fun startObserving() {
        scope.launch {
            try {
                combine(observeRoutines().distinctUntilChanged(), observeAppLimits().distinctUntilChanged()) { _, _ -> }
                    .collect { sync("routines or limits changed") }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                DfLog.e(LogTags.SERVICE, "Routine observation failed", e)
            }
        }
    }

    suspend fun sync(reason: String) = mutex.withLock {
        val access = readiness()
        DfLog.i(LogTags.SERVICE, "sync: $reason | usageAccess=${access.usageAccess} overlay=${access.overlay} exactAlarms=${access.exactAlarms} notifications=${access.notifications}")
        disableFinishedTestRoutines().takeIf { it > 0 }?.let { DfLog.i(LogTags.SERVICE, "Switched off $it finished test routine(s) (kept, not deleted)") }
        alarms.schedule(getNextActivation())
        if (shouldMonitorNow()) serviceController.start() else serviceController.stop()
    }

    /** Called by the service when it stops, so a finished test routine is switched off right away. */
    suspend fun cleanup() { disableFinishedTestRoutines() }

    /**
     * True only when it is genuinely useful AND possible to monitor: both required accesses are
     * granted and either an enabled routine with selected apps is inside its window, or at least one app limit is enabled.
     */
    suspend fun shouldMonitorNow(): Boolean {
        val r = readiness()
        if (!r.canMonitor) {
            DfLog.w(LogTags.SERVICE, "Not monitoring: missing access (usage=${r.usageAccess}, overlay=${r.overlay})")
            return false
        }
        // Enabled app limits need watching all day (usage accumulates, and the block must come back on every open).
        val limitCount = observeAppLimits().first().count { it.enabled }
        val active = getMonitoringWindows().filter { it.routine.selectedPackages.isNotEmpty() }
        DfLog.d(LogTags.SERVICE, "Routines active or starting within ${RoutineSchedule.INEXACT_LEAD.toMinutes()} min, with apps: ${active.map { it.routine.title }}; enabled app limits: $limitCount")
        return active.isNotEmpty() || limitCount > 0
    }
}
