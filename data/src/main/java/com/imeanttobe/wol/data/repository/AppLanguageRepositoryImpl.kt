package com.imeanttobe.wol.data.repository

import com.imeanttobe.wol.data.locale.AppLocaleGateway
import com.imeanttobe.wol.data.locale.parseAppLanguage
import com.imeanttobe.wol.data.locale.toLanguageTag
import com.imeanttobe.wol.domain.model.AppLanguage
import com.imeanttobe.wol.domain.repository.AppLanguageRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AppLanguageRepositoryImpl internal constructor(
    private val localeGateway: AppLocaleGateway,
    private val mainDispatcher: CoroutineDispatcher,
) : AppLanguageRepository {
    @Inject
    constructor(
        localeGateway: AppLocaleGateway,
    ) : this(
        localeGateway = localeGateway,
        mainDispatcher = Dispatchers.Main.immediate,
    )

    private val _appLanguage =
        MutableStateFlow(
            parseAppLanguage(localeGateway.getApplicationLanguageTags()),
        )
    override val appLanguage: StateFlow<AppLanguage> = _appLanguage.asStateFlow()

    override suspend fun updateAppLanguage(language: AppLanguage) {
        withContext(mainDispatcher) {
            localeGateway.setApplicationLanguageTags(language.toLanguageTag())
            _appLanguage.value = language
        }
    }

    override fun syncAppLanguage() {
        _appLanguage.value = parseAppLanguage(localeGateway.getApplicationLanguageTags())
    }
}
