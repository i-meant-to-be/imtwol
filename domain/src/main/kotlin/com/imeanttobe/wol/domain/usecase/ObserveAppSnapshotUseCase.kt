package com.imeanttobe.wol.domain.usecase

import com.imeanttobe.wol.domain.model.AppSnapshot
import com.imeanttobe.wol.domain.repository.WolStorageRepository
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow

class ObserveAppSnapshotUseCase @Inject constructor(
    private val storageRepository: WolStorageRepository,
) {
    operator fun invoke(): Flow<AppSnapshot> = storageRepository.appSnapshot
}
