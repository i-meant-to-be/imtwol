package com.imeanttobe.wol.notification

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import androidx.core.app.NotificationManagerCompat
import com.imeanttobe.wol.R

object ScheduledWolNotificationChannel {
    const val CHANNEL_ID = "wol_schedule_result"

    fun ensureRegistered(
        context: Context,
        localizedContext: Context = context,
    ) {
        val channelName = localizedContext.getString(R.string.notification_channel_schedule_result_name)
        val channelDescription = localizedContext.getString(R.string.notification_channel_schedule_result_description)

        val channel =
            NotificationChannel(
                CHANNEL_ID,
                channelName,
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply {
                description = channelDescription
            }

        NotificationManagerCompat
            .from(context)
            .createNotificationChannel(channel)
    }
}
