package com.imeanttobe.wol.ad

import android.content.Context
import android.view.View
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.test.platform.app.InstrumentationRegistry
import com.imeanttobe.wol.ImtwolApplication
import com.imeanttobe.wol.feature.theme.ImtwolTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class AdMobBannerTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun runnerDisablesAdsInTargetApplication() {
        val app = InstrumentationRegistry.getInstrumentation().targetContext.applicationContext as ImtwolApplication
        assertTrue(app.adsDisabledForInstrumentation)
    }

    @Test
    fun adMobBannerWaitsForInitializationAndStaysCollapsedOnFailure() {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        lateinit var finishSuccess: () -> Unit
        val successInitializer = AdMobInitializer(scope) { finishSuccess = it }
        val failureInitializer = AdMobInitializer(scope) { error("init failed") }
        val useFailure = mutableStateOf(false)
        val banners = mutableListOf<FakeBanner>()

        compose.setContent {
            ImtwolTheme {
                AdMobBanner(
                    isImeVisible = false,
                    initializer = if (useFailure.value) failureInitializer else successInitializer,
                    modifier = Modifier.testTag("banner"),
                    createBanner = { context, _ -> FakeBanner(context).also(banners::add) },
                )
            }
        }

        compose.runOnIdle { assertEquals(0, banners.size) }
        compose.runOnIdle { finishSuccess() }
        compose.waitUntil(timeoutMillis = 5_000L) { banners.size == 1 }
        compose.onNodeWithTag("banner").assertHeightIsEqualTo(0.dp)
        compose.runOnIdle { banners.single().result(true) }
        compose.onNodeWithTag("banner").assertHeightIsAtLeast(50.dp)

        compose.runOnIdle { useFailure.value = true }
        compose.waitForIdle()
        compose.runOnIdle { assertEquals(1, banners.size) }
    }

    @Test
    fun slotCollapsesOnInitialFailureKeepsLoadedBannerOnRefreshFailureAndSyncsPauseResume() {
        val isImeVisible = mutableStateOf(false)
        val isAllowed = mutableStateOf(true)
        val banners = mutableListOf<FakeBanner>()
        val lifecycleOwner =
            object : LifecycleOwner {
                val registry = LifecycleRegistry(this)
                override val lifecycle: Lifecycle = registry
            }
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            lifecycleOwner.registry.currentState = Lifecycle.State.RESUMED
        }

        compose.setContent {
            ImtwolTheme {
                CompositionLocalProvider(LocalLifecycleOwner provides lifecycleOwner) {
                    if (isAllowed.value) {
                        BannerHost(isImeVisible.value, 50.dp, Modifier.testTag("banner")) {
                            FakeBanner(it).also(banners::add)
                        }
                    }
                }
            }
        }

        compose.onNodeWithTag("banner").assertHeightIsEqualTo(0.dp)
        compose.runOnIdle {
            assertEquals(1, banners.single().resumes)
            assertEquals(0, banners.single().pauses)
            banners.single().result(false)
        }
        compose.onNodeWithTag("banner").assertHeightIsEqualTo(0.dp)

        compose.runOnIdle {
            isImeVisible.value = true
            banners.single().result(true)
        }
        compose.onNodeWithTag("banner").assertHeightIsEqualTo(0.dp)
        compose.runOnIdle { assertEquals(1, banners.single().pauses) }

        compose.runOnIdle {
            lifecycleOwner.registry.currentState = Lifecycle.State.STARTED
            lifecycleOwner.registry.currentState = Lifecycle.State.RESUMED
        }
        compose.runOnIdle {
            assertEquals(1, banners.single().resumes)
            isImeVisible.value = false
        }
        compose.onNodeWithTag("banner").assertHeightIsAtLeast(50.dp)
        compose.runOnIdle {
            assertEquals(2, banners.single().resumes)
            banners.single().result(false)
        }
        compose.onNodeWithTag("banner").assertHeightIsAtLeast(50.dp)

        compose.runOnIdle {
            lifecycleOwner.registry.currentState = Lifecycle.State.STARTED
        }
        compose.runOnIdle {
            assertEquals(2, banners.single().pauses)
            lifecycleOwner.registry.currentState = Lifecycle.State.RESUMED
        }
        compose.runOnIdle { assertEquals(3, banners.single().resumes) }

        compose.runOnIdle { isImeVisible.value = true }
        compose.onNodeWithTag("banner").assertHeightIsEqualTo(0.dp)
        compose.runOnIdle {
            assertEquals(3, banners.single().pauses)
            isImeVisible.value = false
        }
        compose.onNodeWithTag("banner").assertHeightIsAtLeast(50.dp)

        compose.runOnIdle {
            assertEquals(1, banners.single().loads)
            isAllowed.value = false
        }
        compose.onNodeWithTag("banner").assertDoesNotExist()
        compose.runOnIdle {
            assertEquals(1, banners.single().destroys)
            banners.single().result(true)
            isAllowed.value = true
        }
        compose.onNodeWithTag("banner").assertHeightIsEqualTo(0.dp)
        compose.runOnIdle {
            assertEquals(2, banners.size)
            assertEquals(1, banners.last().loads)
        }
    }

    private class FakeBanner(
        context: Context,
    ) : BannerAd {
        override val view = View(context)
        var loads = 0
        var pauses = 0
        var resumes = 0
        var destroys = 0
        lateinit var result: (Boolean) -> Unit

        override fun load(onResult: (Boolean) -> Unit) {
            loads++
            result = onResult
        }

        override fun pause() {
            pauses++
        }

        override fun resume() {
            resumes++
        }

        override fun destroy() {
            destroys++
        }
    }
}
