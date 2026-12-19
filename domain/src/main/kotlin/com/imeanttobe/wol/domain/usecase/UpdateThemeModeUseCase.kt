package com.imeanttobe.wol.domain.usecase

import com.imeanttobe.wol.domain.model.StorageWriteResult
import com.imeanttobe.wol.domain.model.ThemeMode
import com.imeanttobe.wol.domain.repository.WolStorageRepository
import javax.inject.Inject

class UpdateThemeModeUseCase
    @Inject
    constructor(
        private val storageRepository: WolStorageRepository,
    ) {
        suspend operator fun invoke(themeMode: ThemeMode): StorageWriteResult<ThemeMode> =
            storageRepository.updateSnapshot { AppSnapshotMutations.updateThemeMode(it, themeMode) }
    }
