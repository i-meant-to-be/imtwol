package com.imeanttobe.wol.feature.main

import android.content.ActivityNotFoundException
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.imeanttobe.wol.domain.model.AppLanguage
import com.imeanttobe.wol.domain.model.Favorite
import com.imeanttobe.wol.domain.model.TargetHost
import com.imeanttobe.wol.domain.model.ThemeMode
import com.imeanttobe.wol.domain.model.WolTarget
import com.imeanttobe.wol.feature.R
import com.imeanttobe.wol.feature.common.FavoriteBackupFileContract
import com.imeanttobe.wol.feature.common.UiText
import com.imeanttobe.wol.feature.common.asString
import com.imeanttobe.wol.feature.component.ImtwolSnackbarHost
import com.imeanttobe.wol.feature.theme.ImtwolTheme
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

internal const val BACK_EXIT_RESET_DELAY_MILLIS = 3_000L
internal const val MAIN_PAGER_TEST_TAG = "main_tab_pager"
internal const val MAIN_TOP_BAR_TITLE_TAG_PREFIX = "main_top_bar_title_"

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
    val pagerState =
        rememberPagerState(
            initialPage = MainTab.CONNECT.ordinal,
            pageCount = { MainTab.entries.size },
        )
    val coroutineScope = rememberCoroutineScope()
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
            pagerState.scrollToPage(MainTab.HISTORY.ordinal)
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
        pagerState = pagerState,
        onSelectTab = { tab ->
            coroutineScope.launch {
                pagerState.scrollToPage(tab.ordinal)
            }
        },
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
    pagerState: PagerState,
    onSelectTab: (MainTab) -> Unit,
    snackbarHostState: SnackbarHostState,
    connectContent: @Composable () -> Unit,
    historyContent: @Composable () -> Unit,
    settingsContent: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    enableDoubleBackExit: Boolean = true,
    backExitResetDelayMillis: Long = BACK_EXIT_RESET_DELAY_MILLIS,
) {
    val selectedTab = MainTab.entries[pagerState.currentPage]
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current

    LaunchedEffect(pagerState) {
        snapshotFlow {
            pagerState.currentPage != MainTab.CONNECT.ordinal ||
                pagerState.currentPageOffsetFraction != 0f
        }.distinctUntilChanged()
            .collect { shouldDismissKeyboard ->
                if (shouldDismissKeyboard) {
                    focusManager.clearFocus(force = true)
                    keyboardController?.hide()
                }
            }
    }

    MainDoubleBackExitHandler(
        snackbarHostState = snackbarHostState,
        enabled = enableDoubleBackExit,
        resetDelayMillis = backExitResetDelayMillis,
    )

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = ImtwolTheme.colors.background,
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
                indicatorPosition = {
                    (pagerState.currentPage + pagerState.currentPageOffsetFraction)
                        .coerceIn(0f, MainTab.entries.lastIndex.toFloat())
                },
            )
        },
    ) { innerPadding ->
        HorizontalPager(
            state = pagerState,
            key = { page -> MainTab.entries[page].name },
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .consumeWindowInsets(innerPadding)
                    .testTag(MAIN_PAGER_TEST_TAG),
        ) { page ->
            val tab = MainTab.entries[page]
            Column(
                modifier = Modifier.fillMaxSize(),
            ) {
                TopAppBar(
                    title = {
                        Text(
                            text = stringResource(id = tab.titleResId),
                            style = MaterialTheme.typography.titleLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.testTag("$MAIN_TOP_BAR_TITLE_TAG_PREFIX${tab.name}"),
                        )
                    },
                    windowInsets = WindowInsets(0, 0, 0, 0),
                    colors =
                        TopAppBarDefaults.topAppBarColors(
                            containerColor = ImtwolTheme.colors.background,
                            scrolledContainerColor = ImtwolTheme.colors.background,
                            titleContentColor = ImtwolTheme.colors.onBackground,
                        ),
                )
                Box(
                    modifier =
                        Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .imePadding(),
                ) {
                    when (tab) {
                        MainTab.CONNECT -> connectContent()
                        MainTab.HISTORY -> historyContent()
                        MainTab.SETTINGS -> settingsContent()
                    }
                }
            }
        }
    }
}

@Composable
private fun MainDoubleBackExitHandler(
    snackbarHostState: SnackbarHostState,
    enabled: Boolean,
    resetDelayMillis: Long,
) {
    val backExitMessage = stringResource(id = R.string.main_back_exit_prompt)
    val lifecycleOwner = LocalLifecycleOwner.current
    var isBackExitArmed by remember { mutableStateOf(false) }
    var backExitArmToken by remember { mutableIntStateOf(0) }
    val currentBackExitArmToken by rememberUpdatedState(backExitArmToken)

    DisposableEffect(lifecycleOwner) {
        val observer =
            LifecycleEventObserver { _, event ->
                if (event == Lifecycle.Event.ON_STOP) {
                    isBackExitArmed = false
                    backExitArmToken = 0
                }
            }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    BackHandler(enabled = enabled && !isBackExitArmed) {
        isBackExitArmed = true
        backExitArmToken += 1
    }

    LaunchedEffect(backExitArmToken) {
        if (backExitArmToken == 0) return@LaunchedEffect
        val activeToken = backExitArmToken
        val snackbarJob =
            launch {
                snackbarHostState.currentSnackbarData?.dismiss()
                snackbarHostState.showSnackbar(
                    message = backExitMessage,
                    duration = SnackbarDuration.Indefinite,
                )
            }
        try {
            delay(resetDelayMillis)
        } finally {
            snackbarJob.cancel()
            if (currentBackExitArmToken == activeToken) {
                isBackExitArmed = false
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
            pagerState =
                rememberPagerState(initialPage = MainTab.CONNECT.ordinal) {
                    MainTab.entries.size
                },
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
            enableDoubleBackExit = false,
        )
    }
}

@Preview(name = "Main Connect Dark (KO)", locale = "ko", showBackground = true)
@Composable
private fun MainContentConnectDarkPreview() {
    ImtwolTheme(themeMode = ThemeMode.DARK) {
        MainContent(
            pagerState =
                rememberPagerState(initialPage = MainTab.CONNECT.ordinal) {
                    MainTab.entries.size
                },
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
            enableDoubleBackExit = false,
        )
    }
}

@Preview(name = "Main History Light (KO)", locale = "ko", showBackground = true)
@Composable
private fun MainContentHistoryLightPreview() {
    ImtwolTheme(themeMode = ThemeMode.LIGHT) {
        MainContent(
            pagerState =
                rememberPagerState(initialPage = MainTab.HISTORY.ordinal) {
                    MainTab.entries.size
                },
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
            enableDoubleBackExit = false,
        )
    }
}

@Preview(name = "Main Settings Light (KO)", locale = "ko", showBackground = true)
@Composable
private fun MainContentSettingsLightPreview() {
    ImtwolTheme(themeMode = ThemeMode.LIGHT) {
        MainContent(
            pagerState =
                rememberPagerState(initialPage = MainTab.SETTINGS.ordinal) {
                    MainTab.entries.size
                },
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
            enableDoubleBackExit = false,
        )
    }
}
