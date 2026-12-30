package com.imeanttobe.wol.notification

import android.Manifest
import android.app.PendingIntent
import android.content.Context
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.imeanttobe.wol.R
import com.imeanttobe.wol.domain.model.AppLanguage
import com.imeanttobe.wol.feature.common.asString
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

interface ScheduledWolNotificationPlatformGateway {
    fun ensureChannel(appLanguage: AppLanguage)

    fun canPostNotifications(): Boolean

    fun notify(
        tag: String,
        id: Int,
        content: ScheduledWolNotificationContent,
        appLanguage: AppLanguage,
    )
}

@Singleton
class AndroidScheduledWolNotificationPlatformGateway
    @Inject
    constructor(
        @param:ApplicationContext private val context: Context,
    ) : ScheduledWolNotificationPlatformGateway {
        override fun ensureChannel(appLanguage: AppLanguage) {
            ScheduledWolNotificationChannel.ensureRegistered(
                context = context,
                localizedContext = localizedContext(appLanguage),
            )
        }

        override fun canPostNotifications(): Boolean {
            val hasRuntimePermission =
                Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                    ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                    PackageManager.PERMISSION_GRANTED

            return hasRuntimePermission && NotificationManagerCompat.from(context).areNotificationsEnabled()
        }

        override fun notify(
            tag: String,
            id: Int,
            content: ScheduledWolNotificationContent,
            appLanguage: AppLanguage,
        ) {
            if (!canPostNotifications()) return

            val localized = localizedContext(appLanguage)
            val title = content.title.asString(localized)
            val body = content.body.asString(localized)
            val contentIntent =
                PendingIntent.getActivity(
                    context,
                    ScheduledWolNotificationContract.REQUEST_CODE_OPEN_RECENT_HISTORY,
                    ScheduledWolNotificationContract.createOpenRecentHistoryIntent(context),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                )
            val notification =
                NotificationCompat
                    .Builder(
                        context,
                        ScheduledWolNotificationChannel.CHANNEL_ID,
                    ).setContentTitle(title)
                    .setContentText(body)
                    .setStyle(NotificationCompat.BigTextStyle().bigText(body))
                    .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                    .setCategory(NotificationCompat.CATEGORY_STATUS)
                    .setSmallIcon(R.drawable.ic_notification_wol)
                    .setAutoCancel(true)
                    .setContentIntent(contentIntent)
                    .build()

            try {
                NotificationManagerCompat.from(context).notify(
                    tag,
                    id,
                    notification,
                )
            } catch (_: SecurityException) {
                // 알림 발행 직전 권한이 철회된 경우에도 예약 실행 자체는 중단하지 않음.
            }
        }

        private fun localizedContext(appLanguage: AppLanguage): Context {
            val locale =
                when (appLanguage) {
                    AppLanguage.SYSTEM -> return context
                    AppLanguage.ENGLISH -> Locale.forLanguageTag("en")
                    AppLanguage.KOREAN -> Locale.forLanguageTag("ko")
                }
            val config =
                Configuration(context.resources.configuration).apply {
                    setLocale(locale)
                }
            return context.createConfigurationContext(config)
        }
    }
