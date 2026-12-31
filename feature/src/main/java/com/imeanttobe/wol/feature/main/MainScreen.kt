package com.imeanttobe.wol.feature.main

import android.content.ActivityNotFoundException
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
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
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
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
    pendingHistoryFocusSegment: HistorySegment? = null,
    onHistoryFocusSegmentConsumed: () -> Unit = {},
    adBannerContent: @Composable (isImeVisible: Boolean) -> Unit = {},
    isAdPrivacyOptionsRequired: Boolean = false,
    onClickAdPrivacyOptions: () -> Unit = {},
    favoriteTransferViewModel: FavoriteTransferViewModel = hiltViewModel(),
) {
    val pagerState =
        rememberPagerState(
            initialPage = MainTab.CONNECT.ordinal,
            pageCount = { MainTab.entries.size },
        )
    val coroutineScope = rememberCoroutineScope()
    var focusSegmentRequestId by rememberSaveable { mutableIntStateOf(0) }
    var focusSegment by rememberSaveable { mutableStateOf<HistorySegment?>(null) }
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current
    val transferUiState by favoriteTransferViewModel.uiState.collectAsStateWithLifecycle()
    val currentOnInitialSnackbarConsumed by rememberUpdatedState(onInitialSnackbarConsumed)
    val currentOnHistoryFocusSegmentConsumed by rememberUpdatedState(onHistoryFocusSegmentConsumed)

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
                            snackbarHostState.showSnackbar(
                                message = effect.message.asString(context),
                                duration =
                                    if (effect.isLongDuration) {
                                        SnackbarDuration.Long
                                    } else {
                                        SnackbarDuration.Short
                                    },
                            )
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

    LaunchedEffect(pendingHistoryFocusSegment) {
        val targetSegment = pendingHistoryFocusSegment ?: return@LaunchedEffect
        focusSegment = targetSegment
        focusSegmentRequestId += 1
        currentOnHistoryFocusSegmentConsumed()
        pagerState.scrollToPage(MainTab.HISTORY.ordinal)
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
        connectContent = { bottomOverlayPadding ->
            ConnectTab(
                adBannerContent = adBannerContent,
                bottomOverlayPadding = bottomOverlayPadding,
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
        historyContent = { bottomOverlayPadding ->
            HistoryTab(
                bottomOverlayPadding = bottomOverlayPadding,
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
                focusSegmentRequestId = focusSegmentRequestId,
                focusSegment = focusSegment,
                onFocusSegmentConsumed = {
                    focusSegmentRequestId = 0
                    focusSegment = null
                },
                isImportingFavorites = transferUiState.isImporting,
                isTransferringFavorites = transferUiState.isTransferring,
                onClickImportFavorites = {
                    favoriteTransferViewModel.onIntent(FavoriteTransferIntent.ClickImport)
                },
            )
        },
        settingsContent = { bottomOverlayPadding ->
            SettingsTab(
                isAdPrivacyOptionsRequired = isAdPrivacyOptionsRequired,
                onClickAdPrivacyOptions = onClickAdPrivacyOptions,
                bottomOverlayPadding = bottomOverlayPadding,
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
    connectContent: @Composable (bottomOverlayPadding: Dp) -> Unit,
    historyContent: @Composable (bottomOverlayPadding: Dp) -> Unit,
    settingsContent: @Composable (bottomOverlayPadding: Dp) -> Unit,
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
        val layoutDirection = LocalLayoutDirection.current
        val pagerPadding =
            PaddingValues(
                start = innerPadding.calculateStartPadding(layoutDirection),
                top = innerPadding.calculateTopPadding(),
                end = innerPadding.calculateEndPadding(layoutDirection),
            )
        // 스크롤 영역을 바 뒤까지 확장하고, 키보드가 가리는 부분은 하단 여백에서 제외함.
        val bottomOverlayPadding =
            (innerPadding.calculateBottomPadding() - WindowInsets.ime.asPaddingValues().calculateBottomPadding())
                .coerceAtLeast(0.dp)
        HorizontalPager(
            state = pagerState,
            key = { page -> MainTab.entries[page].name },
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(pagerPadding)
                    .consumeWindowInsets(pagerPadding)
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
                        MainTab.CONNECT -> connectContent(bottomOverlayPadding)
                        MainTab.HISTORY -> historyContent(bottomOverlayPadding)
                        MainTab.SETTINGS -> settingsContent(bottomOverlayPadding)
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
            connectContent = { bottomOverlayPadding ->
                ConnectContent(
                    bottomOverlayPadding = bottomOverlayPadding,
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
            connectContent = { bottomOverlayPadding ->
                ConnectContent(
                    bottomOverlayPadding = bottomOverlayPadding,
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
            historyContent = { bottomOverlayPadding ->
                HistoryContent(
                    bottomOverlayPadding = bottomOverlayPadding,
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
            settingsContent = { bottomOverlayPadding ->
                SettingsContent(
                    bottomOverlayPadding = bottomOverlayPadding,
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
