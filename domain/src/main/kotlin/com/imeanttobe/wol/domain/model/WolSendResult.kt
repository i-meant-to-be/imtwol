package com.imeanttobe.wol.domain.model

sealed interface WolSendFailureReason {
    data object NoNetwork : WolSendFailureReason

    data object LocalNetworkUnavailable : WolSendFailureReason

    data object LocalNetworkPermissionRequired : WolSendFailureReason

    data object BroadcastPermissionDenied : WolSendFailureReason

    data object InvalidAddress : WolSendFailureReason

    data object UnknownHost : WolSendFailureReason

    data class SendFailed(
        val message: String? = null,
    ) : WolSendFailureReason
}

sealed interface WolSendResult {
    data object Success : WolSendResult

    data class Failure(
        val reason: WolSendFailureReason,
    ) : WolSendResult
}
