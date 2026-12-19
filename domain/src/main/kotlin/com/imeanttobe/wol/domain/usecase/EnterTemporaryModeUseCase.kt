package com.imeanttobe.wol.domain.usecase

import com.imeanttobe.wol.domain.model.AppSnapshot
import com.imeanttobe.wol.domain.repository.WolStorageRepository
import javax.inject.Inject

class EnterTemporaryModeUseCase
    @Inject
    constructor(
        private val storageRepository: WolStorageRepository,
    ) {
        suspend operator fun invoke(): AppSnapshot = storageRepository.enterTemporaryMode()
    }
