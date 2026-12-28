package com.imeanttobe.wol.domain.repository

import com.imeanttobe.wol.domain.model.Favorite
import com.imeanttobe.wol.domain.model.WolSendResult

interface ScheduleNotificationGateway {
    suspend fun notifyExecutionResult(
        favorite: Favorite,
        result: WolSendResult,
    )
}
