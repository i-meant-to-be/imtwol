package com.imeanttobe.wol.ad

import android.content.Context
import android.view.View
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import androidx.test.platform.app.InstrumentationRegistry
import com.imeanttobe.wol.ImtwolApplication
import com.imeanttobe.wol.feature.theme.ImtwolTheme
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
    fun slotCollapsesOnFailureAndKeepsItsBannerAcrossImeChanges() {
        val isImeVisible = mutableStateOf(false)
        val isAllowed = mutableStateOf(true)
        val banners = mutableListOf<FakeBanner>()
        compose.setContent {
            ImtwolTheme {
                if (isAllowed.value) {
                    BannerHost(isImeVisible.value, 50.dp, Modifier.testTag("banner")) {
                        FakeBanner(it).also(banners::add)
                    }
                }
            }
        }

        compose.onNodeWithTag("banner").assertHeightIsEqualTo(0.dp)
        compose.runOnIdle { banners.single().result(false) }
        compose.onNodeWithTag("banner").assertHeightIsEqualTo(0.dp)

        compose.runOnIdle {
            isImeVisible.value = true
            banners.single().result(true)
        }
        compose.onNodeWithTag("banner").assertHeightIsEqualTo(0.dp)
        compose.runOnIdle { isImeVisible.value = false }
        compose.onNodeWithTag("banner").assertHeightIsAtLeast(50.dp)
        compose.runOnIdle { isImeVisible.value = true }
        compose.onNodeWithTag("banner").assertHeightIsEqualTo(0.dp)
        compose.runOnIdle { isImeVisible.value = false }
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
        var destroys = 0
        lateinit var result: (Boolean) -> Unit

        override fun load(onResult: (Boolean) -> Unit) {
            loads++
            result = onResult
        }

        override fun pause() = Unit

        override fun resume() = Unit

        override fun destroy() {
            destroys++
        }
    }
}
