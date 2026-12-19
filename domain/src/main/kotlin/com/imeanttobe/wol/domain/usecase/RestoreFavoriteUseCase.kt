package com.imeanttobe.wol.domain.usecase

import com.imeanttobe.wol.domain.model.DeletedFavorite
import com.imeanttobe.wol.domain.model.Favorite
import com.imeanttobe.wol.domain.model.StorageWriteResult
import com.imeanttobe.wol.domain.repository.WolStorageRepository
import javax.inject.Inject

class RestoreFavoriteUseCase
    @Inject
    constructor(
        private val storageRepository: WolStorageRepository,
    ) {
        suspend operator fun invoke(deleted: DeletedFavorite): StorageWriteResult<Favorite> =
            storageRepository.updateSnapshot { current ->
                AppSnapshotMutations.restoreFavorite(current, deleted)
            }
    }
