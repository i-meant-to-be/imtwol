package com.imeanttobe.wol.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import com.imeanttobe.wol.BuildConfig
import com.imeanttobe.wol.feature.common.UiText
import com.imeanttobe.wol.feature.favoriteadd.FavoriteAddScreen
import com.imeanttobe.wol.feature.main.HistorySegment
import com.imeanttobe.wol.feature.main.MainScreen
import com.imeanttobe.wol.feature.theme.ImtwolTheme

@Composable
fun ImtwolNavDisplay(
    modifier: Modifier = Modifier,
    shouldOpenRecentHistory: Boolean = false,
    onOpenRecentHistoryConsumed: () -> Unit = {},
    initialSnackbarMessage: UiText? = null,
    onInitialSnackbarConsumed: () -> Unit = {},
    adBannerContent: @Composable (Boolean) -> Unit = {},
    isAdPrivacyOptionsRequired: Boolean = false,
    onClickAdPrivacyOptions: () -> Unit = {},
) {
    val backStack =
        rememberNavBackStack(
            configuration = ImtwolNavSavedStateConfiguration,
            ImtwolRoute.Main,
        )
    var pendingMainSnackbarMessage by remember { mutableStateOf(initialSnackbarMessage) }
    var pendingHistoryFocusSegment by rememberSaveable { mutableStateOf<HistorySegment?>(null) }
    val currentOnInitialSnackbarConsumed by rememberUpdatedState(onInitialSnackbarConsumed)
    val currentOnOpenRecentHistoryConsumed by rememberUpdatedState(onOpenRecentHistoryConsumed)
    val layoutDirection = LocalLayoutDirection.current

    LaunchedEffect(initialSnackbarMessage) {
        if (initialSnackbarMessage != null) {
            pendingMainSnackbarMessage = initialSnackbarMessage
            currentOnInitialSnackbarConsumed()
        }
    }

    LaunchedEffect(shouldOpenRecentHistory) {
        if (shouldOpenRecentHistory) {
            backStack.clearToMain()
            pendingHistoryFocusSegment = HistorySegment.RECENT_HISTORIES
            currentOnOpenRecentHistoryConsumed()
        }
    }

    NavDisplay(
        backStack = backStack,
        modifier =
            modifier
                .fillMaxSize()
                .background(ImtwolTheme.colors.background),
        onBack = { backStack.navigateBack() },
        transitionSpec = { sharedAxisXPushTransition(layoutDirection) },
        popTransitionSpec = { sharedAxisXPopTransition(layoutDirection) },
        predictivePopTransitionSpec = { sharedAxisXPredictivePopTransition(layoutDirection) },
        entryDecorators =
            listOf(
                rememberSaveableStateHolderNavEntryDecorator(),
                rememberViewModelStoreNavEntryDecorator(),
            ),
        entryProvider =
            entryProvider {
                entry<ImtwolRoute.Main> {
                    MainScreen(
                        initialSnackbarMessage = pendingMainSnackbarMessage,
                        onInitialSnackbarConsumed = { pendingMainSnackbarMessage = null },
                        appVersionName = BuildConfig.VERSION_NAME,
                        adBannerContent = adBannerContent,
                        isAdPrivacyOptionsRequired = isAdPrivacyOptionsRequired,
                        onClickAdPrivacyOptions = onClickAdPrivacyOptions,
                        pendingHistoryFocusSegment = pendingHistoryFocusSegment,
                        onHistoryFocusSegmentConsumed = { pendingHistoryFocusSegment = null },
                        onNavigateToFavoriteAdd = { favoriteId ->
                            backStack.navigateToFavoriteAdd(favoriteId)
                        },
                    )
                }
                entry<ImtwolRoute.FavoriteAdd> { route ->
                    FavoriteAddScreen(
                        favoriteId = route.favoriteId,
                        onNavigateBack = { backStack.navigateBack() },
                        onSaved = { savedMessage ->
                            pendingMainSnackbarMessage = savedMessage
                            pendingHistoryFocusSegment = HistorySegment.FAVORITES
                            backStack.navigateBack()
                        },
                    )
                }
            },
    )
}
