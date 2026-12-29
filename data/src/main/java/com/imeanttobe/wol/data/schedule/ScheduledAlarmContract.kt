package com.imeanttobe.wol.data.schedule

import android.content.Context
import android.content.Intent
import android.net.Uri

internal object ScheduledAlarmContract {
    const val ACTION_EXECUTE_SCHEDULED_WOL = "com.imeanttobe.wol.action.EXECUTE_SCHEDULED_WOL"
    private const val EXTRA_FAVORITE_ID = "favorite_id"
    private const val URI_SCHEME = "imtwol"
    private const val URI_AUTHORITY = "schedule"

    fun createAlarmIntent(
        context: Context,
        favoriteId: String,
    ): Intent =
        Intent(
            ACTION_EXECUTE_SCHEDULED_WOL,
            Uri
                .Builder()
                .scheme(URI_SCHEME)
                .authority(URI_AUTHORITY)
                .appendPath(favoriteId)
                .build(),
            context,
            ScheduledWolAlarmReceiver::class.java,
        ).putExtra(EXTRA_FAVORITE_ID, favoriteId)

    fun extractFavoriteId(intent: Intent?): String? =
        extractFavoriteId(
            action = intent?.action,
            favoriteIdExtra = intent?.getStringExtra(EXTRA_FAVORITE_ID),
        )

    fun extractFavoriteId(
        action: String?,
        favoriteIdExtra: String?,
    ): String? =
        if (action != ACTION_EXECUTE_SCHEDULED_WOL) {
            null
        } else {
            favoriteIdExtra?.takeIf {
                it.isNotBlank()
            }
        }
}
