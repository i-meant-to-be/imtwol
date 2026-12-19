package com.imeanttobe.wol.domain.usecase

import com.imeanttobe.wol.domain.model.DeletedHistory
import com.imeanttobe.wol.domain.model.SendHistory
import com.imeanttobe.wol.domain.model.StorageWriteResult
import com.imeanttobe.wol.domain.repository.WolStorageRepository
import javax.inject.Inject

class RestoreHistoryUseCase
    @Inject
    constructor(
        private val storageRepository: WolStorageRepository,
    ) {
        suspend operator fun invoke(deleted: DeletedHistory): StorageWriteResult<SendHistory> =
            storageRepository.updateSnapshot { AppSnapshotMutations.restoreHistory(it, deleted) }
    }
