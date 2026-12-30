package com.imeanttobe.wol.notification

import com.imeanttobe.wol.R
import com.imeanttobe.wol.domain.model.Favorite
import com.imeanttobe.wol.domain.model.TargetHost
import com.imeanttobe.wol.domain.model.WolSendFailureReason
import com.imeanttobe.wol.domain.model.WolSendResult
import com.imeanttobe.wol.domain.model.WolTarget
import com.imeanttobe.wol.feature.common.UiText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import com.imeanttobe.wol.feature.R as FeatureR

class ScheduledWolNotificationFormatterTest {
    @Test
    fun formatSuccessUsesAliasAndSuccessResources() {
        val favorite = createFavorite(alias = "Home desktop")

        val content = ScheduledWolNotificationFormatter.format(favorite, WolSendResult.Success)

        assertTrue(content.isSuccess)
        assertEquals(
            UiText.StringResource(R.string.notification_schedule_result_success_title, "Home desktop"),
            content.title,
        )
        assertEquals(
            UiText.StringResource(FeatureR.string.wol_send_success),
            content.body,
        )
    }

    @Test
    fun formatUsesNormalizedMacWhenAliasIsBlank() {
        val favorite = createFavorite(alias = "   ")

        val content = ScheduledWolNotificationFormatter.format(favorite, WolSendResult.Success)

        assertEquals(
            UiText.StringResource(R.string.notification_schedule_result_success_title, "AA:BB:CC:DD:EE:FF"),
            content.title,
        )
    }

    @Test
    fun formatFailureMapsAllSendFailureReasons() {
        val favorite = createFavorite(alias = "Office PC")
        val cases =
            listOf(
                WolSendFailureReason.NoNetwork to
                    UiText.StringResource(FeatureR.string.error_send_no_network),
                WolSendFailureReason.LocalNetworkUnavailable to
                    UiText.StringResource(FeatureR.string.error_send_local_network_unavailable),
                WolSendFailureReason.LocalNetworkPermissionRequired to
                    UiText.StringResource(FeatureR.string.error_send_local_network_permission_required),
                WolSendFailureReason.BroadcastPermissionDenied to
                    UiText.StringResource(FeatureR.string.error_send_broadcast_permission_denied),
                WolSendFailureReason.InvalidAddress to
                    UiText.StringResource(FeatureR.string.error_send_invalid_address),
                WolSendFailureReason.UnknownHost to
                    UiText.StringResource(FeatureR.string.error_send_unknown_host),
                WolSendFailureReason.SendFailed(null) to
                    UiText.StringResource(FeatureR.string.error_send_failed),
                WolSendFailureReason.SendFailed("   ") to
                    UiText.StringResource(FeatureR.string.error_send_failed),
                WolSendFailureReason.SendFailed("  Network is unreachable  ") to
                    UiText.StringResource(FeatureR.string.error_send_failed_with_detail, "Network is unreachable"),
            )

        cases.forEach { (reason, expectedBody) ->
            val content =
                ScheduledWolNotificationFormatter.format(
                    favorite = favorite,
                    result = WolSendResult.Failure(reason),
                )

            assertFalse(content.isSuccess)
            assertEquals(
                UiText.StringResource(R.string.notification_schedule_result_failure_title, "Office PC"),
                content.title,
            )
            assertEquals(expectedBody, content.body)
        }
    }

    private fun createFavorite(alias: String): Favorite =
        Favorite(
            id = "fav-1",
            target =
                WolTarget(
                    macAddress = "AA:BB:CC:DD:EE:FF",
                    host = TargetHost.Broadcast,
                    port = 9,
                ),
            alias = alias,
            createdAtEpochMillis = 1_000L,
        )
}
