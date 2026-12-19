package com.imeanttobe.wol.domain.usecase

import com.imeanttobe.wol.domain.model.StorageMode
import com.imeanttobe.wol.domain.repository.WolStorageRepository
import kotlinx.coroutines.flow.StateFlow
import javax.inject.Inject

class ObserveStorageModeUseCase
    @Inject
    constructor(
        private val storageRepository: WolStorageRepository,
    ) {
        operator fun invoke(): StateFlow<StorageMode> = storageRepository.storageMode
    }
