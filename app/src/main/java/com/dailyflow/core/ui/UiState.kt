package com.dailyflow.core.ui

/**
 * Standard screen-level state: every data-driven screen exposes loading, empty, error and content.
 * Implementations are immutable.
 */
sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data object Empty : UiState<Nothing>
    data class Error(val message: String) : UiState<Nothing>
    data class Content<T>(val data: T) : UiState<T>
}
