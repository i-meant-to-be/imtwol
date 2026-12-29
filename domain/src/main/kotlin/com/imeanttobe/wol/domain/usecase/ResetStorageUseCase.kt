package com.imeanttobe.wol.domain.usecase

import com.imeanttobe.wol.domain.model.AppSnapshot
import com.imeanttobe.wol.domain.model.StorageWriteResult
import com.imeanttobe.wol.domain.repository.FavoriteScheduleScheduler
import com.imeanttobe.wol.domain.repository.WolStorageRepository
import javax.inject.Inject

class ResetStorageUseCase
    @Inject
    constructor(
        private val storageRepository: WolStorageRepository,
        private val scheduleScheduler: FavoriteScheduleScheduler,
    ) {
        suspend operator fun invoke(): StorageWriteResult<AppSnapshot> {
            val result = storageRepository.resetStorage()
            if (result is StorageWriteResult.Success) {
                scheduleScheduler.cancelAll()
            }
            return result
        }
    }
