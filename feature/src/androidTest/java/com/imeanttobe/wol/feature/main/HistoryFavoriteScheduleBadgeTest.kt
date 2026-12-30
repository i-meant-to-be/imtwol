package com.imeanttobe.wol.feature.main

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.imeanttobe.wol.domain.model.Favorite
import com.imeanttobe.wol.domain.model.FavoriteSchedule
import com.imeanttobe.wol.domain.model.SendHistory
import com.imeanttobe.wol.domain.model.TargetHost
import com.imeanttobe.wol.domain.model.WolTarget
import com.imeanttobe.wol.feature.R
import com.imeanttobe.wol.feature.theme.ImtwolTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class HistoryFavoriteScheduleBadgeTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun displaysSummaryBadgeOnlyForActiveScheduledFavorites() {
        val scheduledFavorite =
            Favorite(
                id = "fav-scheduled",
                target = WolTarget("AA:BB:CC:DD:EE:01", TargetHost.Broadcast, 9),
                alias = "Main PC",
                createdAtEpochMillis = 1_000L,
                schedule = FavoriteSchedule.defaultEnabled(),
            )
        val disabledScheduleFavorite =
            Favorite(
                id = "fav-disabled",
                target = WolTarget("AA:BB:CC:DD:EE:02", TargetHost.Broadcast, 9),
                alias = "Lab PC",
                createdAtEpochMillis = 2_000L,
                schedule =
                    FavoriteSchedule(
                        enabled = false,
                        hour = 7,
                        minute = 30,
                        daysOfWeek = FavoriteSchedule.ALL_DAYS,
                    ),
            )
        val expectedSummary =
            context().getString(
                R.string.favorite_schedule_summary_format,
                "09:00",
                text(R.string.schedule_days_every_day),
            )
        val disabledSummary =
            context().getString(
                R.string.favorite_schedule_summary_format,
                "07:30",
                text(R.string.schedule_days_every_day),
            )

        compose.setContent {
            ImtwolTheme {
                HistoryContent(
                    uiState =
                        HistoryUiState(
                            selectedSegment = HistorySegment.FAVORITES,
                            favorites = listOf(scheduledFavorite, disabledScheduleFavorite),
                            favoriteTargets = setOf(scheduledFavorite.target, disabledScheduleFavorite.target),
                            canScheduleExactAlarms = true,
                        ),
                    onIntent = {},
                    is24HourFormat = true,
                )
            }
        }

        compose
            .onNodeWithContentDescription(context().getString(R.string.favorite_schedule_summary_cd, expectedSummary))
            .assertIsDisplayed()
        compose
            .onNodeWithContentDescription(context().getString(R.string.favorite_schedule_summary_cd, disabledSummary))
            .assertDoesNotExist()
        compose.onNodeWithText(text(R.string.favorite_schedule_permission_required_badge)).assertDoesNotExist()
    }

    @Test
    fun displaysPermissionRequiredBadgeWhenExactAlarmPermissionIsRevoked() {
        val scheduledFavorite =
            Favorite(
                id = "fav-scheduled",
                target = WolTarget("AA:BB:CC:DD:EE:01", TargetHost.Broadcast, 9),
                alias = "Main PC",
                createdAtEpochMillis = 1_000L,
                schedule = FavoriteSchedule.defaultEnabled(),
            )

        compose.setContent {
            ImtwolTheme {
                HistoryContent(
                    uiState =
                        HistoryUiState(
                            selectedSegment = HistorySegment.FAVORITES,
                            favorites = listOf(scheduledFavorite),
                            favoriteTargets = setOf(scheduledFavorite.target),
                            canScheduleExactAlarms = false,
                        ),
                    onIntent = {},
                    is24HourFormat = true,
                )
            }
        }

        compose.onNodeWithText(text(R.string.favorite_schedule_permission_required_badge)).assertIsDisplayed()
    }

    @Test
    fun hidesScheduleBadgesInRecentHistoriesSegment() {
        val scheduledFavorite =
            Favorite(
                id = "fav-scheduled",
                target = WolTarget("AA:BB:CC:DD:EE:01", TargetHost.Broadcast, 9),
                alias = "Main PC",
                createdAtEpochMillis = 1_000L,
                schedule = FavoriteSchedule.defaultEnabled(),
            )
        val history =
            SendHistory(
                id = "hist-1",
                target = scheduledFavorite.target,
                alias = "Main PC",
                sentAtEpochMillis = 1_765_700_000_000L,
            )
        val expectedSummary =
            context().getString(
                R.string.favorite_schedule_summary_format,
                "09:00",
                text(R.string.schedule_days_every_day),
            )

        compose.setContent {
            ImtwolTheme {
                HistoryContent(
                    uiState =
                        HistoryUiState(
                            selectedSegment = HistorySegment.RECENT_HISTORIES,
                            favorites = listOf(scheduledFavorite),
                            favoriteTargets = setOf(scheduledFavorite.target),
                            histories = listOf(history),
                            canScheduleExactAlarms = false,
                        ),
                    onIntent = {},
                    is24HourFormat = true,
                )
            }
        }

        compose
            .onNodeWithContentDescription(context().getString(R.string.favorite_schedule_summary_cd, expectedSummary))
            .assertDoesNotExist()
        compose.onNodeWithText(text(R.string.favorite_schedule_permission_required_badge)).assertDoesNotExist()
    }

    private fun context() = InstrumentationRegistry.getInstrumentation().targetContext

    private fun text(resId: Int): String = context().getString(resId)
}
