package com.imeanttobe.wol.ad

import android.content.Context
import android.view.View
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import androidx.test.platform.app.InstrumentationRegistry
import com.imeanttobe.wol.ImtwolApplication
import com.imeanttobe.wol.feature.theme.ImtwolTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class AdConsentIntegrationTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun instrumentationRunnerDisablesAdsAndKeepsConsentFailClosed() {
        val app = InstrumentationRegistry.getInstrumentation().targetContext.applicationContext as ImtwolApplication
        assertTrue(app.adsDisabledForInstrumentation)
        assertFalse(app.adConsentManager.state.value.canRequestAds)
        assertFalse(app.adConsentManager.state.value.isPrivacyOptionsRequired)
    }

    @Test
    fun bannerWaitsForConsentToInitializeAndDestroysImmediatelyOnRevocation() {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        val consentManager = AdConsentManager()
        val session = FakeConsentSession(canRequestAds = false, isPrivacyOptionsRequired = false)
        var initializerCalls = 0
        val initializer =
            AdMobInitializer(scope) { onReady ->
                initializerCalls += 1
                onReady()
            }
        val banners = mutableListOf<FakeBanner>()

        try {
            compose.setContent {
                val consentState by consentManager.state.collectAsState()
                ImtwolTheme {
                    if (consentState.canRequestAds) {
                        AdMobBanner(
                            isImeVisible = false,
                            initializer = initializer,
                            modifier = Modifier.testTag("consent_banner"),
                            createBanner = { context, _ -> FakeBanner(context).also(banners::add) },
                        )
                    }
                }
            }

            compose.runOnIdle {
                assertEquals(0, initializerCalls)
                assertEquals(0, banners.size)
                consentManager.requestConsentIfNeeded(session)
                session.canRequestAds = true
                session.isPrivacyOptionsRequired = true
                session.completeUpdateAndDismiss()
            }

            compose.waitUntil(timeoutMillis = 5_000L) { banners.size == 1 }
            compose.runOnIdle {
                assertEquals(1, initializerCalls)
                assertEquals(1, banners.single().loads)
                banners.single().result(true)
            }
            compose.onNodeWithTag("consent_banner").assertHeightIsAtLeast(50.dp)

            compose.runOnIdle {
                consentManager.showPrivacyOptionsForm(session)
                session.canRequestAds = false
                session.dismissPrivacyForm()
            }
            compose.onNodeWithTag("consent_banner").assertDoesNotExist()
            compose.runOnIdle {
                assertEquals(1, banners.single().destroys)
            }
        } finally {
            scope.cancel()
        }
    }

    private class FakeConsentSession(
        override var canRequestAds: Boolean,
        override var isPrivacyOptionsRequired: Boolean,
    ) : AdConsentSession {
        override val isHostActive: Boolean = true
        private var onUpdateSuccess: (() -> Unit)? = null
        private var onPrivacyDismiss: (() -> Unit)? = null

        override fun requestConsentInfoUpdate(
            onSuccess: () -> Unit,
            onFailure: () -> Unit,
        ) {
            onUpdateSuccess = onSuccess
        }

        override fun loadAndShowConsentFormIfRequired(onDismissed: (succeeded: Boolean) -> Unit) {
            onDismissed(true)
        }

        override fun showPrivacyOptionsForm(onDismissed: () -> Unit) {
            onPrivacyDismiss = onDismissed
        }

        fun completeUpdateAndDismiss() {
            val callback = onUpdateSuccess
            onUpdateSuccess = null
            callback?.invoke()
        }

        fun dismissPrivacyForm() {
            val callback = onPrivacyDismiss
            onPrivacyDismiss = null
            callback?.invoke()
        }
    }

    private class FakeBanner(
        context: Context,
    ) : BannerAd {
        override val view = View(context)
        var loads = 0
        var destroys = 0
        lateinit var result: (Boolean) -> Unit

        override fun load(onResult: (Boolean) -> Unit) {
            loads += 1
            result = onResult
        }

        override fun resume() = Unit

        override fun pause() = Unit

        override fun destroy() {
            destroys += 1
        }
    }
}
