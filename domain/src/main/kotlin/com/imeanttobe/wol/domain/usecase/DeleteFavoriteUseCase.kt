package com.imeanttobe.wol.domain.usecase

import com.imeanttobe.wol.domain.model.DeletedFavorite
import com.imeanttobe.wol.domain.model.StorageWriteResult
import com.imeanttobe.wol.domain.repository.FavoriteScheduleScheduler
import com.imeanttobe.wol.domain.repository.WolStorageRepository
import javax.inject.Inject

class DeleteFavoriteUseCase
    @Inject
    constructor(
        private val storageRepository: WolStorageRepository,
        private val scheduleScheduler: FavoriteScheduleScheduler,
    ) {
        suspend operator fun invoke(favoriteId: String): StorageWriteResult<DeletedFavorite> {
            val result =
                storageRepository.updateSnapshot { current ->
                    AppSnapshotMutations.deleteFavorite(current, favoriteId)
                }
            if (result is StorageWriteResult.Success) {
                scheduleScheduler.cancel(result.value.favorite.id)
            }
            return result
        }
    }
