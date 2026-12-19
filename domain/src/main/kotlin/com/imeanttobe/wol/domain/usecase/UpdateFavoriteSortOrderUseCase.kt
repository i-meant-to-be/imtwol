package com.imeanttobe.wol.domain.usecase

import com.imeanttobe.wol.domain.model.FavoriteSortOrder
import com.imeanttobe.wol.domain.model.StorageWriteResult
import com.imeanttobe.wol.domain.repository.WolStorageRepository
import javax.inject.Inject

class UpdateFavoriteSortOrderUseCase
    @Inject
    constructor(
        private val storageRepository: WolStorageRepository,
    ) {
        suspend operator fun invoke(sortOrder: FavoriteSortOrder): StorageWriteResult<FavoriteSortOrder> =
            storageRepository.updateSnapshot { current ->
                AppSnapshotMutations.updateFavoriteSortOrder(current, sortOrder)
            }
    }
