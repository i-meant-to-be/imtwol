package com.imeanttobe.wol.data.schedule

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.imeanttobe.wol.domain.usecase.ExecuteScheduledWakeOnLanUseCase
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class ScheduledWolAlarmReceiver : BroadcastReceiver() {
    @Inject lateinit var executeScheduledWakeOnLanUseCase: ExecuteScheduledWakeOnLanUseCase

    override fun onReceive(
        context: Context?,
        intent: Intent?,
    ) {
        val favoriteId = ScheduledAlarmContract.extractFavoriteId(intent) ?: return
        val pendingResult = goAsync() ?: return

        BroadcastReceiverAsyncRunner.launch(
            onFinish = pendingResult::finish,
            onError = {
                Log.w(
                    LOG_TAG,
                    "Failed to execute scheduled WoL for favoriteId=$favoriteId.",
                    it,
                )
            },
        ) {
            executeScheduledWakeOnLanUseCase(favoriteId = favoriteId)
        }
    }

    private companion object {
        const val LOG_TAG = "ImtwolScheduleAlarm"
    }
}
