package com.imeanttobe.wol.data.schedule

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.os.Build
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

interface ScheduledAlarmPlatformGateway {
    fun canScheduleExactAlarms(): Boolean

    fun setExactAllowWhileIdle(
        favoriteId: String,
        triggerAtEpochMillis: Long,
    ): Boolean

    fun cancel(favoriteId: String)

    fun cancelAllNative(): Boolean
}

@Singleton
class AndroidAlarmManagerGateway
    @Inject
    constructor(
        @param:ApplicationContext private val context: Context,
    ) : ScheduledAlarmPlatformGateway {
        private val alarmManager: AlarmManager? = context.getSystemService(AlarmManager::class.java)

        override fun canScheduleExactAlarms(): Boolean =
            Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarmManager?.canScheduleExactAlarms() == true

        override fun setExactAllowWhileIdle(
            favoriteId: String,
            triggerAtEpochMillis: Long,
        ): Boolean =
            if (alarmManager == null) {
                false
            } else {
                val pendingIntent =
                    PendingIntent.getBroadcast(
                        context,
                        0,
                        ScheduledAlarmContract.createAlarmIntent(
                            context,
                            favoriteId,
                        ),
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                    )

                try {
                    alarmManager.setExactAndAllowWhileIdle(
                        AlarmManager.RTC_WAKEUP,
                        triggerAtEpochMillis,
                        pendingIntent,
                    )

                    true
                } catch (_: SecurityException) {
                    pendingIntent.cancel()
                    false
                }
            }

        override fun cancel(favoriteId: String) {
            val pendingIntent =
                PendingIntent.getBroadcast(
                    context,
                    0,
                    ScheduledAlarmContract.createAlarmIntent(
                        context,
                        favoriteId,
                    ),
                    PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
                ) ?: return

            alarmManager?.cancel(pendingIntent)
            pendingIntent.cancel()
        }

        override fun cancelAllNative(): Boolean {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                return false
            }

            val manager = alarmManager ?: return false
            manager.cancelAll()
            return true
        }
    }
