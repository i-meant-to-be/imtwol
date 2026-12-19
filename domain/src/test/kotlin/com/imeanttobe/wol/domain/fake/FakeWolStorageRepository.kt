package com.imeanttobe.wol.domain.fake

import com.imeanttobe.wol.domain.model.AppSnapshot
import com.imeanttobe.wol.domain.model.SnapshotMutation
import com.imeanttobe.wol.domain.model.StorageMode
import com.imeanttobe.wol.domain.model.StorageReadResult
import com.imeanttobe.wol.domain.model.StorageWriteError
import com.imeanttobe.wol.domain.model.StorageWriteResult
import com.imeanttobe.wol.domain.repository.WolStorageRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

internal class FakeWolStorageRepository(
    initialSnapshot: AppSnapshot = AppSnapshot(),
    initialMode: StorageMode = StorageMode.PERSISTENT,
) : WolStorageRepository {
    private val persistentSnapshot = MutableStateFlow(initialSnapshot)
    private val _storageMode = MutableStateFlow(initialMode)
    private val _appSnapshot =
        MutableStateFlow(
            if (initialMode == StorageMode.TEMPORARY) AppSnapshot() else initialSnapshot,
        )

    override val storageMode: StateFlow<StorageMode> = _storageMode.asStateFlow()
    override val appSnapshot: Flow<AppSnapshot> = _appSnapshot.asStateFlow()

    val currentPersistentSnapshot: AppSnapshot
        get() = persistentSnapshot.value

    val currentActiveSnapshot: AppSnapshot
        get() = _appSnapshot.value

    var readHandler: (suspend (attempt: Int) -> StorageReadResult)? = null

    var readCount: Int = 0
        private set

    var updateCount: Int = 0
        private set

    var resetCount: Int = 0
        private set

    var enterTemporaryCount: Int = 0
        private set

    var nextWriteFailure: StorageWriteError? = null
    var nextResetFailure: StorageWriteError? = null

    override suspend fun readSnapshot(): StorageReadResult {
        readCount += 1
        val result =
            readHandler?.invoke(readCount)
                ?: StorageReadResult.Success(persistentSnapshot.value)
        if (result is StorageReadResult.Success && _storageMode.value == StorageMode.PERSISTENT) {
            _appSnapshot.value = result.snapshot
        }
        return result
    }

    override suspend fun resetStorage(): StorageWriteResult<AppSnapshot> {
        resetCount += 1
        nextResetFailure?.let { return StorageWriteResult.Failure(it) }

        val default = AppSnapshot()
        persistentSnapshot.value = default
        _storageMode.value = StorageMode.PERSISTENT
        _appSnapshot.value = default
        return StorageWriteResult.Success(default)
    }

    override suspend fun enterTemporaryMode(): AppSnapshot {
        enterTemporaryCount += 1
        _storageMode.value = StorageMode.TEMPORARY
        val temporary = AppSnapshot()
        _appSnapshot.value = temporary
        return temporary
    }

    override suspend fun <T> updateSnapshot(transform: (AppSnapshot) -> SnapshotMutation<T>): StorageWriteResult<T> {
        updateCount += 1
        if (_storageMode.value == StorageMode.TEMPORARY) {
            return StorageWriteResult.Failure(StorageWriteError.BlockedInTemporaryMode)
        }
        nextWriteFailure?.let { return StorageWriteResult.Failure(it) }

        return when (val mutation = transform(persistentSnapshot.value)) {
            is SnapshotMutation.Commit -> {
                persistentSnapshot.value = mutation.newSnapshot
                _appSnapshot.value = mutation.newSnapshot
                StorageWriteResult.Success(mutation.result)
            }

            is SnapshotMutation.Abort -> {
                StorageWriteResult.Failure(mutation.error)
            }
        }
    }
}
