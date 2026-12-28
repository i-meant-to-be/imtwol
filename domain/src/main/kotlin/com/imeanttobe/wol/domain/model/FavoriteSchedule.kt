package com.imeanttobe.wol.domain.model

import java.time.DayOfWeek

data class FavoriteSchedule(
    val enabled: Boolean,
    val hour: Int,
    val minute: Int,
    val daysOfWeek: Set<DayOfWeek>,
) {
    init {
        require(hour in MIN_HOUR..MAX_HOUR) { "hour must be in $MIN_HOUR..$MAX_HOUR, was $hour" }
        require(minute in MIN_MINUTE..MAX_MINUTE) { "minute must be in $MIN_MINUTE..$MAX_MINUTE, was $minute" }
        require(!enabled || daysOfWeek.isNotEmpty()) {
            "daysOfWeek must not be empty when schedule is enabled"
        }
    }

    companion object {
        const val MIN_HOUR = 0
        const val MAX_HOUR = 23
        const val MIN_MINUTE = 0
        const val MAX_MINUTE = 59
        const val DEFAULT_HOUR = 9
        const val DEFAULT_MINUTE = 0

        val ALL_DAYS: Set<DayOfWeek> = DayOfWeek.entries.toSet()

        fun defaultEnabled(): FavoriteSchedule =
            FavoriteSchedule(
                enabled = true,
                hour = DEFAULT_HOUR,
                minute = DEFAULT_MINUTE,
                daysOfWeek = ALL_DAYS,
            )
    }
}

data class FavoriteScheduleInput(
    val enabled: Boolean,
    val hour: Int,
    val minute: Int,
    val daysOfWeek: Set<DayOfWeek>,
)

enum class ScheduleValidationError {
    INVALID_HOUR,
    INVALID_MINUTE,
    EMPTY_DAYS_OF_WEEK,
}

sealed interface FavoriteScheduleValidationResult {
    data class Valid(
        val schedule: FavoriteSchedule?,
    ) : FavoriteScheduleValidationResult

    data class Invalid(
        val error: ScheduleValidationError,
    ) : FavoriteScheduleValidationResult
}

sealed interface FavoriteScheduleUpdate {
    data object PreserveExisting : FavoriteScheduleUpdate

    data class Overwrite(
        val input: FavoriteScheduleInput?,
    ) : FavoriteScheduleUpdate
}
