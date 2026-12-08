package com.imeanttobe.wol.domain.repository

import com.imeanttobe.wol.domain.model.AppSnapshot
import com.imeanttobe.wol.domain.model.SnapshotMutation
import com.imeanttobe.wol.domain.model.StorageMode
import com.imeanttobe.wol.domain.model.StorageReadResult
import com.imeanttobe.wol.domain.model.StorageWriteResult
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

interface WolStorageRepository {
    val appSnapshot: Flow<AppSnapshot>
    val storageMode: StateFlow<StorageMode>

    suspend fun readSnapshot(): StorageReadResult
    suspend fun resetStorage(): StorageWriteResult<AppSnapshot>
    suspend fun enterTemporaryMode(): AppSnapshot
    suspend fun <T> updateSnapshot(
        transform: (AppSnapshot) -> SnapshotMutation<T>,
    ): StorageWriteResult<T>
}
