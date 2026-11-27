package com.dailyflow.domain.repository

import com.dailyflow.domain.model.InstalledApp

interface InstalledAppsRepository {
    /** Launchable apps (excluding DailyFlow itself), sorted by label. */
    suspend fun getLaunchableApps(): List<InstalledApp>
}
