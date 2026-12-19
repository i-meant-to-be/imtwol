package com.imeanttobe.wol.domain.repository

import com.imeanttobe.wol.domain.model.AppLanguage
import kotlinx.coroutines.flow.StateFlow

interface AppLanguageRepository {
    val appLanguage: StateFlow<AppLanguage>

    suspend fun updateAppLanguage(language: AppLanguage)

    fun syncAppLanguage()
}
