package com.imeanttobe.wol.ad

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.async
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

/** 허용된 슬롯들이 프로세스에서 한 번 시작한 초기화 결과를 공유한다. */
internal class AdMobInitializer(
    scope: CoroutineScope,
    initialize: (() -> Unit) -> Unit,
) {
    private val ready: Deferred<Boolean> by lazy {
        scope.async {
            // SDK 초기화 예외는 호출 슬롯 크래시 대신 광고 비활성(fail-closed)으로 처리한다.
            @Suppress("TooGenericExceptionCaught")
            try {
                suspendCancellableCoroutine { continuation ->
                    initialize {
                        if (continuation.isActive) {
                            continuation.resume(Unit)
                        }
                    }
                }
                true
            } catch (cancellationException: CancellationException) {
                throw cancellationException
            } catch (_: Exception) {
                false
            }
        }
    }

    suspend fun awaitReady(): Boolean = ready.await()
}
