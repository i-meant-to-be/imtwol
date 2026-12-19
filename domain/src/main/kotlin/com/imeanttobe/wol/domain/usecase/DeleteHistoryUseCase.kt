package com.imeanttobe.wol.domain.usecase

import com.imeanttobe.wol.domain.model.DeletedHistory
import com.imeanttobe.wol.domain.model.StorageWriteResult
import com.imeanttobe.wol.domain.repository.WolStorageRepository
import javax.inject.Inject

class DeleteHistoryUseCase
    @Inject
    constructor(
        private val storageRepository: WolStorageRepository,
    ) {
        suspend operator fun invoke(historyId: String): StorageWriteResult<DeletedHistory?> =
            storageRepository.updateSnapshot { AppSnapshotMutations.deleteHistory(it, historyId) }
    }
