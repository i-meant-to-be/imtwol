package com.imeanttobe.wol.data.locale

import android.content.Context
import android.os.Build
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.content.edit
import androidx.core.os.LocaleListCompat
import com.imeanttobe.wol.domain.model.AppLanguage
import dagger.hilt.android.qualifiers.ApplicationContext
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
    constructor(
        @ApplicationContext context: Context,
    ) : AppLocaleGateway {
        private val lock = Any()

        private val preferences =
            context.getSharedPreferences(
                PREFERENCES_STORE_TAG,
                Context.MODE_PRIVATE,
            )

        override fun getApplicationLanguageTags(): String {
            val liveTags = AppCompatDelegate.getApplicationLocales().toLanguageTags()

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                return liveTags
            }

            val persistedFallbackTags =
                synchronized(lock) {
                    val currentPersisted = preferences.getString(KEY_LANGUAGE_TAGS, "").orEmpty()
                    if (liveTags.isNotBlank() && liveTags != currentPersisted) {
                        saveFallbackTagsLocked(languageTags = liveTags)
                    }
                    currentPersisted
                }

            return resolveEffectiveApplicationLanguageTags(
                sdkInt = Build.VERSION.SDK_INT,
                liveAppCompatTags = liveTags,
                persistedFallbackTags = persistedFallbackTags,
            )
        }

        override fun setApplicationLanguageTags(languageTags: String) {
            val locales =
                if (languageTags.isBlank()) {
                    LocaleListCompat.getEmptyLocaleList()
                } else {
                    LocaleListCompat.forLanguageTags(languageTags)
                }

            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
                synchronized(lock) {
                    saveFallbackTagsLocked(languageTags = locales.toLanguageTags())
                }
            }

            AppCompatDelegate.setApplicationLocales(locales)
        }

        private fun saveFallbackTagsLocked(languageTags: String) {
            preferences.edit(commit = true) {
                if (languageTags.isBlank()) {
                    remove(KEY_LANGUAGE_TAGS)
                } else {
                    putString(KEY_LANGUAGE_TAGS, languageTags)
                }
            }
        }

        private companion object {
            private const val PREFERENCES_STORE_TAG = "imtwol_app_locale_fallback"
            private const val KEY_LANGUAGE_TAGS = "language_tags"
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

internal fun resolveEffectiveApplicationLanguageTags(
    sdkInt: Int,
    liveAppCompatTags: String,
    persistedFallbackTags: String,
): String {
    if (sdkInt >= Build.VERSION_CODES.TIRAMISU) {
        return liveAppCompatTags
    }

    return liveAppCompatTags.ifBlank {
        persistedFallbackTags
    }
}
