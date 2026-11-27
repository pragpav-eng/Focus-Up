package com.dailyflow.domain.usecase

import com.dailyflow.domain.model.DomainValidationException
import com.dailyflow.domain.model.Routine
import com.dailyflow.domain.repository.RoutineRepository
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

class ObserveRoutinesUseCase @Inject constructor(private val repository: RoutineRepository) {
    operator fun invoke(): Flow<List<Routine>> = repository.observeRoutines()
}

class SaveRoutineUseCase @Inject constructor(private val repository: RoutineRepository) {
    suspend operator fun invoke(routine: Routine): Result<Long> {
        val error = validate(routine)
        if (error != null) return Result.failure(DomainValidationException(error))
        return runCatching { repository.saveRoutine(routine.copy(title = routine.title.trim())) }
    }

    private fun validate(routine: Routine): String? = when {
        routine.title.isBlank() -> "Routine title must not be blank."
        routine.durationMinutes !in 1..MAX_DURATION_MINUTES ->
            "Duration must be between 1 and $MAX_DURATION_MINUTES minutes."
        routine.repeatDays.days.isEmpty() -> "Select at least one day."
        else -> null
    }

    companion object {
        const val MAX_DURATION_MINUTES = 24 * 60
    }
}

class GetRoutineUseCase @Inject constructor(private val repository: RoutineRepository) {
    suspend operator fun invoke(id: Long): Routine? = repository.getRoutine(id)
}

class DeleteRoutineUseCase @Inject constructor(private val repository: RoutineRepository) {
    suspend operator fun invoke(id: Long): Result<Unit> = runCatching { repository.deleteRoutine(id) }
}
