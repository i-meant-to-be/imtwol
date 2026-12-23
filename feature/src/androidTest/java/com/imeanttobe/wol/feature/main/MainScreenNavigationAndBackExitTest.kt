package com.imeanttobe.wol.feature.main

import androidx.activity.OnBackPressedDispatcher
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.imeanttobe.wol.feature.R
import com.imeanttobe.wol.feature.component.IMTWOL_SNACKBAR_MESSAGE_TAG
import com.imeanttobe.wol.feature.component.IMTWOL_SNACKBAR_SURFACE_TAG
import com.imeanttobe.wol.feature.theme.ImtwolTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MainScreenNavigationAndBackExitTest {
    @get:Rule
    val compose = createComposeRule()

    private lateinit var pagerState: PagerState
    private lateinit var snackbarHostState: SnackbarHostState
    private lateinit var scope: CoroutineScope
    private lateinit var backDispatcher: OnBackPressedDispatcher
    private var outerBackCount = 0

    @Test
    fun swipingHorizontallySwitchesTabsWithTopBarTitle() {
        setMainContent()

        compose
            .onNodeWithTag("${MAIN_TOP_BAR_TITLE_TAG_PREFIX}${MainTab.CONNECT.name}")
            .assertIsDisplayed()

        compose.onNodeWithTag(MAIN_PAGER_TEST_TAG).performTouchInput { swipeLeft() }
        compose.waitForIdle()
        assertEquals(MainTab.HISTORY.ordinal, pagerState.currentPage)
        compose
            .onNodeWithTag("${MAIN_TOP_BAR_TITLE_TAG_PREFIX}${MainTab.HISTORY.name}")
            .assertIsDisplayed()

        compose.onNodeWithTag(MAIN_PAGER_TEST_TAG).performTouchInput { swipeLeft() }
        compose.waitForIdle()
        assertEquals(MainTab.SETTINGS.ordinal, pagerState.currentPage)
        compose
            .onNodeWithTag("${MAIN_TOP_BAR_TITLE_TAG_PREFIX}${MainTab.SETTINGS.name}")
            .assertIsDisplayed()

        compose.onNodeWithTag(MAIN_PAGER_TEST_TAG).performTouchInput { swipeRight() }
        compose.waitForIdle()
        assertEquals(MainTab.HISTORY.ordinal, pagerState.currentPage)
        compose
            .onNodeWithTag("${MAIN_TOP_BAR_TITLE_TAG_PREFIX}${MainTab.HISTORY.name}")
            .assertIsDisplayed()
    }

    @Test
    fun clickingBottomNavigationTabsSwitchesImmediatelyIncludingNonAdjacentTabs() {
        setMainContent()
        val context = InstrumentationRegistry.getInstrumentation().targetContext

        compose
            .onNodeWithContentDescription(context.getString(MainTab.SETTINGS.labelResId))
            .performClick()
        compose.waitForIdle()
        assertEquals(MainTab.SETTINGS.ordinal, pagerState.currentPage)
        compose
            .onNodeWithTag("${MAIN_TOP_BAR_TITLE_TAG_PREFIX}${MainTab.SETTINGS.name}")
            .assertIsDisplayed()

        compose
            .onNodeWithContentDescription(context.getString(MainTab.CONNECT.labelResId))
            .performClick()
        compose.waitForIdle()
        assertEquals(MainTab.CONNECT.ordinal, pagerState.currentPage)
        compose
            .onNodeWithTag("${MAIN_TOP_BAR_TITLE_TAG_PREFIX}${MainTab.CONNECT.name}")
            .assertIsDisplayed()
    }

    @Test
    fun doubleBackPressShowsPromptResetsAfterThreeSecondsAndExitsOnSecondPress() {
        setMainContent(initialTab = MainTab.SETTINGS)

        compose.mainClock.autoAdvance = false
        try {
            // First back press on non-default tab arms exit and displays prompt snackbar.
            compose.runOnUiThread { backDispatcher.onBackPressed() }
            compose.mainClock.advanceTimeBy(100L)
            assertEquals(0, outerBackCount)
            compose.onNodeWithTag(IMTWOL_SNACKBAR_MESSAGE_TAG).assertIsDisplayed()

            // After 3 seconds, armed state resets and prompt snackbar disappears.
            compose.mainClock.advanceTimeBy(BACK_EXIT_RESET_DELAY_MILLIS)
            compose.onNodeWithTag(IMTWOL_SNACKBAR_SURFACE_TAG).assertDoesNotExist()

            // Next back press arms exit again instead of exiting immediately.
            compose.runOnUiThread { backDispatcher.onBackPressed() }
            compose.mainClock.advanceTimeBy(100L)
            assertEquals(0, outerBackCount)
            compose.onNodeWithTag(IMTWOL_SNACKBAR_MESSAGE_TAG).assertIsDisplayed()

            // Second back press within 3 seconds passes through to system exit.
            compose.mainClock.advanceTimeBy(500L)
            compose.runOnUiThread { backDispatcher.onBackPressed() }
            compose.mainClock.advanceTimeBy(100L)
            assertEquals(1, outerBackCount)
        } finally {
            compose.mainClock.autoAdvance = true
        }
    }

    @Test
    fun swipingSnackbarDismissesWithoutChangingSelectedTab() {
        setMainContent(initialTab = MainTab.CONNECT)
        val context = InstrumentationRegistry.getInstrumentation().targetContext

        compose.runOnIdle {
            scope.launch {
                snackbarHostState.showSnackbar(
                    message = context.getString(R.string.wol_send_success),
                    duration = SnackbarDuration.Indefinite,
                )
            }
        }
        compose.waitForIdle()

        compose.onNodeWithTag(IMTWOL_SNACKBAR_SURFACE_TAG).assertIsDisplayed()
        compose.onNodeWithTag(IMTWOL_SNACKBAR_SURFACE_TAG).performTouchInput { swipeLeft() }
        compose.waitForIdle()

        compose.onNodeWithTag(IMTWOL_SNACKBAR_SURFACE_TAG).assertDoesNotExist()
        assertEquals(MainTab.CONNECT.ordinal, pagerState.currentPage)
    }

    private fun setMainContent(initialTab: MainTab = MainTab.CONNECT) {
        outerBackCount = 0
        compose.setContent {
            scope = rememberCoroutineScope()
            pagerState =
                rememberPagerState(initialPage = initialTab.ordinal) {
                    MainTab.entries.size
                }
            snackbarHostState = remember { SnackbarHostState() }
            backDispatcher = checkNotNull(LocalOnBackPressedDispatcherOwner.current).onBackPressedDispatcher

            ImtwolTheme {
                BackHandler {
                    outerBackCount += 1
                }
                MainContent(
                    pagerState = pagerState,
                    onSelectTab = { tab ->
                        scope.launch {
                            pagerState.scrollToPage(tab.ordinal)
                        }
                    },
                    snackbarHostState = snackbarHostState,
                    connectContent = {
                        Box(modifier = Modifier.fillMaxSize().testTag("stub_connect")) {
                            Text(text = "Connect")
                        }
                    },
                    historyContent = {
                        Box(modifier = Modifier.fillMaxSize().testTag("stub_history")) {
                            Text(text = "History")
                        }
                    },
                    settingsContent = {
                        Box(modifier = Modifier.fillMaxSize().testTag("stub_settings")) {
                            Text(text = "Settings")
                        }
                    },
                )
            }
        }
        compose.waitForIdle()
    }
}
