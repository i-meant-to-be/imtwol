package com.imeanttobe.wol.data.repository

import com.imeanttobe.wol.data.locale.AppLocaleGateway
import com.imeanttobe.wol.data.locale.parseAppLanguage
import com.imeanttobe.wol.data.locale.resolveEffectiveApplicationLanguageTags
import com.imeanttobe.wol.data.locale.toLanguageTag
import com.imeanttobe.wol.domain.model.AppLanguage
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class AppLanguageRepositoryImplTest {
    @Test
    fun parseAppLanguageNormalizesLanguageTagsAndFallsBackToEnglish() {
        assertEquals(AppLanguage.SYSTEM, parseAppLanguage(""))
        assertEquals(AppLanguage.SYSTEM, parseAppLanguage("   "))
        assertEquals(AppLanguage.KOREAN, parseAppLanguage("ko"))
        assertEquals(AppLanguage.KOREAN, parseAppLanguage("ko-KR"))
        assertEquals(AppLanguage.KOREAN, parseAppLanguage("KO_kr,en-US"))
        assertEquals(AppLanguage.KOREAN, parseAppLanguage("ja-JP,ko-KR"))
        assertEquals(AppLanguage.ENGLISH, parseAppLanguage("en"))
        assertEquals(AppLanguage.ENGLISH, parseAppLanguage("en-US"))
        assertEquals(AppLanguage.ENGLISH, parseAppLanguage("ja-JP"))
        assertEquals(AppLanguage.ENGLISH, parseAppLanguage("es-ES"))
    }

    @Test
    fun toLanguageTagMapsEachAppLanguageToExpectedBcp47Tag() {
        assertEquals("", AppLanguage.SYSTEM.toLanguageTag())
        assertEquals("ko", AppLanguage.KOREAN.toLanguageTag())
        assertEquals("en", AppLanguage.ENGLISH.toLanguageTag())
    }

    @Test
    fun resolveEffectiveApplicationLanguageTagsUsesFallbackOnlyBelowApi33WhenLiveTagsAreBlank() {
        assertEquals(
            "",
            resolveEffectiveApplicationLanguageTags(
                sdkInt = 33,
                liveAppCompatTags = "",
                persistedFallbackTags = "ko",
            ),
        )
        assertEquals(
            "en",
            resolveEffectiveApplicationLanguageTags(
                sdkInt = 33,
                liveAppCompatTags = "en",
                persistedFallbackTags = "ko",
            ),
        )
        assertEquals(
            "ko",
            resolveEffectiveApplicationLanguageTags(
                sdkInt = 30,
                liveAppCompatTags = "",
                persistedFallbackTags = "ko",
            ),
        )
        assertEquals(
            "en",
            resolveEffectiveApplicationLanguageTags(
                sdkInt = 32,
                liveAppCompatTags = "en",
                persistedFallbackTags = "ko",
            ),
        )
    }

    @Test
    fun repositoryInitializesUpdatesAndSyncsWithPlatformGateway() =
        runTest {
            val dispatcher = StandardTestDispatcher(testScheduler)
            val gateway = FakeAppLocaleGateway(initialTags = "ko-KR")
            val repository =
                AppLanguageRepositoryImpl(
                    localeGateway = gateway,
                    mainDispatcher = dispatcher,
                )

            assertEquals(AppLanguage.KOREAN, repository.appLanguage.value)

            repository.updateAppLanguage(AppLanguage.ENGLISH)
            assertEquals(AppLanguage.ENGLISH, repository.appLanguage.value)
            assertEquals("en", gateway.currentTags)

            repository.updateAppLanguage(AppLanguage.SYSTEM)
            assertEquals(AppLanguage.SYSTEM, repository.appLanguage.value)
            assertEquals("", gateway.currentTags)

            gateway.currentTags = "ko-KR"
            repository.syncAppLanguage()
            assertEquals(AppLanguage.KOREAN, repository.appLanguage.value)

            gateway.currentTags = "ja-JP"
            repository.syncAppLanguage()
            assertEquals(AppLanguage.ENGLISH, repository.appLanguage.value)
        }

    private class FakeAppLocaleGateway(
        initialTags: String = "",
    ) : AppLocaleGateway {
        var currentTags: String = initialTags

        override fun getApplicationLanguageTags(): String = currentTags

        override fun setApplicationLanguageTags(languageTags: String) {
            currentTags = languageTags
        }
    }
}
