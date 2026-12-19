package com.imeanttobe.wol.domain.usecase

import com.imeanttobe.wol.domain.model.StorageLoadResult
import com.imeanttobe.wol.domain.model.StorageReadResult
import com.imeanttobe.wol.domain.model.TemporaryFallbackReason
import com.imeanttobe.wol.domain.repository.WolStorageRepository
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeout
import javax.inject.Inject

class PreloadAppSnapshotUseCase internal constructor(
    private val storageRepository: WolStorageRepository,
    private val timeoutMillis: Long,
    private val retryDelayMillis: Long,
) {
    @Inject
    constructor(
        storageRepository: WolStorageRepository,
    ) : this(
        storageRepository = storageRepository,
        timeoutMillis = DEFAULT_TIMEOUT_MILLIS,
        retryDelayMillis = DEFAULT_RETRY_DELAY_MILLIS,
    )

    suspend operator fun invoke(): StorageLoadResult {
        val loadResult =
            try {
                withTimeout(timeoutMillis) {
                    storageRepository.readSnapshot().toTerminalLoadResultOrNull()
                        ?: run {
                            delay(retryDelayMillis)
                            storageRepository.readSnapshot().toTerminalLoadResultOrNull()
                        }
                }
            } catch (_: TimeoutCancellationException) {
                return StorageLoadResult.TemporaryFallback(
                    snapshot = storageRepository.enterTemporaryMode(),
                    reason = TemporaryFallbackReason.TIMEOUT,
                )
            }

        return loadResult ?: StorageLoadResult.TemporaryFallback(
            snapshot = storageRepository.enterTemporaryMode(),
            reason = TemporaryFallbackReason.READ_FAILED,
        )
    }

    private fun StorageReadResult.toTerminalLoadResultOrNull(): StorageLoadResult? =
        when (this) {
            is StorageReadResult.Success -> StorageLoadResult.Loaded(snapshot)
            is StorageReadResult.Corrupted -> StorageLoadResult.Corrupted(causeMessage)
            is StorageReadResult.IoFailure -> null
        }

    companion object {
        const val DEFAULT_TIMEOUT_MILLIS = 3_000L
        const val DEFAULT_RETRY_DELAY_MILLIS = 150L
    }
}
