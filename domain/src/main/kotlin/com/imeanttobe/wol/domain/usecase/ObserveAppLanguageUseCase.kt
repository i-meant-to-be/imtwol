package com.imeanttobe.wol.domain.usecase

import com.imeanttobe.wol.domain.model.AppLanguage
import com.imeanttobe.wol.domain.repository.AppLanguageRepository
import javax.inject.Inject
import kotlinx.coroutines.flow.StateFlow

class ObserveAppLanguageUseCase @Inject constructor(
    private val appLanguageRepository: AppLanguageRepository,
) {
    operator fun invoke(): StateFlow<AppLanguage> = appLanguageRepository.appLanguage
}
