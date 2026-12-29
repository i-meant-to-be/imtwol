package com.imeanttobe.wol.domain.usecase

import com.imeanttobe.wol.domain.model.SnapshotMutation
import com.imeanttobe.wol.domain.model.StorageWriteResult
import com.imeanttobe.wol.domain.repository.WolStorageRepository
import javax.inject.Inject

class UpdateAdEnabledUseCase
    @Inject
    constructor(
        private val storageRepository: WolStorageRepository,
    ) {
        suspend operator fun invoke(enabled: Boolean): StorageWriteResult<Boolean> =
            storageRepository.updateSnapshot { current ->
                SnapshotMutation.Commit(
                    newSnapshot = current.copy(isAdEnabled = enabled),
                    result = enabled,
                )
            }
    }
