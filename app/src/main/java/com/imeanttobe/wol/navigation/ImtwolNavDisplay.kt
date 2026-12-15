package com.imeanttobe.wol.navigation

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import com.imeanttobe.wol.BuildConfig
import com.imeanttobe.wol.feature.common.UiText
import com.imeanttobe.wol.feature.favoriteadd.FavoriteAddScreen
import com.imeanttobe.wol.feature.main.MainScreen
import com.imeanttobe.wol.feature.splash.SplashScreen

@Composable
fun ImtwolNavDisplay(
    modifier: Modifier = Modifier,
) {
    val backStack = rememberNavBackStack(
        configuration = ImtwolNavSavedStateConfiguration,
        ImtwolRoute.Splash,
    )
    var pendingMainSnackbarMessage by remember { mutableStateOf<UiText?>(null) }
    var pendingFocusHistoryFavorites by remember { mutableStateOf(false) }

    NavDisplay(
        backStack = backStack,
        modifier = modifier.fillMaxSize(),
        onBack = { backStack.navigateBack() },
        entryDecorators = listOf(
            rememberSaveableStateHolderNavEntryDecorator(),
            rememberViewModelStoreNavEntryDecorator(),
        ),
        entryProvider = entryProvider {
            entry<ImtwolRoute.Splash> {
                SplashScreen(
                    onNavigateToMain = { initialSnackbarMessage ->
                        pendingMainSnackbarMessage = initialSnackbarMessage
                        backStack.replaceWithMain()
                    },
                )
            }
            entry<ImtwolRoute.Main> {
                MainScreen(
                    initialSnackbarMessage = pendingMainSnackbarMessage,
                    onInitialSnackbarConsumed = { pendingMainSnackbarMessage = null },
                    appVersionName = BuildConfig.VERSION_NAME,
                    shouldFocusHistoryFavorites = pendingFocusHistoryFavorites,
                    onFocusHistoryFavoritesConsumed = { pendingFocusHistoryFavorites = false },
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
                        pendingFocusHistoryFavorites = true
                        backStack.navigateBack()
                    },
                )
            }
        },
    )
}
