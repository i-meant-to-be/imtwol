package com.imeanttobe.wol.domain.fake

import com.imeanttobe.wol.domain.model.Favorite
import com.imeanttobe.wol.domain.model.WolSendResult
import com.imeanttobe.wol.domain.repository.ScheduleNotificationGateway

internal class FakeScheduleNotificationGateway : ScheduleNotificationGateway {
    private val _notifications = mutableListOf<Pair<Favorite, WolSendResult>>()
    val notifications: List<Pair<Favorite, WolSendResult>>
        get() = _notifications.toList()

    var onNotify: (suspend (Favorite, WolSendResult) -> Unit)? = null

    override suspend fun notifyExecutionResult(
        favorite: Favorite,
        result: WolSendResult,
    ) {
        _notifications += favorite to result
        onNotify?.invoke(favorite, result)
    }
}
