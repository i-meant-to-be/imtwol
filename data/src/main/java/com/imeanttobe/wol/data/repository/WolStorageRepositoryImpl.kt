package com.imeanttobe.wol.data.repository

import androidx.datastore.core.CorruptionException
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
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

private typealias SnapshotTransform<T> = (AppSnapshot) -> SnapshotMutation<T>

@Singleton
class WolStorageRepositoryImpl
    @Inject
    constructor(
        private val localDataSource: WolSnapshotLocalDataSource,
    ) : WolStorageRepository {
        private val storageMutex = Mutex()
        private val _storageMode = MutableStateFlow(StorageMode.PERSISTENT)
        private val persistentReloadTrigger = MutableStateFlow(0)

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
                        localDataSource.data
                            .map { it.toDomain() }
                            .catch { throwable ->
                                if (throwable is IOException) {
                                    emit(AppSnapshot(isAdEnabled = false))
                                } else {
                                    throw throwable
                                }
                            }
                    }
                }
            }

        override suspend fun readSnapshot(): StorageReadResult =
            try {
                StorageReadResult.Success(localDataSource.read().toDomain())
            } catch (exception: CorruptionException) {
                StorageReadResult.Corrupted(exception.message)
            } catch (exception: IOException) {
                StorageReadResult.IoFailure(exception.message)
            }

        override suspend fun resetStorage(): StorageWriteResult<AppSnapshot> =
            storageMutex.withLock {
                try {
                    val resetSnapshot = localDataSource.resetToDefault().toDomain()
                    _storageMode.value = StorageMode.PERSISTENT
                    persistentReloadTrigger.value += 1
                    StorageWriteResult.Success(resetSnapshot)
                } catch (exception: IOException) {
                    StorageWriteResult.Failure(StorageWriteError.StorageIoFailure(exception.message))
                }
            }

        override suspend fun enterTemporaryMode(): AppSnapshot =
            storageMutex.withLock {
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
