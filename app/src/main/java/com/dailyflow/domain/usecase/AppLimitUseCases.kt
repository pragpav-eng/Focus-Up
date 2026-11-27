package com.dailyflow.domain.usecase

import com.dailyflow.domain.model.AppLimit
import com.dailyflow.domain.model.DomainValidationException
import com.dailyflow.domain.repository.AppLimitRepository
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

class ObserveAppLimitsUseCase @Inject constructor(private val repository: AppLimitRepository) {
    operator fun invoke(): Flow<List<AppLimit>> = repository.observeAppLimits()
}

class SaveAppLimitUseCase @Inject constructor(private val repository: AppLimitRepository) {
    suspend operator fun invoke(limit: AppLimit): Result<Long> {
        val error = when {
            limit.packageName.isBlank() -> "An application must be selected."
            limit.dailyLimitMinutes !in 1..MAX_LIMIT_MINUTES ->
                "Daily limit must be between 1 and $MAX_LIMIT_MINUTES minutes."
            limit.warningThresholdPercent !in 1..100 -> "Warning threshold must be between 1% and 100%."
            else -> null
        }
        if (error != null) return Result.failure(DomainValidationException(error))
        return runCatching {
            // A new limit must not silently overwrite an existing one for the same app.
            if (limit.id == 0L && repository.getLimitFor(limit.packageName) != null) {
                throw DomainValidationException("A limit already exists for this app. Edit it instead.")
            }
            repository.saveAppLimit(limit)
        }
    }

    companion object {
        const val MAX_LIMIT_MINUTES = 24 * 60
    }
}

class GetAppLimitUseCase @Inject constructor(private val repository: AppLimitRepository) {
    suspend operator fun invoke(id: Long): AppLimit? = repository.getAppLimit(id)
}

class DeleteAppLimitUseCase @Inject constructor(private val repository: AppLimitRepository) {
    suspend operator fun invoke(id: Long): Result<Unit> = runCatching { repository.deleteAppLimit(id) }
}
