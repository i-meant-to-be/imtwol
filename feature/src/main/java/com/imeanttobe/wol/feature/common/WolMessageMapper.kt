package com.imeanttobe.wol.feature.common

import com.imeanttobe.wol.domain.model.AppSnapshot
import com.imeanttobe.wol.domain.model.HostValidationError
import com.imeanttobe.wol.domain.model.MacValidationError
import com.imeanttobe.wol.domain.model.PortValidationError
import com.imeanttobe.wol.domain.model.StorageWriteError
import com.imeanttobe.wol.domain.model.TemporaryFallbackReason
import com.imeanttobe.wol.domain.model.WolSendFailureReason
import com.imeanttobe.wol.domain.model.WolSendResult
import com.imeanttobe.wol.domain.model.WolSendWarning

object WolMessageMapper {
    fun toMessage(error: MacValidationError): String = when (error) {
        MacValidationError.BLANK -> "MAC 주소를 입력해 주세요."
        MacValidationError.INVALID_FORMAT -> "올바른 MAC 주소(12자리 16진수)를 입력해 주세요."
    }

    fun toMessage(error: HostValidationError): String = when (error) {
        HostValidationError.INVALID_FORMAT -> "올바른 IPv4 주소 또는 도메인을 입력해 주세요."
    }

    fun toMessage(error: PortValidationError): String = when (error) {
        PortValidationError.NOT_A_NUMBER -> "포트는 숫자로 입력해 주세요."
        PortValidationError.OUT_OF_RANGE -> "포트는 1~65535 범위로 입력해 주세요."
    }

    fun toMessage(result: WolSendResult): String = when (result) {
        WolSendResult.Success -> "매직 패킷을 전송했습니다."
        is WolSendResult.SuccessWithWarning -> toMessage(result.warning)
        is WolSendResult.Failure -> toMessage(result.reason)
    }

    fun toMessage(warning: WolSendWarning): String = when (warning) {
        WolSendWarning.LOCAL_NETWORK_UNAVAILABLE_FOR_BROADCAST ->
            "매직 패킷을 전송했지만 로컬 네트워크(Wi-Fi)에 연결되어 있지 않아 전달되지 않을 수 있습니다."
    }

    fun toMessage(reason: WolSendFailureReason): String = when (reason) {
        WolSendFailureReason.NoNetwork ->
            "네트워크에 연결되어 있지 않습니다. 연결 상태를 확인해 주세요."
        WolSendFailureReason.InvalidAddress ->
            "대상 주소가 올바르지 않습니다. IP 또는 도메인을 확인해 주세요."
        WolSendFailureReason.UnknownHost ->
            "도메인 주소를 찾을 수 없습니다. 주소와 네트워크 연결을 확인해 주세요."
        is WolSendFailureReason.SendFailed -> {
            val detail = reason.message?.trim().orEmpty()
            if (detail.isEmpty()) {
                "매직 패킷 전송에 실패했습니다."
            } else {
                "매직 패킷 전송에 실패했습니다. ($detail)"
            }
        }
    }

    fun toMessage(error: StorageWriteError): String = when (error) {
        StorageWriteError.FavoriteLimitExceeded ->
            "즐겨찾기는 최대 ${AppSnapshot.MAX_FAVORITES}개까지 등록할 수 있습니다."
        StorageWriteError.DuplicateFavoriteTarget ->
            "이미 동일한 대상이 즐겨찾기에 등록되어 있습니다."
        StorageWriteError.FavoriteNotFound ->
            "수정할 즐겨찾기를 찾을 수 없습니다."
        StorageWriteError.BlockedInTemporaryMode ->
            "임시 모드에서는 데이터를 저장할 수 없습니다."
        is StorageWriteError.StorageIoFailure ->
            "데이터 저장에 실패했습니다. 잠시 후 다시 시도해 주세요."
    }

    fun toMessage(reason: TemporaryFallbackReason): String = when (reason) {
        TemporaryFallbackReason.TIMEOUT ->
            "저장소 응답이 지연되어 임시 모드로 실행되었습니다."
        TemporaryFallbackReason.READ_FAILED ->
            "저장소를 읽지 못해 임시 모드로 실행되었습니다."
    }
}
