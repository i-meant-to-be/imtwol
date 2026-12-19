package com.imeanttobe.wol.data.locale

import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import com.imeanttobe.wol.domain.model.AppLanguage
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

interface AppLocaleGateway {
    fun getApplicationLanguageTags(): String

    fun setApplicationLanguageTags(languageTags: String)
}

@Singleton
class AppCompatLocaleGateway
    @Inject
    constructor() : AppLocaleGateway {
        override fun getApplicationLanguageTags(): String = AppCompatDelegate.getApplicationLocales().toLanguageTags()

        override fun setApplicationLanguageTags(languageTags: String) {
            val locales =
                if (languageTags.isBlank()) {
                    LocaleListCompat.getEmptyLocaleList()
                } else {
                    LocaleListCompat.forLanguageTags(languageTags)
                }
            AppCompatDelegate.setApplicationLocales(locales)
        }
    }

internal fun AppLanguage.toLanguageTag(): String =
    when (this) {
        AppLanguage.SYSTEM -> ""
        AppLanguage.KOREAN -> "ko"
        AppLanguage.ENGLISH -> "en"
    }

internal fun parseAppLanguage(languageTags: String): AppLanguage {
    val tags =
        languageTags
            .split(',')
            .map { it.trim() }
            .filter { it.isNotEmpty() }
    if (tags.isEmpty()) {
        return AppLanguage.SYSTEM
    }

    for (tag in tags) {
        val languageCode =
            tag
                .substringBefore('-')
                .substringBefore('_')
                .lowercase(Locale.ROOT)
        when (languageCode) {
            "ko" -> return AppLanguage.KOREAN
            "en" -> return AppLanguage.ENGLISH
        }
    }
    return AppLanguage.ENGLISH
}
