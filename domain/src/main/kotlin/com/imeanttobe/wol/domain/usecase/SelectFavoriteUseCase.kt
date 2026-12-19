package com.imeanttobe.wol.domain.usecase

import com.imeanttobe.wol.domain.model.StorageWriteResult
import com.imeanttobe.wol.domain.repository.WolStorageRepository
import javax.inject.Inject

class SelectFavoriteUseCase
    @Inject
    constructor(
        private val storageRepository: WolStorageRepository,
    ) {
        suspend operator fun invoke(favoriteId: String): StorageWriteResult<String> =
            storageRepository.updateSnapshot { current ->
                AppSnapshotMutations.selectFavorite(current, favoriteId)
            }
    }
