package com.imeanttobe.wol.domain.usecase

import com.imeanttobe.wol.domain.model.DeletedFavorite
import com.imeanttobe.wol.domain.model.StorageWriteResult
import com.imeanttobe.wol.domain.repository.WolStorageRepository
import javax.inject.Inject

class DeleteFavoriteUseCase
    @Inject
    constructor(
        private val storageRepository: WolStorageRepository,
    ) {
        suspend operator fun invoke(favoriteId: String): StorageWriteResult<DeletedFavorite> =
            storageRepository.updateSnapshot { current ->
                AppSnapshotMutations.deleteFavorite(current, favoriteId)
            }
    }
