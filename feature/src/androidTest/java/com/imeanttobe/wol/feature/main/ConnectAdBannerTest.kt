package com.imeanttobe.wol.feature.main

import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.SoftwareKeyboardController
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.imeanttobe.wol.feature.R
import com.imeanttobe.wol.feature.theme.ImtwolTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.atomic.AtomicBoolean

@RunWith(AndroidJUnit4::class)
class ConnectAdBannerTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun imeHidesBannerWithoutDisposingSlot() {
        val imeVisible = AtomicBoolean()
        var slotStarts = 0
        var slotDisposals = 0
        var keyboard: SoftwareKeyboardController? = null
        val state = mutableStateOf(ConnectUiState(isAdEnabled = true))

        compose.activityRule.scenario.onActivity { activity ->
            activity.enableEdgeToEdge()
            @Suppress("DEPRECATION")
            activity.window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        }
        compose.setContent {
            ImtwolTheme {
                keyboard = LocalSoftwareKeyboardController.current
                ConnectContent(uiState = state.value, onIntent = {}, adBannerContent = { visible ->
                    DisposableEffect(Unit) {
                        slotStarts += 1
                        onDispose { slotDisposals += 1 }
                    }
                    SideEffect { imeVisible.set(visible) }
                    SampleAdBanner(visible)
                })
            }
        }

        val banner = compose.onNodeWithText(text(R.string.connect_sample_ad_banner))
        banner.assertIsDisplayed()
        compose.onNodeWithText(text(R.string.input_mac_label)).performClick()
        compose.waitUntil(timeoutMillis = 5_000) { imeVisible.get() }
        banner.assertDoesNotExist()

        compose.runOnIdle { keyboard?.hide() }
        compose.waitUntil(timeoutMillis = 5_000) { !imeVisible.get() }
        banner.assertIsDisplayed()
        compose.runOnIdle {
            assertEquals(1, slotStarts)
            assertEquals(0, slotDisposals)
            state.value = state.value.copy(isAdEnabled = false)
        }
        banner.assertDoesNotExist()
        compose.runOnIdle {
            assertEquals(1, slotDisposals)
            state.value = ConnectUiState(isTemporaryMode = true, isAdEnabled = true)
        }
        banner.assertDoesNotExist()
        compose.runOnIdle { assertEquals(1, slotStarts) }
    }

    private fun text(id: Int): String = InstrumentationRegistry.getInstrumentation().targetContext.getString(id)
}
