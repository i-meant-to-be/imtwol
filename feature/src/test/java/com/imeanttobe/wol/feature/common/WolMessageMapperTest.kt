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
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WolMessageMapperTest {
    @Test
    fun validationErrorsMapToExpectedMessages() {
        assertEquals("MAC 주소를 입력해 주세요.", WolMessageMapper.toMessage(MacValidationError.BLANK))
        assertEquals(
            "올바른 MAC 주소(12자리 16진수)를 입력해 주세요.",
            WolMessageMapper.toMessage(MacValidationError.INVALID_FORMAT),
        )
        assertEquals(
            "올바른 IPv4 주소 또는 도메인을 입력해 주세요.",
            WolMessageMapper.toMessage(HostValidationError.INVALID_FORMAT),
        )
        assertEquals("포트는 숫자로 입력해 주세요.", WolMessageMapper.toMessage(PortValidationError.NOT_A_NUMBER))
        assertEquals("포트는 1~65535 범위로 입력해 주세요.", WolMessageMapper.toMessage(PortValidationError.OUT_OF_RANGE))
    }

    @Test
    fun sendResultsMapToExpectedMessages() {
        assertEquals("매직 패킷을 전송했습니다.", WolMessageMapper.toMessage(WolSendResult.Success))
        assertEquals(
            WolMessageMapper.toMessage(WolSendWarning.LOCAL_NETWORK_UNAVAILABLE_FOR_BROADCAST),
            WolMessageMapper.toMessage(
                WolSendResult.SuccessWithWarning(WolSendWarning.LOCAL_NETWORK_UNAVAILABLE_FOR_BROADCAST),
            ),
        )
        assertTrue(
            WolMessageMapper.toMessage(WolSendWarning.LOCAL_NETWORK_UNAVAILABLE_FOR_BROADCAST).contains("Wi-Fi"),
        )
        assertEquals(
            "네트워크에 연결되어 있지 않습니다. 연결 상태를 확인해 주세요.",
            WolMessageMapper.toMessage(WolSendResult.Failure(WolSendFailureReason.NoNetwork)),
        )
        assertEquals(
            "대상 주소가 올바르지 않습니다. IP 또는 도메인을 확인해 주세요.",
            WolMessageMapper.toMessage(WolSendResult.Failure(WolSendFailureReason.InvalidAddress)),
        )
        assertEquals(
            "도메인 주소를 찾을 수 없습니다. 주소와 네트워크 연결을 확인해 주세요.",
            WolMessageMapper.toMessage(WolSendResult.Failure(WolSendFailureReason.UnknownHost)),
        )
        assertEquals(
            "매직 패킷 전송에 실패했습니다.",
            WolMessageMapper.toMessage(WolSendResult.Failure(WolSendFailureReason.SendFailed(null))),
        )
        assertEquals(
            "매직 패킷 전송에 실패했습니다.",
            WolMessageMapper.toMessage(WolSendResult.Failure(WolSendFailureReason.SendFailed("   "))),
        )
        assertEquals(
            "매직 패킷 전송에 실패했습니다. (Network is unreachable)",
            WolMessageMapper.toMessage(
                WolSendResult.Failure(WolSendFailureReason.SendFailed("  Network is unreachable  ")),
            ),
        )
    }

    @Test
    fun storageWriteErrorsMapToExpectedMessages() {
        assertEquals(
            "즐겨찾기는 최대 ${AppSnapshot.MAX_FAVORITES}개까지 등록할 수 있습니다.",
            WolMessageMapper.toMessage(StorageWriteError.FavoriteLimitExceeded),
        )
        assertEquals(
            "이미 동일한 대상이 즐겨찾기에 등록되어 있습니다.",
            WolMessageMapper.toMessage(StorageWriteError.DuplicateFavoriteTarget),
        )
        assertEquals(
            "수정할 즐겨찾기를 찾을 수 없습니다.",
            WolMessageMapper.toMessage(StorageWriteError.FavoriteNotFound),
        )
        assertEquals(
            "임시 모드에서는 데이터를 저장할 수 없습니다.",
            WolMessageMapper.toMessage(StorageWriteError.BlockedInTemporaryMode),
        )
        assertEquals(
            "데이터 저장에 실패했습니다. 잠시 후 다시 시도해 주세요.",
            WolMessageMapper.toMessage(StorageWriteError.StorageIoFailure("disk full")),
        )
    }

    @Test
    fun temporaryFallbackReasonsMapToExpectedMessages() {
        assertEquals(
            "저장소 응답이 지연되어 임시 모드로 실행되었습니다.",
            WolMessageMapper.toMessage(TemporaryFallbackReason.TIMEOUT),
        )
        assertEquals(
            "저장소를 읽지 못해 임시 모드로 실행되었습니다.",
            WolMessageMapper.toMessage(TemporaryFallbackReason.READ_FAILED),
        )
    }
}
