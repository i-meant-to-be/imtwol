package com.imeanttobe.wol.data.repository

import androidx.datastore.core.CorruptionException
import com.imeanttobe.wol.data.local.LocalWolSnapshot
import com.imeanttobe.wol.data.local.WolSnapshotLocalDataSource
import com.imeanttobe.wol.domain.model.AppSnapshot
import com.imeanttobe.wol.domain.model.SnapshotMutation
import com.imeanttobe.wol.domain.model.StorageMode
import com.imeanttobe.wol.domain.model.StorageReadResult
import com.imeanttobe.wol.domain.model.StorageWriteError
import com.imeanttobe.wol.domain.model.StorageWriteResult
import com.imeanttobe.wol.domain.repository.WolStorageRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.IOException
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference
import javax.inject.Inject
import javax.inject.Singleton

private typealias SnapshotTransform<T> = (AppSnapshot) -> SnapshotMutation<T>

@Singleton
class WolStorageRepositoryImpl internal constructor(
    private val localDataSource: WolSnapshotLocalDataSource,
    private val snapshotDataProvider: () -> Flow<LocalWolSnapshot>,
) : WolStorageRepository {
    @Inject
    constructor(
        localDataSource: WolSnapshotLocalDataSource,
    ) : this(
        localDataSource = localDataSource,
        snapshotDataProvider = { localDataSource.data },
    )

    private val storageMutex = Mutex()
    private val _storageMode = MutableStateFlow(StorageMode.PERSISTENT)
    private val persistentReloadTrigger = MutableStateFlow(0)
    private val persistentReadFailed = AtomicBoolean(false)
    private val lastKnownPersistentSnapshot = AtomicReference<AppSnapshot?>(null)

    override val storageMode: StateFlow<StorageMode> = _storageMode.asStateFlow()

    @OptIn(ExperimentalCoroutinesApi::class)
    override val appSnapshot: Flow<AppSnapshot> =
        combine(
            _storageMode,
            persistentReloadTrigger,
        ) { mode, _ ->
            mode
        }.flatMapLatest { mode ->
            when (mode) {
                StorageMode.TEMPORARY -> {
                    flowOf(AppSnapshot())
                }

                StorageMode.PERSISTENT -> {
                    snapshotDataProvider()
                        .map { local ->
                            val snapshot = local.toDomain()
                            lastKnownPersistentSnapshot.set(snapshot)
                            persistentReadFailed.set(false)
                            snapshot
                        }.catch { throwable ->
                            if (throwable is IOException) {
                                persistentReadFailed.set(true)
                                val fallback = lastKnownPersistentSnapshot.get() ?: AppSnapshot()
                                emit(fallback.copy(isAdEnabled = false))
                            } else {
                                throw throwable
                            }
                        }
                }
            }
        }

    override suspend fun readSnapshot(): StorageReadResult =
        try {
            val snapshot = localDataSource.read().toDomain()
            lastKnownPersistentSnapshot.set(snapshot)
            if (persistentReadFailed.compareAndSet(true, false)) {
                persistentReloadTrigger.update { it + 1 }
            }
            StorageReadResult.Success(snapshot)
        } catch (exception: CorruptionException) {
            persistentReadFailed.set(true)
            StorageReadResult.Corrupted(exception.message)
        } catch (exception: IOException) {
            persistentReadFailed.set(true)
            StorageReadResult.IoFailure(exception.message)
        }

    override suspend fun resetStorage(): StorageWriteResult<AppSnapshot> =
        storageMutex.withLock {
            try {
                val resetSnapshot = localDataSource.resetToDefault().toDomain()
                lastKnownPersistentSnapshot.set(resetSnapshot)
                persistentReadFailed.set(false)
                _storageMode.value = StorageMode.PERSISTENT
                persistentReloadTrigger.update { it + 1 }
                StorageWriteResult.Success(resetSnapshot)
            } catch (exception: IOException) {
                StorageWriteResult.Failure(StorageWriteError.StorageIoFailure(exception.message))
            }
        }

    override suspend fun enterTemporaryMode(): AppSnapshot =
        storageMutex.withLock {
            lastKnownPersistentSnapshot.set(null)
            persistentReadFailed.set(false)
            _storageMode.value = StorageMode.TEMPORARY
            AppSnapshot()
        }

    override suspend fun <T> updateSnapshot(transform: SnapshotTransform<T>): StorageWriteResult<T> {
        return storageMutex.withLock {
            if (_storageMode.value == StorageMode.TEMPORARY) {
                return@withLock StorageWriteResult.Failure(
                    StorageWriteError.BlockedInTemporaryMode,
                )
            }

            var capturedMutation: SnapshotMutation<T>? = null
            try {
                localDataSource.update { currentLocal ->
                    val mutation = transform(currentLocal.toDomain())
                    capturedMutation = mutation
                    when (mutation) {
                        is SnapshotMutation.Commit -> mutation.newSnapshot.toLocal()
                        is SnapshotMutation.Abort -> currentLocal
                    }
                }
            } catch (exception: IOException) {
                return@withLock StorageWriteResult.Failure(
                    StorageWriteError.StorageIoFailure(exception.message),
                )
            }

            when (val mutation = capturedMutation) {
                is SnapshotMutation.Commit -> {
                    lastKnownPersistentSnapshot.set(mutation.newSnapshot)
                    if (persistentReadFailed.compareAndSet(true, false)) {
                        persistentReloadTrigger.update { it + 1 }
                    }
                    StorageWriteResult.Success(mutation.result)
                }

                is SnapshotMutation.Abort -> {
                    StorageWriteResult.Failure(mutation.error)
                }

                null -> {
                    StorageWriteResult.Failure(
                        StorageWriteError.StorageIoFailure(MISSING_MUTATION_MESSAGE),
                    )
                }
            }
        }
    }

    private companion object {
        const val MISSING_MUTATION_MESSAGE = "Snapshot update did not produce a result."
    }
}
