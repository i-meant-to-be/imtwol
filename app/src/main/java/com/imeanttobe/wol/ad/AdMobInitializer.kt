package com.imeanttobe.wol.ad

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.async
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

/** 허용된 슬롯들이 프로세스에서 한 번 시작한 초기화 결과를 공유한다. */
internal class AdMobInitializer(
    scope: CoroutineScope,
    initialize: (() -> Unit) -> Unit,
) {
    private val ready by lazy {
        scope.async {
            suspendCancellableCoroutine { continuation ->
                initialize { continuation.resume(Unit) }
            }
        }
    }

    suspend fun awaitReady() = ready.await()
}
