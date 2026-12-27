package com.imeanttobe.wol.domain.model

enum class ScheduledWolSkipReason {
    STORAGE_UNAVAILABLE,
    FAVORITE_NOT_FOUND,
    SCHEDULE_DISABLED,
}

sealed interface ScheduledWolExecutionResult {
    data class Skipped(
        val reason: ScheduledWolSkipReason,
    ) : ScheduledWolExecutionResult

    data class Executed(
        val favorite: Favorite,
        val sendResult: WolSendResult,
    ) : ScheduledWolExecutionResult
}
