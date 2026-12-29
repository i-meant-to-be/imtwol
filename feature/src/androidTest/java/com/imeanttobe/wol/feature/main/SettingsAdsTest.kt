package com.imeanttobe.wol.feature.main

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.imeanttobe.wol.feature.R
import com.imeanttobe.wol.feature.theme.ImtwolTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SettingsAdsTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun toggleWaitsForConfirmationAndKeepAdsLeavesItOn() {
        val state = mutableStateOf(SettingsUiState(isAdEnabled = true))
        compose.setContent {
            ImtwolTheme {
                SettingsContent(
                    uiState = state.value,
                    appVersionName = "1.0",
                    onIntent = {
                        state.value =
                            when (it) {
                                SettingsIntent.ToggleAdEnabled(
                                    false,
                                ),
                                -> {
                                    state.value.copy(activeDialog = SettingsDialog.DisableAdsConfirm)
                                }

                                SettingsIntent.ConfirmDisableAds -> {
                                    state.value.copy(
                                        isAdEnabled = false,
                                        activeDialog = null,
                                    )
                                }

                                SettingsIntent.DismissDialog -> {
                                    state.value.copy(activeDialog = null)
                                }

                                else -> {
                                    state.value
                                }
                            }
                    },
                )
            }
        }

        val toggle = compose.onNodeWithText(text(R.string.settings_ads_title))
        toggle.performScrollTo().assertIsOn().performClick()
        compose.onNodeWithText(text(R.string.settings_ads_keep)).performClick()
        toggle.assertIsOn().performClick()
        compose
            .onNode(hasText(text(R.string.settings_ads_disable)) and hasClickAction())
            .performClick()
        toggle.assertIsOff()
    }

    @Test
    fun privacyOptionRequiresAdsAndPersistentStorageAndCallsAction() {
        val state = mutableStateOf(SettingsUiState(isAdEnabled = true))
        val required = mutableStateOf(false)
        var clicks = 0
        compose.setContent {
            ImtwolTheme {
                SettingsContent(
                    uiState = state.value,
                    appVersionName = "1.0",
                    onIntent = {},
                    isAdPrivacyOptionsRequired = required.value,
                    onClickAdPrivacyOptions = { clicks += 1 },
                )
            }
        }

        val privacy = compose.onNodeWithText(text(R.string.settings_ads_privacy_title))
        privacy.assertDoesNotExist()
        compose.runOnIdle { required.value = true }
        privacy.performScrollTo().performClick()
        compose.runOnIdle {
            assertEquals(1, clicks)
            state.value = state.value.copy(isAdEnabled = false)
        }
        privacy.assertDoesNotExist()
        compose.runOnIdle { state.value = SettingsUiState(isTemporaryMode = true, isAdEnabled = true) }
        privacy.assertDoesNotExist()
        compose.onNodeWithText(text(R.string.settings_ads_title)).assertIsNotEnabled()
    }

    private fun text(id: Int): String = InstrumentationRegistry.getInstrumentation().targetContext.getString(id)
}
