package com.imeanttobe.wol.domain.usecase

import com.imeanttobe.wol.domain.model.AppLanguage
import com.imeanttobe.wol.domain.repository.AppLanguageRepository
import javax.inject.Inject

class UpdateAppLanguageUseCase
    @Inject
    constructor(
        private val appLanguageRepository: AppLanguageRepository,
    ) {
        suspend operator fun invoke(language: AppLanguage) {
            appLanguageRepository.updateAppLanguage(language)
        }
    }
