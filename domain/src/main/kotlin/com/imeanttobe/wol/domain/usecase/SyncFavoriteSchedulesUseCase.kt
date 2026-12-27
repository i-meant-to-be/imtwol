package com.imeanttobe.wol.domain.usecase

import com.imeanttobe.wol.domain.model.StorageMode
import com.imeanttobe.wol.domain.model.StorageReadResult
import com.imeanttobe.wol.domain.repository.FavoriteScheduleScheduler
import com.imeanttobe.wol.domain.repository.WolStorageRepository
import javax.inject.Inject

class SyncFavoriteSchedulesUseCase
    @Inject
    constructor(
        private val storageRepository: WolStorageRepository,
        private val scheduleScheduler: FavoriteScheduleScheduler,
    ) {
        suspend operator fun invoke(): Boolean {
            if (storageRepository.storageMode.value == StorageMode.TEMPORARY) {
                return false
            }

            val readResult = storageRepository.readSnapshot()
            if (readResult !is StorageReadResult.Success) {
                return false
            }

            scheduleScheduler.syncAll(readResult.snapshot.favorites)
            return true
        }
    }
