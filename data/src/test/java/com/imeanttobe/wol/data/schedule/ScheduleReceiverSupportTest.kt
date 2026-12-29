package com.imeanttobe.wol.data.schedule

import android.content.Intent
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ScheduleReceiverSupportTest {
    @Test
    fun asyncRunnerCallsOnFinishAfterSuccessfulExecution() =
        runTest {
            val dispatcher = StandardTestDispatcher(testScheduler)
            var executed = false
            var finishCount = 0
            var capturedError: Throwable? = null

            val job =
                BroadcastReceiverAsyncRunner.launch(
                    dispatcher = dispatcher,
                    timeoutMillis = 1_000L,
                    onFinish = { finishCount += 1 },
                    onError = { capturedError = it },
                ) {
                    delay(100L)
                    executed = true
                }

            advanceUntilIdle()
            job.join()

            assertTrue(executed)
            assertNull(capturedError)
            assertEquals(1, finishCount)
        }

    @Test
    fun asyncRunnerCapturesExceptionAndStillCallsOnFinish() =
        runTest {
            val dispatcher = StandardTestDispatcher(testScheduler)
            var finishCount = 0
            var capturedError: Throwable? = null

            val job =
                BroadcastReceiverAsyncRunner.launch(
                    dispatcher = dispatcher,
                    timeoutMillis = 1_000L,
                    onFinish = { finishCount += 1 },
                    onError = { capturedError = it },
                ) {
                    error("Simulated broadcast failure")
                }

            advanceUntilIdle()
            job.join()

            assertTrue(capturedError is IllegalStateException)
            assertEquals(1, finishCount)
        }

    @Test
    fun asyncRunnerCancelsSlowWorkAtTimeoutAndStillCallsOnFinish() =
        runTest {
            val dispatcher = StandardTestDispatcher(testScheduler)
            var completedAfterDelay = false
            var finishCount = 0
            var capturedError: Throwable? = null

            val job =
                BroadcastReceiverAsyncRunner.launch(
                    dispatcher = dispatcher,
                    timeoutMillis = 1_000L,
                    onFinish = { finishCount += 1 },
                    onError = { capturedError = it },
                ) {
                    delay(5_000L)
                    completedAfterDelay = true
                }

            advanceUntilIdle()
            job.join()

            assertFalse(completedAfterDelay)
            assertNull(capturedError)
            assertEquals(1, finishCount)
        }

    @Test
    fun asyncRunnerDoesNotReportDirectCancellationAsErrorAndCallsOnFinish() =
        runTest {
            val dispatcher = StandardTestDispatcher(testScheduler)
            var finishCount = 0
            var capturedError: Throwable? = null

            val job =
                BroadcastReceiverAsyncRunner.launch(
                    dispatcher = dispatcher,
                    timeoutMillis = 1_000L,
                    onFinish = { finishCount += 1 },
                    onError = { capturedError = it },
                ) {
                    throw CancellationException("Direct cancellation")
                }

            advanceUntilIdle()
            job.join()

            assertNull(capturedError)
            assertEquals(1, finishCount)
        }

    @Test
    fun extractFavoriteIdAcceptsValidActionAndNonBlankIdOnly() {
        assertEquals(
            "fav-123",
            ScheduledAlarmContract.extractFavoriteId(
                action = ScheduledAlarmContract.ACTION_EXECUTE_SCHEDULED_WOL,
                favoriteIdExtra = "fav-123",
            ),
        )
        assertNull(
            ScheduledAlarmContract.extractFavoriteId(
                action = "com.example.OTHER_ACTION",
                favoriteIdExtra = "fav-123",
            ),
        )
        assertNull(
            ScheduledAlarmContract.extractFavoriteId(
                action = null,
                favoriteIdExtra = "fav-123",
            ),
        )
        assertNull(
            ScheduledAlarmContract.extractFavoriteId(
                action = ScheduledAlarmContract.ACTION_EXECUTE_SCHEDULED_WOL,
                favoriteIdExtra = "   ",
            ),
        )
        assertNull(
            ScheduledAlarmContract.extractFavoriteId(
                action = ScheduledAlarmContract.ACTION_EXECUTE_SCHEDULED_WOL,
                favoriteIdExtra = null,
            ),
        )
    }

    @Test
    fun isSupportedResyncActionMatchesAllFiveConfiguredActionsOnly() {
        val supportedActions =
            listOf(
                Intent.ACTION_BOOT_COMPLETED,
                Intent.ACTION_TIME_CHANGED,
                Intent.ACTION_TIMEZONE_CHANGED,
                Intent.ACTION_MY_PACKAGE_REPLACED,
                ScheduleResyncReceiver.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED,
            )

        for (action in supportedActions) {
            assertTrue("Expected supported action: $action", ScheduleResyncReceiver.isSupportedResyncAction(action))
        }

        assertFalse(ScheduleResyncReceiver.isSupportedResyncAction(null))
        assertFalse(ScheduleResyncReceiver.isSupportedResyncAction(""))
        assertFalse(ScheduleResyncReceiver.isSupportedResyncAction("android.intent.action.AIRPLANE_MODE"))
    }
}
