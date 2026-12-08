package com.imeanttobe.wol.domain.usecase

import com.imeanttobe.wol.domain.model.StorageMode
import com.imeanttobe.wol.domain.repository.WolStorageRepository
import javax.inject.Inject
import kotlinx.coroutines.flow.StateFlow

class ObserveStorageModeUseCase @Inject constructor(
    private val storageRepository: WolStorageRepository,
) {
    operator fun invoke(): StateFlow<StorageMode> = storageRepository.storageMode
}
