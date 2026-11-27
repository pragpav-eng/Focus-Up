package com.dailyflow.domain.model

data class AppLimit(
    val id: Long = 0,
    val packageName: String,
    val dailyLimitMinutes: Int,
    /** Percentage (1..100) of the daily limit at which a warning should be raised. */
    val warningThresholdPercent: Int = DEFAULT_WARNING_PERCENT,
    val enabled: Boolean = true,
) {
    companion object {
        const val DEFAULT_WARNING_PERCENT = 80
    }
}
