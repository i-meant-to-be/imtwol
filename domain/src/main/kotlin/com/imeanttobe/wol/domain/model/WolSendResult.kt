package com.imeanttobe.wol.domain.model

enum class WolSendWarning {
    LOCAL_NETWORK_UNAVAILABLE_FOR_BROADCAST,
}

sealed interface WolSendFailureReason {
    data object NoNetwork : WolSendFailureReason

    data object InvalidAddress : WolSendFailureReason

    data object UnknownHost : WolSendFailureReason

    data class SendFailed(val message: String? = null) : WolSendFailureReason
}

sealed interface WolSendResult {
    data object Success : WolSendResult

    data class SuccessWithWarning(val warning: WolSendWarning) : WolSendResult

    data class Failure(val reason: WolSendFailureReason) : WolSendResult
}
