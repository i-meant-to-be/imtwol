package com.imeanttobe.wol.notification

import com.imeanttobe.wol.domain.model.Favorite
import com.imeanttobe.wol.domain.model.WolSendResult
import com.imeanttobe.wol.domain.repository.AppLanguageRepository
import com.imeanttobe.wol.domain.repository.ScheduleNotificationGateway
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AndroidScheduleNotificationGateway
    @Inject
    constructor(
        private val appLanguageRepository: AppLanguageRepository,
        private val platformGateway: ScheduledWolNotificationPlatformGateway,
    ) : ScheduleNotificationGateway {
        override suspend fun notifyExecutionResult(
            favorite: Favorite,
            result: WolSendResult,
        ) {
            appLanguageRepository.syncAppLanguage()

            val appLanguage = appLanguageRepository.appLanguage.value
            platformGateway.ensureChannel(appLanguage)

            if (!platformGateway.canPostNotifications()) return

            val content =
                ScheduledWolNotificationFormatter.format(
                    favorite = favorite,
                    result = result,
                )

            platformGateway.notify(
                tag = ScheduledWolNotificationContract.notificationTag(favoriteId = favorite.id),
                id = ScheduledWolNotificationContract.NOTIFICATION_ID,
                content = content,
                appLanguage = appLanguage,
            )
        }
    }
