package com.imeanttobe.wol.domain.usecase

import com.imeanttobe.wol.domain.model.AppSnapshot
import com.imeanttobe.wol.domain.repository.WolStorageRepository
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

class ObserveAppSnapshotUseCase
    @Inject
    constructor(
        private val storageRepository: WolStorageRepository,
    ) {
        operator fun invoke(): Flow<AppSnapshot> = storageRepository.appSnapshot
    }
