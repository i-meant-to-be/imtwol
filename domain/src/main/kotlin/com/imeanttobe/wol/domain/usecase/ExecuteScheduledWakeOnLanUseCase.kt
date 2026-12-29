package com.imeanttobe.wol.domain.usecase

import com.imeanttobe.wol.domain.model.Favorite
import com.imeanttobe.wol.domain.model.ScheduledWolExecutionResult
import com.imeanttobe.wol.domain.model.ScheduledWolSkipReason
import com.imeanttobe.wol.domain.model.StorageReadResult
import com.imeanttobe.wol.domain.model.WolSendFailureReason
import com.imeanttobe.wol.domain.model.WolSendResult
import com.imeanttobe.wol.domain.repository.FavoriteScheduleScheduler
import com.imeanttobe.wol.domain.repository.ScheduleNotificationGateway
import com.imeanttobe.wol.domain.repository.WolStorageRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import javax.inject.Inject

class ExecuteScheduledWakeOnLanUseCase
    @Inject
    constructor(
        private val storageRepository: WolStorageRepository,
        private val sendWakeOnLanUseCase: SendWakeOnLanUseCase,
        private val scheduleScheduler: FavoriteScheduleScheduler,
        private val notificationGateway: ScheduleNotificationGateway,
    ) {
        suspend operator fun invoke(favoriteId: String): ScheduledWolExecutionResult {
            val snapshot =
                when (val readResult = storageRepository.readSnapshot()) {
                    is StorageReadResult.Success -> {
                        readResult.snapshot
                    }

                    is StorageReadResult.Corrupted -> {
                        scheduleScheduler.cancel(favoriteId)
                        return ScheduledWolExecutionResult.Skipped(ScheduledWolSkipReason.STORAGE_UNAVAILABLE)
                    }

                    is StorageReadResult.IoFailure -> {
                        // Preserve the alarm across transient I/O errors so recurring schedules aren't silently lost.
                        return ScheduledWolExecutionResult.Skipped(ScheduledWolSkipReason.STORAGE_UNAVAILABLE)
                    }
                }

            val favorite = snapshot.favorites.firstOrNull { it.id == favoriteId }
            if (favorite == null) {
                scheduleScheduler.cancel(favoriteId)
                return ScheduledWolExecutionResult.Skipped(ScheduledWolSkipReason.FAVORITE_NOT_FOUND)
            }
            if (favorite.schedule?.enabled != true) {
                scheduleScheduler.cancel(favoriteId)
                return ScheduledWolExecutionResult.Skipped(ScheduledWolSkipReason.SCHEDULE_DISABLED)
            }

            val sendResult =
                try {
                    executeSendSafely(favorite).also { result ->
                        notifySafely(favorite, result)
                    }
                } finally {
                    // Ensure the next occurrence is rescheduled even if execution is cancelled (e.g. receiver timeout).
                    withContext(NonCancellable) {
                        if (scheduleScheduler.canScheduleExactAlarms()) {
                            scheduleScheduler.schedule(favorite)
                        }
                    }
                }

            return ScheduledWolExecutionResult.Executed(
                favorite = favorite,
                sendResult = sendResult,
            )
        }

        // Non-cancellation send failures must still notify the user and reschedule the next occurrence.
        @Suppress("TooGenericExceptionCaught")
        private suspend fun executeSendSafely(favorite: Favorite): WolSendResult =
            try {
                when (val result = sendWakeOnLanUseCase(target = favorite.target, alias = favorite.alias)) {
                    is SendWakeOnLanResult.Sent -> {
                        WolSendResult.Success
                    }

                    is SendWakeOnLanResult.SendFailed -> {
                        WolSendResult.Failure(result.reason)
                    }

                    is SendWakeOnLanResult.ValidationFailed -> {
                        WolSendResult.Failure(
                            WolSendFailureReason.InvalidAddress,
                        )
                    }
                }
            } catch (cancellationException: CancellationException) {
                throw cancellationException
            } catch (exception: Exception) {
                WolSendResult.Failure(WolSendFailureReason.SendFailed(exception.message))
            }

        // Notification failures must not prevent rescheduling the next occurrence.
        @Suppress("TooGenericExceptionCaught")
        private suspend fun notifySafely(
            favorite: Favorite,
            sendResult: WolSendResult,
        ) {
            try {
                notificationGateway.notifyExecutionResult(favorite, sendResult)
            } catch (cancellationException: CancellationException) {
                throw cancellationException
            } catch (_: Exception) {
                // Intentionally ignored so the next occurrence alarm is still rescheduled.
            }
        }
    }
