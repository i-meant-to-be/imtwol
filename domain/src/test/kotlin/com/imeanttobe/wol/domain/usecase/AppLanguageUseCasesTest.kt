package com.imeanttobe.wol.domain.usecase

import com.imeanttobe.wol.domain.model.AppLanguage
import com.imeanttobe.wol.domain.repository.AppLanguageRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class AppLanguageUseCasesTest {
    @Test
    fun observeUpdateAndSyncDelegateToRepository() =
        runTest {
            val repository = FakeAppLanguageRepository()
            val observeUseCase = ObserveAppLanguageUseCase(repository)
            val updateUseCase = UpdateAppLanguageUseCase(repository)
            val syncUseCase = SyncAppLanguageUseCase(repository)

            assertEquals(AppLanguage.SYSTEM, observeUseCase().value)

            updateUseCase(AppLanguage.ENGLISH)
            assertEquals(AppLanguage.ENGLISH, observeUseCase().value)
            assertEquals(listOf(AppLanguage.ENGLISH), repository.updatedLanguages)

            updateUseCase(AppLanguage.KOREAN)
            assertEquals(AppLanguage.KOREAN, observeUseCase().value)
            assertEquals(listOf(AppLanguage.ENGLISH, AppLanguage.KOREAN), repository.updatedLanguages)

            repository.externalLanguage = AppLanguage.SYSTEM
            syncUseCase()
            assertEquals(1, repository.syncCount)
            assertEquals(AppLanguage.SYSTEM, observeUseCase().value)
        }

    private class FakeAppLanguageRepository : AppLanguageRepository {
        private val _appLanguage = MutableStateFlow(AppLanguage.SYSTEM)
        override val appLanguage: StateFlow<AppLanguage> = _appLanguage.asStateFlow()

        val updatedLanguages = mutableListOf<AppLanguage>()
        var syncCount: Int = 0
        var externalLanguage: AppLanguage = AppLanguage.SYSTEM

        override suspend fun updateAppLanguage(language: AppLanguage) {
            updatedLanguages.add(language)
            externalLanguage = language
            _appLanguage.value = language
        }

        override fun syncAppLanguage() {
            syncCount += 1
            _appLanguage.value = externalLanguage
        }
    }
}
