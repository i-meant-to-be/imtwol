package com.imeanttobe.wol.domain.model

sealed interface StorageReadResult {
    data class Success(
        val snapshot: AppSnapshot,
    ) : StorageReadResult

    data class Corrupted(
        val causeMessage: String? = null,
    ) : StorageReadResult

    data class IoFailure(
        val causeMessage: String? = null,
    ) : StorageReadResult
}

enum class TemporaryFallbackReason {
    TIMEOUT,
    READ_FAILED,
}

sealed interface StorageLoadResult {
    data class Loaded(
        val snapshot: AppSnapshot,
    ) : StorageLoadResult

    data class TemporaryFallback(
        val snapshot: AppSnapshot,
        val reason: TemporaryFallbackReason,
    ) : StorageLoadResult

    data class Corrupted(
        val causeMessage: String? = null,
    ) : StorageLoadResult
}

sealed interface StorageWriteError {
    data object FavoriteLimitExceeded : StorageWriteError

    data object DuplicateFavoriteTarget : StorageWriteError

    data object FavoriteNotFound : StorageWriteError

    data object BlockedInTemporaryMode : StorageWriteError

    data class StorageIoFailure(
        val causeMessage: String? = null,
    ) : StorageWriteError
}

sealed interface StorageWriteResult<out T> {
    data class Success<out T>(
        val value: T,
    ) : StorageWriteResult<T>

    data class Failure(
        val error: StorageWriteError,
    ) : StorageWriteResult<Nothing>
}

sealed interface SnapshotMutation<out T> {
    data class Commit<out T>(
        val newSnapshot: AppSnapshot,
        val result: T,
    ) : SnapshotMutation<T>

    data class Abort(
        val error: StorageWriteError,
    ) : SnapshotMutation<Nothing>
}
