package com.imeanttobe.wol.domain.repository

import com.imeanttobe.wol.domain.model.WolSendResult
import com.imeanttobe.wol.domain.model.WolTarget

interface WolPacketRepository {
    suspend fun sendMagicPacket(target: WolTarget): WolSendResult
}
