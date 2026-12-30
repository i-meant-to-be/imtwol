package com.imeanttobe.wol.notification

import android.content.Context
import android.content.Intent
import com.imeanttobe.wol.MainActivity

object ScheduledWolNotificationContract {
    const val NOTIFICATION_ID = 1001
    const val REQUEST_CODE_OPEN_RECENT_HISTORY = 2001
    const val ACTION_OPEN_RECENT_HISTORY = "com.imeanttobe.wol.action.OPEN_RECENT_HISTORY"
    const val EXTRA_OPEN_RECENT_HISTORY = "com.imeanttobe.wol.extra.OPEN_RECENT_HISTORY"
    private const val TAG_PREFIX = "scheduled_wol:"

    fun notificationTag(favoriteId: String): String = "$TAG_PREFIX$favoriteId"

    fun createOpenRecentHistoryIntent(context: Context): Intent =
        Intent(
            context,
            MainActivity::class.java,
        ).apply {
            action = ACTION_OPEN_RECENT_HISTORY
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_OPEN_RECENT_HISTORY, true)
        }

    fun shouldOpenRecentHistory(intent: Intent?): Boolean {
        if (intent == null) {
            return false
        }
        return shouldOpenRecentHistory(
            action = intent.action,
            hasOpenExtra = intent.getBooleanExtra(EXTRA_OPEN_RECENT_HISTORY, false),
            flags = intent.flags,
        )
    }

    internal fun shouldOpenRecentHistory(
        action: String?,
        hasOpenExtra: Boolean,
        flags: Int,
    ): Boolean {
        if ((flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY) != 0) {
            return false
        }
        return action == ACTION_OPEN_RECENT_HISTORY || hasOpenExtra
    }
}
