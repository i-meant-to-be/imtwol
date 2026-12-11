package com.imeanttobe.wol.navigation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import com.imeanttobe.wol.R
import com.imeanttobe.wol.feature.common.UiText
import com.imeanttobe.wol.feature.common.asString
import com.imeanttobe.wol.feature.component.ImtwolBrandText
import com.imeanttobe.wol.feature.splash.SplashScreen

@Composable
fun ImtwolNavDisplay(
    modifier: Modifier = Modifier,
) {
    val backStack = rememberNavBackStack(ImtwolRoute.Splash)
    var pendingMainSnackbarMessage by remember { mutableStateOf<UiText?>(null) }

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
                MainPlaceholderEntry(
                    initialSnackbarMessage = pendingMainSnackbarMessage,
                    onInitialSnackbarConsumed = { pendingMainSnackbarMessage = null },
                    onNavigateToFavoriteAdd = { favoriteId ->
                        backStack.navigateToFavoriteAdd(favoriteId)
                    },
                )
            }
            entry<ImtwolRoute.FavoriteAdd> { route ->
                FavoriteAddPlaceholderEntry(
                    favoriteId = route.favoriteId,
                    onNavigateBack = { backStack.navigateBack() },
                )
            }
        },
    )
}

@Composable
private fun MainPlaceholderEntry(
    initialSnackbarMessage: UiText?,
    onInitialSnackbarConsumed: () -> Unit,
    onNavigateToFavoriteAdd: (favoriteId: String?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current
    val currentOnInitialSnackbarConsumed by rememberUpdatedState(onInitialSnackbarConsumed)

    LaunchedEffect(initialSnackbarMessage) {
        val message = initialSnackbarMessage ?: return@LaunchedEffect
        try {
            snackbarHostState.showSnackbar(message.asString(context))
        } finally {
            currentOnInitialSnackbarConsumed()
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            ImtwolBrandText(style = MaterialTheme.typography.titleLarge)
            Button(onClick = { onNavigateToFavoriteAdd(null) }) {
                Text(
                    text = stringResource(R.string.placeholder_add_favorite),
                    style = MaterialTheme.typography.labelLarge,
                )
            }
            OutlinedButton(onClick = { onNavigateToFavoriteAdd("preview-favorite-id") }) {
                Text(
                    text = stringResource(R.string.placeholder_check_edit_favorite),
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }
    }
}

@Composable
private fun FavoriteAddPlaceholderEntry(
    favoriteId: String?,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val titleResId = if (favoriteId == null) {
        R.string.placeholder_add_favorite
    } else {
        R.string.placeholder_edit_favorite
    }
    Scaffold(modifier = modifier.fillMaxSize()) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = stringResource(titleResId),
                style = MaterialTheme.typography.titleLarge,
            )
            if (favoriteId != null) {
                Text(
                    text = favoriteId,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            OutlinedButton(onClick = onNavigateBack) {
                Text(
                    text = stringResource(R.string.placeholder_back),
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }
    }
}
