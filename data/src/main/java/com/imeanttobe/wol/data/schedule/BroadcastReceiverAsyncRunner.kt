package com.imeanttobe.wol.data.schedule

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.cancellation.CancellationException
import kotlin.time.DurationUnit
import kotlin.time.toDuration

internal object BroadcastReceiverAsyncRunner {
    const val DEFAULT_TIMEOUT_MILLIS = 6_000L

    @Suppress("TooGenericExceptionCaught")
    fun launch(
        dispatcher: CoroutineDispatcher = Dispatchers.IO,
        timeoutMillis: Long = DEFAULT_TIMEOUT_MILLIS,
        onFinish: () -> Unit,
        onError: (Throwable) -> Unit = {},
        block: suspend () -> Unit,
    ): Job =
        CoroutineScope(SupervisorJob() + dispatcher).launch {
            try {
                withTimeoutOrNull(timeout = timeoutMillis.toDuration(DurationUnit.MILLISECONDS)) {
                    block()
                }
            } catch (cancellationException: CancellationException) {
                throw cancellationException
            } catch (exception: Exception) {
                onError(exception)
            } finally {
                onFinish()
            }
        }
}
