package com.imeanttobe.wol.domain.usecase

import com.imeanttobe.wol.domain.repository.AppLanguageRepository
import javax.inject.Inject

class SyncAppLanguageUseCase
    @Inject
    constructor(
        private val appLanguageRepository: AppLanguageRepository,
    ) {
        operator fun invoke() {
            appLanguageRepository.syncAppLanguage()
        }
    }
