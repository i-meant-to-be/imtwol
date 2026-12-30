package com.imeanttobe.wol.notification

import com.imeanttobe.wol.R
import com.imeanttobe.wol.domain.model.AppLanguage
import com.imeanttobe.wol.domain.model.Favorite
import com.imeanttobe.wol.domain.model.TargetHost
import com.imeanttobe.wol.domain.model.WolSendFailureReason
import com.imeanttobe.wol.domain.model.WolSendResult
import com.imeanttobe.wol.domain.model.WolTarget
import com.imeanttobe.wol.domain.repository.AppLanguageRepository
import com.imeanttobe.wol.feature.common.UiText
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import com.imeanttobe.wol.feature.R as FeatureR

class AndroidScheduleNotificationGatewayTest {
    @Test
    fun notifyExecutionResultSyncsLanguageEnsuresChannelAndPostsNotification() =
        runTest {
            val events = mutableListOf<String>()
            val languageRepo = FakeAppLanguageRepository(AppLanguage.KOREAN, events)
            val platformGateway = FakeNotificationPlatformGateway(canPost = true, events = events)
            val gateway = AndroidScheduleNotificationGateway(languageRepo, platformGateway)
            val favorite = createFavorite(id = "fav-1", alias = "Home desktop")

            gateway.notifyExecutionResult(favorite, WolSendResult.Success)

            assertEquals(
                listOf("syncAppLanguage", "ensureChannel:KOREAN", "canPostNotifications", "notify:scheduled_wol:fav-1"),
                events,
            )
            assertEquals(1, platformGateway.postedNotifications.size)
            val posted = platformGateway.postedNotifications.single()
            assertEquals(ScheduledWolNotificationContract.notificationTag("fav-1"), posted.tag)
            assertEquals(ScheduledWolNotificationContract.NOTIFICATION_ID, posted.id)
            assertEquals(AppLanguage.KOREAN, posted.appLanguage)
            assertEquals(
                UiText.StringResource(R.string.notification_schedule_result_success_title, "Home desktop"),
                posted.content.title,
            )
            assertEquals(
                UiText.StringResource(FeatureR.string.wol_send_success),
                posted.content.body,
            )
        }

    @Test
    fun notifyExecutionResultEnsuresChannelAndSkipsPostingWhenPermissionIsDenied() =
        runTest {
            val events = mutableListOf<String>()
            val languageRepo = FakeAppLanguageRepository(AppLanguage.ENGLISH, events)
            val platformGateway = FakeNotificationPlatformGateway(canPost = false, events = events)
            val gateway = AndroidScheduleNotificationGateway(languageRepo, platformGateway)

            gateway.notifyExecutionResult(createFavorite(id = "fav-1", alias = "Lab PC"), WolSendResult.Success)

            assertEquals(
                listOf("syncAppLanguage", "ensureChannel:ENGLISH", "canPostNotifications"),
                events,
            )
            assertTrue(platformGateway.postedNotifications.isEmpty())
        }

    @Test
    fun notifyExecutionResultPostsFailureTitleAndReasonBody() =
        runTest {
            val events = mutableListOf<String>()
            val languageRepo = FakeAppLanguageRepository(AppLanguage.ENGLISH, events)
            val platformGateway = FakeNotificationPlatformGateway(canPost = true, events = events)
            val gateway = AndroidScheduleNotificationGateway(languageRepo, platformGateway)
            val favorite = createFavorite(id = "fav-1", alias = "Office PC")

            gateway.notifyExecutionResult(
                favorite,
                WolSendResult.Failure(WolSendFailureReason.LocalNetworkUnavailable),
            )

            val posted = platformGateway.postedNotifications.single()
            assertEquals(
                UiText.StringResource(R.string.notification_schedule_result_failure_title, "Office PC"),
                posted.content.title,
            )
            assertEquals(
                UiText.StringResource(FeatureR.string.error_send_local_network_unavailable),
                posted.content.body,
            )
        }

    @Test
    fun notifyExecutionResultUsesDistinctTagsForDifferentFavorites() =
        runTest {
            val events = mutableListOf<String>()
            val languageRepo = FakeAppLanguageRepository(AppLanguage.SYSTEM, events)
            val platformGateway = FakeNotificationPlatformGateway(canPost = true, events = events)
            val gateway = AndroidScheduleNotificationGateway(languageRepo, platformGateway)

            gateway.notifyExecutionResult(createFavorite(id = "fav-1", alias = "PC 1"), WolSendResult.Success)
            gateway.notifyExecutionResult(createFavorite(id = "fav-2", alias = "PC 2"), WolSendResult.Success)

            assertEquals(2, platformGateway.postedNotifications.size)
            val (first, second) = platformGateway.postedNotifications
            assertNotEquals(first.tag, second.tag)
            assertEquals(first.id, second.id)
        }

    private fun createFavorite(
        id: String,
        alias: String,
    ): Favorite =
        Favorite(
            id = id,
            target =
                WolTarget(
                    macAddress = "AA:BB:CC:DD:EE:FF",
                    host = TargetHost.Broadcast,
                    port = 9,
                ),
            alias = alias,
            createdAtEpochMillis = 1_000L,
        )

    private data class PostedNotification(
        val tag: String,
        val id: Int,
        val content: ScheduledWolNotificationContent,
        val appLanguage: AppLanguage,
    )

    private class FakeAppLanguageRepository(
        initialLanguage: AppLanguage,
        private val events: MutableList<String>,
    ) : AppLanguageRepository {
        private val _appLanguage = MutableStateFlow(initialLanguage)
        override val appLanguage: StateFlow<AppLanguage> = _appLanguage.asStateFlow()

        override suspend fun updateAppLanguage(language: AppLanguage) {
            _appLanguage.value = language
        }

        override fun syncAppLanguage() {
            events.add("syncAppLanguage")
        }
    }

    private class FakeNotificationPlatformGateway(
        private val canPost: Boolean,
        private val events: MutableList<String>,
    ) : ScheduledWolNotificationPlatformGateway {
        val postedNotifications = mutableListOf<PostedNotification>()

        override fun ensureChannel(appLanguage: AppLanguage) {
            events.add("ensureChannel:$appLanguage")
        }

        override fun canPostNotifications(): Boolean {
            events.add("canPostNotifications")
            return canPost
        }

        override fun notify(
            tag: String,
            id: Int,
            content: ScheduledWolNotificationContent,
            appLanguage: AppLanguage,
        ) {
            events.add("notify:$tag")
            postedNotifications.add(PostedNotification(tag, id, content, appLanguage))
        }
    }
}
