package com.imeanttobe.wol.feature.favoriteadd

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.imeanttobe.wol.domain.model.FavoriteSchedule
import com.imeanttobe.wol.domain.model.ScheduleValidationError
import com.imeanttobe.wol.domain.model.WolInputErrors
import com.imeanttobe.wol.feature.R
import com.imeanttobe.wol.feature.theme.ImtwolTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class FavoriteAddScheduleUiTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun expandsScheduleControlsTogglesDaysAndShowsValidationError() {
        val state = mutableStateOf(FavoriteAddUiState())
        compose.setContent {
            ImtwolTheme {
                FavoriteAddContent(
                    uiState = state.value,
                    onIntent = { intent ->
                        when (intent) {
                            is FavoriteAddIntent.ToggleScheduleEnabled -> {
                                state.value =
                                    state.value.copy(
                                        hasConfiguredSchedule = true,
                                        isScheduleEnabled = intent.enabled,
                                    )
                            }

                            is FavoriteAddIntent.ToggleScheduleDay -> {
                                val nextDays =
                                    if (intent.dayOfWeek in state.value.scheduleDays) {
                                        state.value.scheduleDays - intent.dayOfWeek
                                    } else {
                                        state.value.scheduleDays + intent.dayOfWeek
                                    }
                                state.value = state.value.copy(scheduleDays = nextDays)
                            }

                            else -> {
                                // Ignore unhandled intents in this UI test.
                            }
                        }
                    },
                    snackbarHostState = remember { SnackbarHostState() },
                    is24HourFormat = true,
                )
            }
        }

        val toggle = compose.onNodeWithText(text(R.string.favorite_add_schedule_title))
        toggle.performScrollTo().assertIsOff().performClick()
        toggle.assertIsOn()

        val mondayChip = compose.onNodeWithContentDescription(text(R.string.schedule_day_mon_full))
        mondayChip.performScrollTo().assertIsOn().performClick()
        mondayChip.assertIsOff()

        compose.runOnIdle {
            state.value =
                state.value.copy(
                    scheduleDays = emptySet(),
                    inputErrors = WolInputErrors(scheduleError = ScheduleValidationError.EMPTY_DAYS_OF_WEEK),
                )
        }
        compose.onNodeWithText(text(R.string.error_schedule_empty_days)).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun opensTimePickerDialogAndConfirmsSelectedTime() {
        val state =
            mutableStateOf(
                FavoriteAddUiState(
                    hasConfiguredSchedule = true,
                    isScheduleEnabled = true,
                    scheduleHour = 9,
                    scheduleMinute = 0,
                    scheduleDays = FavoriteSchedule.ALL_DAYS,
                ),
            )
        var confirmed = false
        compose.setContent {
            ImtwolTheme {
                FavoriteAddContent(
                    uiState = state.value,
                    onIntent = { intent ->
                        when (intent) {
                            FavoriteAddIntent.ClickScheduleTime -> {
                                state.value = state.value.copy(activeDialog = FavoriteAddDialog.TimePicker)
                            }

                            is FavoriteAddIntent.ConfirmScheduleTime -> {
                                confirmed = true
                                state.value =
                                    state.value.copy(
                                        scheduleHour = intent.hour,
                                        scheduleMinute = intent.minute,
                                        activeDialog = null,
                                    )
                            }

                            FavoriteAddIntent.DismissDialog -> {
                                state.value = state.value.copy(activeDialog = null)
                            }

                            else -> {
                                // Ignore unhandled intents in this UI test.
                            }
                        }
                    },
                    snackbarHostState = remember { SnackbarHostState() },
                    is24HourFormat = true,
                )
            }
        }

        compose
            .onNodeWithContentDescription(context().getString(R.string.favorite_add_schedule_time_cd, "09:00"))
            .performScrollTo()
            .performClick()
        compose.onNodeWithText(text(R.string.favorite_add_schedule_time_picker_title)).assertIsDisplayed()
        compose.onNodeWithText(text(R.string.favorite_add_schedule_time_picker_confirm)).performClick()
        compose.runOnIdle {
            assertTrue(confirmed)
        }
    }

    @Test
    fun showsExactAlarmWarningBannerAndHidesWhenDisabled() {
        val state =
            mutableStateOf(
                FavoriteAddUiState(
                    hasConfiguredSchedule = true,
                    isScheduleEnabled = true,
                    canScheduleExactAlarms = false,
                ),
            )
        var openSettingsClicks = 0
        compose.setContent {
            ImtwolTheme {
                FavoriteAddContent(
                    uiState = state.value,
                    onIntent = { intent ->
                        when (intent) {
                            FavoriteAddIntent.ClickOpenExactAlarmSettings -> {
                                openSettingsClicks += 1
                            }

                            is FavoriteAddIntent.ToggleScheduleEnabled -> {
                                state.value = state.value.copy(isScheduleEnabled = intent.enabled)
                            }

                            else -> {
                                // Ignore unhandled intents in this UI test.
                            }
                        }
                    },
                    snackbarHostState = remember { SnackbarHostState() },
                    is24HourFormat = true,
                )
            }
        }

        compose
            .onNodeWithText(text(R.string.favorite_add_schedule_exact_alarm_banner_title))
            .performScrollTo()
            .assertIsDisplayed()
        compose.onNodeWithText(text(R.string.action_open_settings)).performScrollTo().performClick()
        compose.runOnIdle { assertEquals(1, openSettingsClicks) }

        compose.onNodeWithText(text(R.string.favorite_add_schedule_title)).performScrollTo().performClick()
        compose.onNodeWithText(text(R.string.favorite_add_schedule_exact_alarm_banner_title)).assertDoesNotExist()
    }

    @Test
    fun disablesScheduleSwitchInTemporaryMode() {
        compose.setContent {
            ImtwolTheme {
                FavoriteAddContent(
                    uiState =
                        FavoriteAddUiState(
                            isTemporaryMode = true,
                        ),
                    onIntent = {},
                    snackbarHostState = remember { SnackbarHostState() },
                    is24HourFormat = true,
                )
            }
        }

        compose
            .onNodeWithText(text(R.string.favorite_add_schedule_title))
            .performScrollTo()
            .assertIsNotEnabled()
    }

    private fun context() = InstrumentationRegistry.getInstrumentation().targetContext

    private fun text(resId: Int): String = context().getString(resId)
}
