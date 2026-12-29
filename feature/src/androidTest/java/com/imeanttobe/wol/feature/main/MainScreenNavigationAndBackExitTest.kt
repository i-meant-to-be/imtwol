package com.imeanttobe.wol.feature.main

import androidx.activity.OnBackPressedDispatcher
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.ForcedSize
import androidx.compose.ui.test.Locales
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.imeanttobe.wol.feature.R
import com.imeanttobe.wol.feature.component.IMTWOL_SNACKBAR_MESSAGE_TAG
import com.imeanttobe.wol.feature.component.IMTWOL_SNACKBAR_SURFACE_TAG
import com.imeanttobe.wol.feature.theme.ImtwolTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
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
        MainTab.entries.forEach { compose.onNode(hasTabLabel(it)).assertIsDisplayed() }
        compose.onNode(hasTabLabel(MainTab.CONNECT)).assertIsSelected()

        compose.onNode(hasTabLabel(MainTab.SETTINGS)).performClick().assertIsSelected()
        compose.waitForIdle()
        assertEquals(MainTab.SETTINGS.ordinal, pagerState.currentPage)
        compose
            .onNodeWithTag("${MAIN_TOP_BAR_TITLE_TAG_PREFIX}${MainTab.SETTINGS.name}")
            .assertIsDisplayed()

        compose.onNode(hasTabLabel(MainTab.CONNECT)).performClick().assertIsSelected()
        compose.waitForIdle()
        assertEquals(MainTab.CONNECT.ordinal, pagerState.currentPage)
        compose
            .onNodeWithTag("${MAIN_TOP_BAR_TITLE_TAG_PREFIX}${MainTab.CONNECT.name}")
            .assertIsDisplayed()
    }

    @Test
    fun settingsScrollsBehindNavigationAndItsLastRowCanBeTappedAboveIt() {
        var clickedSetting: SettingsIntent? = null
        compose.setContent {
            ImtwolTheme {
                MainContent(
                    pagerState = rememberPagerState(initialPage = MainTab.SETTINGS.ordinal) { MainTab.entries.size },
                    onSelectTab = {},
                    snackbarHostState = remember { SnackbarHostState() },
                    connectContent = {},
                    historyContent = {},
                    settingsContent = { bottomOverlayPadding ->
                        SettingsContent(
                            uiState = SettingsUiState(),
                            appVersionName = "1.0",
                            onIntent = { clickedSetting = it },
                            modifier = Modifier.testTag("settings_scroll"),
                            bottomOverlayPadding = bottomOverlayPadding,
                        )
                    },
                    modifier = Modifier.height(400.dp),
                    enableDoubleBackExit = false,
                )
            }
        }

        val navigationTop = compose.onNode(hasTabLabel(MainTab.SETTINGS)).getUnclippedBoundsInRoot().top
        val settings = compose.onNodeWithTag("settings_scroll")
        assertTrue(settings.getUnclippedBoundsInRoot().bottom > navigationTop)

        settings.performSemanticsAction(SemanticsActions.ScrollBy) { it(0f, 10_000f) }
        val title =
            InstrumentationRegistry.getInstrumentation().targetContext.getString(
                R.string.settings_licenses_title,
            )
        val finalRow = compose.onNodeWithText(title)
        finalRow.assertIsDisplayed()
        assertTrue(finalRow.getUnclippedBoundsInRoot().bottom < navigationTop)
        finalRow.performTouchInput { click() }

        compose.runOnIdle { assertEquals(SettingsIntent.ClickOpenSourceLicenses, clickedSetting) }
    }

    @Test
    fun koreanNavigationTabsHaveAtLeast80DpOfTouchWidthWhenSpaceAllows() {
        compose.setContent {
            DeviceConfigurationOverride(DeviceConfigurationOverride.ForcedSize(DpSize(360.dp, 600.dp))) {
                DeviceConfigurationOverride(DeviceConfigurationOverride.Locales(LocaleList("ko"))) {
                    ImtwolTheme {
                        MainFloatingNavigationBar(selectedTab = MainTab.CONNECT, onSelectTab = {})
                    }
                }
            }
        }

        val tabs = compose.onAllNodes(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab))
        tabs.assertCountEquals(MainTab.entries.size)
        MainTab.entries.indices.forEach { tabs[it].assertWidthIsAtLeast(80.dp) }
    }

    @Test
    fun narrowNavigationBarEllipsizesLargeLabelsWhileExposingFullTabNames() {
        compose.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale = 2f)) {
                ImtwolTheme {
                    Box(modifier = Modifier.width(200.dp)) {
                        MainFloatingNavigationBar(selectedTab = MainTab.CONNECT, onSelectTab = {})
                    }
                }
            }
        }

        compose.onNode(hasTabLabel(MainTab.CONNECT)).assertIsSelected()
        val labelLayouts =
            MainTab.entries.map { tab ->
                val layouts = mutableListOf<TextLayoutResult>()
                compose
                    .onNode(hasTabLabel(tab))
                    .assertIsDisplayed()
                    .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
                layouts.single()
            }
        assertTrue(labelLayouts.all { it.lineCount == 1 })
        assertTrue(labelLayouts.any { it.isLineEllipsized(0) })
    }

    @Test
    fun doubleBackPressShowsPromptResetsAfterThreeSecondsAndExitsOnSecondPress() {
        setMainContent(initialTab = MainTab.SETTINGS)

        // First back press on non-default tab arms exit and displays prompt snackbar.
        compose.runOnUiThread { backDispatcher.onBackPressed() }
        compose.waitForIdle()
        assertEquals(0, outerBackCount)
        compose.onNodeWithTag(IMTWOL_SNACKBAR_MESSAGE_TAG).assertIsDisplayed()

        // After 3 seconds (real coroutine delay), armed state resets and prompt snackbar disappears.
        compose.waitUntil(timeoutMillis = BACK_EXIT_RESET_DELAY_MILLIS + 3_000L) {
            compose
                .onAllNodesWithTag(IMTWOL_SNACKBAR_SURFACE_TAG)
                .fetchSemanticsNodes()
                .isEmpty()
        }
        compose.onNodeWithTag(IMTWOL_SNACKBAR_SURFACE_TAG).assertDoesNotExist()

        // Next back press arms exit again instead of exiting immediately.
        compose.runOnUiThread { backDispatcher.onBackPressed() }
        compose.waitForIdle()
        assertEquals(0, outerBackCount)
        compose.onNodeWithTag(IMTWOL_SNACKBAR_MESSAGE_TAG).assertIsDisplayed()

        // Second back press within 3 seconds passes through to system exit.
        compose.runOnUiThread { backDispatcher.onBackPressed() }
        compose.waitForIdle()
        assertEquals(1, outerBackCount)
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

    private fun hasTabLabel(tab: MainTab): SemanticsMatcher {
        val label = InstrumentationRegistry.getInstrumentation().targetContext.getString(tab.labelResId)
        return SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab) and hasText(label)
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
