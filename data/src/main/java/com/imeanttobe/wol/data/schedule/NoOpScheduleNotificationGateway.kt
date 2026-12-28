package com.imeanttobe.wol.data.schedule

import com.imeanttobe.wol.domain.model.Favorite
import com.imeanttobe.wol.domain.model.WolSendResult
import com.imeanttobe.wol.domain.repository.ScheduleNotificationGateway
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class NoOpScheduleNotificationGateway
    @Inject
    constructor() : ScheduleNotificationGateway {
        override suspend fun notifyExecutionResult(
            favorite: Favorite,
            result: WolSendResult,
        ) = Unit
    }
