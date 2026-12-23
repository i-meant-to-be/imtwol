package com.imeanttobe.wol.feature.main

import android.content.ActivityNotFoundException
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.imeanttobe.wol.domain.model.AppLanguage
import com.imeanttobe.wol.domain.model.Favorite
import com.imeanttobe.wol.domain.model.TargetHost
import com.imeanttobe.wol.domain.model.ThemeMode
import com.imeanttobe.wol.domain.model.WolTarget
import com.imeanttobe.wol.feature.common.FavoriteBackupFileContract
import com.imeanttobe.wol.feature.common.UiText
import com.imeanttobe.wol.feature.common.asString
import com.imeanttobe.wol.feature.component.ImtwolSnackbarHost
import com.imeanttobe.wol.feature.theme.ImtwolTheme
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

@Composable
fun MainScreen(
    initialSnackbarMessage: UiText?,
    onInitialSnackbarConsumed: () -> Unit,
    onNavigateToFavoriteAdd: (favoriteId: String?) -> Unit,
    appVersionName: String,
    modifier: Modifier = Modifier,
    shouldFocusHistoryFavorites: Boolean = false,
    onFocusHistoryFavoritesConsumed: () -> Unit = {},
    favoriteTransferViewModel: FavoriteTransferViewModel = hiltViewModel(),
) {
    var selectedTab by rememberSaveable { mutableStateOf(MainTab.CONNECT) }
    var focusFavoritesRequestId by rememberSaveable { mutableIntStateOf(0) }
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current
    val transferUiState by favoriteTransferViewModel.uiState.collectAsStateWithLifecycle()
    val currentOnInitialSnackbarConsumed by rememberUpdatedState(onInitialSnackbarConsumed)
    val currentOnFocusHistoryFavoritesConsumed by rememberUpdatedState(onFocusHistoryFavoritesConsumed)

    val exportLauncher =
        rememberLauncherForActivityResult(
            contract = ActivityResultContracts.CreateDocument(FavoriteBackupFileContract.EXPORT_MIME_TYPE),
        ) { uri ->
            uri?.let { favoriteTransferViewModel.onIntent(FavoriteTransferIntent.ExportToUri(it.toString())) }
        }
    val importLauncher =
        rememberLauncherForActivityResult(
            contract = ActivityResultContracts.OpenDocument(),
        ) { uri ->
            uri?.let { favoriteTransferViewModel.onIntent(FavoriteTransferIntent.ImportFromUri(it.toString())) }
        }

    LaunchedEffect(favoriteTransferViewModel) {
        var snackbarJob: Job? = null
        favoriteTransferViewModel.effect.collect { effect ->
            when (effect) {
                is FavoriteTransferEffect.ShowSnackbar -> {
                    snackbarJob?.cancel()
                    snackbarJob =
                        launch {
                            snackbarHostState.currentSnackbarData?.dismiss()
                            snackbarHostState.showSnackbar(effect.message.asString(context))
                        }
                }

                is FavoriteTransferEffect.LaunchExportPicker -> {
                    try {
                        exportLauncher.launch(effect.suggestedFileName)
                    } catch (_: ActivityNotFoundException) {
                        favoriteTransferViewModel.onIntent(FavoriteTransferIntent.OnPickerUnavailable)
                    }
                }

                FavoriteTransferEffect.LaunchImportPicker -> {
                    try {
                        importLauncher.launch(FavoriteBackupFileContract.IMPORT_MIME_TYPES)
                    } catch (_: ActivityNotFoundException) {
                        favoriteTransferViewModel.onIntent(FavoriteTransferIntent.OnPickerUnavailable)
                    }
                }
            }
        }
    }

    LaunchedEffect(shouldFocusHistoryFavorites) {
        if (shouldFocusHistoryFavorites) {
            selectedTab = MainTab.HISTORY
            focusFavoritesRequestId += 1
            currentOnFocusHistoryFavoritesConsumed()
        }
    }

    LaunchedEffect(initialSnackbarMessage) {
        val message = initialSnackbarMessage ?: return@LaunchedEffect
        try {
            snackbarHostState.currentSnackbarData?.dismiss()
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
                onShowSnackbar = { message, actionLabel ->
                    snackbarHostState.currentSnackbarData?.dismiss()
                    snackbarHostState.showSnackbar(
                        message = message.asString(context),
                        actionLabel = actionLabel?.asString(context),
                        duration =
                            if (actionLabel != null) {
                                SnackbarDuration.Long
                            } else {
                                SnackbarDuration.Short
                            },
                    )
                },
            )
        },
        historyContent = {
            HistoryTab(
                onShowSnackbar = { message, actionLabel ->
                    snackbarHostState.currentSnackbarData?.dismiss()
                    snackbarHostState.showSnackbar(
                        message = message.asString(context),
                        actionLabel = actionLabel?.asString(context),
                        duration =
                            if (actionLabel != null) {
                                SnackbarDuration.Long
                            } else {
                                SnackbarDuration.Short
                            },
                    )
                },
                onNavigateToFavoriteAdd = onNavigateToFavoriteAdd,
                focusFavoritesRequestId = focusFavoritesRequestId,
                onFocusFavoritesConsumed = { focusFavoritesRequestId = 0 },
                isImportingFavorites = transferUiState.isImporting,
                isTransferringFavorites = transferUiState.isTransferring,
                onClickImportFavorites = {
                    favoriteTransferViewModel.onIntent(FavoriteTransferIntent.ClickImport)
                },
            )
        },
        settingsContent = {
            SettingsTab(
                appVersionName = appVersionName,
                onShowSnackbar = { message ->
                    snackbarHostState.currentSnackbarData?.dismiss()
                    snackbarHostState.showSnackbar(message.asString(context))
                },
                isExportingFavorites = transferUiState.isExporting,
                isImportingFavorites = transferUiState.isImporting,
                onClickExportFavorites = {
                    favoriteTransferViewModel.onIntent(FavoriteTransferIntent.ClickExport)
                },
                onClickImportFavorites = {
                    favoriteTransferViewModel.onIntent(FavoriteTransferIntent.ClickImport)
                },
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
        containerColor = ImtwolTheme.colors.background,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = stringResource(id = selectedTab.titleResId),
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 1,
                    )
                },
                colors =
                    TopAppBarDefaults.topAppBarColors(
                        containerColor = ImtwolTheme.colors.background,
                        scrolledContainerColor = ImtwolTheme.colors.background,
                        titleContentColor = ImtwolTheme.colors.onBackground,
                    ),
            )
        },
        snackbarHost = {
            ImtwolSnackbarHost(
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
            modifier =
                Modifier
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

private val MainPreviewFavorite =
    Favorite(
        id = "preview-fav-1",
        target =
            WolTarget(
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
                    uiState =
                        ConnectUiState(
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
                    uiState =
                        ConnectUiState(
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

@Preview(name = "Main History Light (KO)", locale = "ko", showBackground = true)
@Composable
private fun MainContentHistoryLightPreview() {
    ImtwolTheme(themeMode = ThemeMode.LIGHT) {
        MainContent(
            selectedTab = MainTab.HISTORY,
            onSelectTab = {},
            snackbarHostState = remember { SnackbarHostState() },
            connectContent = {},
            historyContent = {
                HistoryContent(
                    uiState =
                        HistoryUiState(
                            selectedSegment = HistorySegment.FAVORITES,
                            favorites = listOf(MainPreviewFavorite),
                            favoriteTargets = setOf(MainPreviewFavorite.target),
                        ),
                    onIntent = {},
                )
            },
            settingsContent = {},
        )
    }
}

@Preview(name = "Main Settings Light (KO)", locale = "ko", showBackground = true)
@Composable
private fun MainContentSettingsLightPreview() {
    ImtwolTheme(themeMode = ThemeMode.LIGHT) {
        MainContent(
            selectedTab = MainTab.SETTINGS,
            onSelectTab = {},
            snackbarHostState = remember { SnackbarHostState() },
            connectContent = {},
            historyContent = {},
            settingsContent = {
                SettingsContent(
                    uiState =
                        SettingsUiState(
                            themeMode = ThemeMode.SYSTEM,
                            appLanguage = AppLanguage.SYSTEM,
                            historyCount = 3,
                        ),
                    appVersionName = "1.0",
                    onIntent = {},
                )
            },
        )
    }
}
