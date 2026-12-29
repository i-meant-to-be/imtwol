package com.imeanttobe.wol.data.schedule

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.imeanttobe.wol.domain.usecase.SyncFavoriteSchedulesUseCase
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class ScheduleResyncReceiver : BroadcastReceiver() {
    @Inject lateinit var syncFavoriteSchedulesUseCase: SyncFavoriteSchedulesUseCase

    override fun onReceive(
        context: Context?,
        intent: Intent?,
    ) {
        if (!isSupportedResyncAction(intent?.action)) return
        val pendingResult = goAsync() ?: return

        BroadcastReceiverAsyncRunner.launch(
            onFinish = pendingResult::finish,
            onError = {
                Log.w(
                    LOG_TAG,
                    "Failed to re-sync scheduled WoL for action=${intent?.action}.",
                    it,
                )
            },
        ) {
            syncFavoriteSchedulesUseCase()
        }
    }

    internal companion object {
        const val ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED =
            "android.app.action.SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED"
        private const val LOG_TAG = "ImtwolScheduleResync"
        private val SUPPORTED_ACTIONS =
            setOf(
                Intent.ACTION_BOOT_COMPLETED,
                Intent.ACTION_TIME_CHANGED,
                Intent.ACTION_TIMEZONE_CHANGED,
                Intent.ACTION_MY_PACKAGE_REPLACED,
                ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED,
            )

        fun isSupportedResyncAction(action: String?): Boolean = action != null && SUPPORTED_ACTIONS.contains(action)
    }
}
