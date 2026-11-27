package com.dailyflow.domain.usecase

import com.dailyflow.domain.model.InstalledApp
import com.dailyflow.domain.repository.InstalledAppsRepository
import javax.inject.Inject

class GetInstalledAppsUseCase @Inject constructor(private val repository: InstalledAppsRepository) {
    suspend operator fun invoke(): Result<List<InstalledApp>> = runCatching { repository.getLaunchableApps() }
}
