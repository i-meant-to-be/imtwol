package com.imeanttobe.wol.domain.usecase

import com.imeanttobe.wol.domain.model.StorageWriteResult
import com.imeanttobe.wol.domain.repository.WolStorageRepository
import javax.inject.Inject

class ClearHistoriesUseCase
    @Inject
    constructor(
        private val storageRepository: WolStorageRepository,
    ) {
        suspend operator fun invoke(): StorageWriteResult<Unit> =
            storageRepository.updateSnapshot { AppSnapshotMutations.clearHistories(it) }
    }
