package com.imeanttobe.wol.domain.model

data class WolTargetInput(
    val macAddress: String,
    val host: String = "",
    val port: String = "",
    val alias: String = "",
)

enum class MacValidationError {
    BLANK,
    INVALID_FORMAT,
}

enum class HostValidationError {
    INVALID_FORMAT,
}

enum class PortValidationError {
    NOT_A_NUMBER,
    OUT_OF_RANGE,
}

data class WolInputErrors(
    val macError: MacValidationError? = null,
    val hostError: HostValidationError? = null,
    val portError: PortValidationError? = null,
    val scheduleError: ScheduleValidationError? = null,
) {
    val hasError: Boolean
        get() = macError != null || hostError != null || portError != null || scheduleError != null
}

data class ValidatedWolInput(
    val target: WolTarget,
    val alias: String,
)

sealed interface WolValidationResult {
    data class Valid(
        val input: ValidatedWolInput,
    ) : WolValidationResult

    data class Invalid(
        val errors: WolInputErrors,
    ) : WolValidationResult
}
