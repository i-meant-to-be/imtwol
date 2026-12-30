package com.imeanttobe.wol.notification

import com.imeanttobe.wol.R
import com.imeanttobe.wol.domain.model.Favorite
import com.imeanttobe.wol.domain.model.WolSendResult
import com.imeanttobe.wol.feature.common.UiText
import com.imeanttobe.wol.feature.common.WolMessageMapper

data class ScheduledWolNotificationContent(
    val title: UiText,
    val body: UiText,
    val isSuccess: Boolean,
)

object ScheduledWolNotificationFormatter {
    fun format(
        favorite: Favorite,
        result: WolSendResult,
    ): ScheduledWolNotificationContent {
        val isSuccess = result is WolSendResult.Success
        val titleResId =
            if (isSuccess) {
                R.string.notification_schedule_result_success_title
            } else {
                R.string.notification_schedule_result_failure_title
            }

        return ScheduledWolNotificationContent(
            title = UiText.StringResource(titleResId, favorite.displayName),
            body = WolMessageMapper.toMessage(result),
            isSuccess = isSuccess,
        )
    }
}
