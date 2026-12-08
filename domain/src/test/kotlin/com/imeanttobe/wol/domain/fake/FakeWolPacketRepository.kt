package com.imeanttobe.wol.domain.fake

import com.imeanttobe.wol.domain.model.WolSendResult
import com.imeanttobe.wol.domain.model.WolTarget
import com.imeanttobe.wol.domain.repository.WolPacketRepository

internal class FakeWolPacketRepository(
    var nextResult: WolSendResult = WolSendResult.Success,
) : WolPacketRepository {
    private val _sentTargets = mutableListOf<WolTarget>()
    val sentTargets: List<WolTarget>
        get() = _sentTargets.toList()

    var onSend: (suspend (WolTarget) -> WolSendResult)? = null

    override suspend fun sendMagicPacket(target: WolTarget): WolSendResult {
        _sentTargets += target
        return onSend?.invoke(target) ?: nextResult
    }
}
