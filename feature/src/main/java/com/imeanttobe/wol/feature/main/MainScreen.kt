package com.imeanttobe.wol.feature.main

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.imeanttobe.wol.domain.model.Favorite
import com.imeanttobe.wol.domain.model.TargetHost
import com.imeanttobe.wol.domain.model.ThemeMode
import com.imeanttobe.wol.domain.model.WolTarget
import com.imeanttobe.wol.feature.R
import com.imeanttobe.wol.feature.common.UiText
import com.imeanttobe.wol.feature.common.asString
import com.imeanttobe.wol.feature.theme.ImtwolTheme

@Composable
fun MainScreen(
    initialSnackbarMessage: UiText?,
    onInitialSnackbarConsumed: () -> Unit,
    @Suppress("UNUSED_PARAMETER")
    onNavigateToFavoriteAdd: (favoriteId: String?) -> Unit,
    modifier: Modifier = Modifier,
) {
    var selectedTab by rememberSaveable { mutableStateOf(MainTab.CONNECT) }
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

    MainContent(
        selectedTab = selectedTab,
        onSelectTab = { selectedTab = it },
        snackbarHostState = snackbarHostState,
        connectContent = {
            ConnectTab(
                onShowSnackbar = { message ->
                    snackbarHostState.showSnackbar(message.asString(context))
                },
            )
        },
        historyContent = {
            TabPlaceholderContent(
                description = stringResource(R.string.history_placeholder_description),
            )
        },
        settingsContent = {
            TabPlaceholderContent(
                description = stringResource(R.string.settings_placeholder_description),
            )
        },
        modifier = modifier,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainContent(
    selectedTab: MainTab,
    onSelectTab: (MainTab) -> Unit,
    snackbarHostState: SnackbarHostState,
    connectContent: @Composable () -> Unit,
    historyContent: @Composable () -> Unit,
    settingsContent: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = stringResource(id = selectedTab.titleResId),
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 1,
                    )
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    scrolledContainerColor = MaterialTheme.colorScheme.background,
                ),
            )
        },
        snackbarHost = {
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier.padding(bottom = 8.dp),
            )
        },
        bottomBar = {
            MainFloatingNavigationBar(
                selectedTab = selectedTab,
                onSelectTab = onSelectTab,
            )
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding)
                .imePadding(),
        ) {
            when (selectedTab) {
                MainTab.CONNECT -> connectContent()
                MainTab.HISTORY -> historyContent()
                MainTab.SETTINGS -> settingsContent()
            }
        }
    }
}

@Composable
private fun TabPlaceholderContent(
    description: String,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = description,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

private val MainPreviewFavorite = Favorite(
    id = "preview-fav-1",
    target = WolTarget(
        macAddress = "AA:BB:CC:DD:EE:FF",
        host = TargetHost.Broadcast,
        port = 9,
    ),
    alias = "Home desktop",
    createdAtEpochMillis = 1_000L,
)

@Preview(name = "Main Connect Light (EN)", locale = "en", showBackground = true)
@Preview(name = "Main Connect Light (KO)", locale = "ko", showBackground = true)
@Composable
private fun MainContentConnectLightPreview() {
    ImtwolTheme(themeMode = ThemeMode.LIGHT) {
        MainContent(
            selectedTab = MainTab.CONNECT,
            onSelectTab = {},
            snackbarHostState = remember { SnackbarHostState() },
            connectContent = {
                ConnectContent(
                    uiState = ConnectUiState(
                        mode = ConnectInputMode.FAVORITE,
                        favorites = listOf(MainPreviewFavorite),
                        selectedFavoriteId = MainPreviewFavorite.id,
                    ),
                    onIntent = {},
                )
            },
            historyContent = {},
            settingsContent = {},
        )
    }
}

@Preview(name = "Main Connect Dark (KO)", locale = "ko", showBackground = true)
@Composable
private fun MainContentConnectDarkPreview() {
    ImtwolTheme(themeMode = ThemeMode.DARK) {
        MainContent(
            selectedTab = MainTab.CONNECT,
            onSelectTab = {},
            snackbarHostState = remember { SnackbarHostState() },
            connectContent = {
                ConnectContent(
                    uiState = ConnectUiState(
                        mode = ConnectInputMode.DIRECT_INPUT,
                        macInput = "AA:BB:CC:DD:EE:FF",
                    ),
                    onIntent = {},
                )
            },
            historyContent = {},
            settingsContent = {},
        )
    }
}
