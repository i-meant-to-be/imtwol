package com.imeanttobe.wol.domain.usecase

import com.imeanttobe.wol.domain.model.DeletedFavorite
import com.imeanttobe.wol.domain.model.Favorite
import com.imeanttobe.wol.domain.model.StorageWriteResult
import com.imeanttobe.wol.domain.repository.FavoriteScheduleScheduler
import com.imeanttobe.wol.domain.repository.WolStorageRepository
import javax.inject.Inject

class RestoreFavoriteUseCase
    @Inject
    constructor(
        private val storageRepository: WolStorageRepository,
        private val scheduleScheduler: FavoriteScheduleScheduler,
    ) {
        suspend operator fun invoke(deleted: DeletedFavorite): StorageWriteResult<Favorite> {
            val result =
                storageRepository.updateSnapshot { current ->
                    AppSnapshotMutations.restoreFavorite(current, deleted)
                }
            if (result is StorageWriteResult.Success) {
                val restored = result.value
                if (restored.schedule?.enabled == true && scheduleScheduler.canScheduleExactAlarms()) {
                    scheduleScheduler.schedule(restored)
                }
            }
            return result
        }
    }
