package com.imeanttobe.wol.feature.main

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.imeanttobe.wol.domain.model.Favorite
import com.imeanttobe.wol.domain.model.FavoriteSchedule
import com.imeanttobe.wol.domain.model.FavoriteSortOrder
import com.imeanttobe.wol.domain.model.SendHistory
import com.imeanttobe.wol.domain.model.TargetHost
import com.imeanttobe.wol.domain.model.ThemeMode
import com.imeanttobe.wol.domain.model.WolTarget
import com.imeanttobe.wol.feature.R
import com.imeanttobe.wol.feature.common.FavoriteScheduleFormatter
import com.imeanttobe.wol.feature.common.HistoryTimestampFormatter
import com.imeanttobe.wol.feature.common.UiText
import com.imeanttobe.wol.feature.common.WolMessageMapper
import com.imeanttobe.wol.feature.common.WolTargetFormatter
import com.imeanttobe.wol.feature.common.asString
import com.imeanttobe.wol.feature.common.hasRuntimePermission
import com.imeanttobe.wol.feature.common.openAppDetailsSettings
import com.imeanttobe.wol.feature.common.rememberIs24HourFormat
import com.imeanttobe.wol.feature.component.TemporaryModeBanner
import com.imeanttobe.wol.feature.theme.ImtwolTheme
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

private val CARD_BORDER_WIDTH = 1.dp
private val CARD_ACTION_PROGRESS_SIZE = 20.dp
private val FAVORITE_LIST_BOTTOM_PADDING = 88.dp
private val HISTORY_LIST_BOTTOM_PADDING = 16.dp
private val EMPTY_ICON_SIZE = 40.dp
private val SORT_ICON_SIZE = 18.dp
private val MENU_ICON_SIZE = 20.dp
private const val HISTORY_SEGMENT_TRANSITION_MILLIS = 180
private const val HISTORY_FAB_ENTER_MILLIS = 180
private const val HISTORY_FAB_EXIT_MILLIS = 140
private const val HISTORY_FAB_SCALE_FACTOR = 0.92f

@Composable
fun HistoryTab(
    onShowSnackbar: suspend (message: UiText, actionLabel: UiText?) -> SnackbarResult,
    onNavigateToFavoriteAdd: (favoriteId: String?) -> Unit,
    modifier: Modifier = Modifier,
    focusSegmentRequestId: Int = 0,
    focusSegment: HistorySegment? = null,
    onFocusSegmentConsumed: () -> Unit = {},
    isImportingFavorites: Boolean = false,
    isTransferringFavorites: Boolean = false,
    onClickImportFavorites: () -> Unit = {},
    bottomOverlayPadding: Dp = 0.dp,
    viewModel: HistoryViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var timeFormatRefreshTick by remember { mutableIntStateOf(0) }
    val is24HourFormat = rememberIs24HourFormat(refreshKey = timeFormatRefreshTick)
    val currentOnShowSnackbar by rememberUpdatedState(onShowSnackbar)
    val currentOnNavigateToFavoriteAdd by rememberUpdatedState(onNavigateToFavoriteAdd)
    val currentOnFocusSegmentConsumed by rememberUpdatedState(onFocusSegmentConsumed)
    val currentOnClickImportFavorites by rememberUpdatedState(onClickImportFavorites)
    val permissionLauncher =
        rememberLauncherForActivityResult(
            contract = ActivityResultContracts.RequestPermission(),
        ) { granted ->
            viewModel.onIntent(HistoryIntent.OnLocalNetworkPermissionResult(granted))
        }

    DisposableEffect(lifecycleOwner, viewModel) {
        val observer =
            LifecycleEventObserver { _, event ->
                if (event == Lifecycle.Event.ON_RESUME) {
                    timeFormatRefreshTick += 1
                    viewModel.onIntent(HistoryIntent.RefreshExactAlarmPermission)
                }
            }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    LaunchedEffect(focusSegmentRequestId, focusSegment) {
        if (focusSegmentRequestId > 0 && focusSegment != null) {
            viewModel.onIntent(HistoryIntent.SelectSegment(focusSegment))
            currentOnFocusSegmentConsumed()
        }
    }

    LaunchedEffect(viewModel) {
        var snackbarJob: Job? = null
        viewModel.effect.collect { effect ->
            when (effect) {
                is HistoryEffect.ShowSnackbar -> {
                    snackbarJob?.cancel()
                    snackbarJob =
                        launch {
                            val result = currentOnShowSnackbar(effect.message, effect.actionLabel)
                            if (result == SnackbarResult.ActionPerformed) {
                                when {
                                    effect.undoAction != null -> {
                                        viewModel.onIntent(HistoryIntent.PerformUndo(effect.undoAction))
                                    }

                                    effect.openAppSettingsOnAction -> {
                                        context.openAppDetailsSettings()
                                    }
                                }
                            }
                        }
                }

                HistoryEffect.RequestLocalNetworkPermission -> {
                    if (
                        Build.VERSION.SDK_INT >= Build.VERSION_CODES.CINNAMON_BUN &&
                        !context.hasRuntimePermission(Manifest.permission.ACCESS_LOCAL_NETWORK)
                    ) {
                        permissionLauncher.launch(Manifest.permission.ACCESS_LOCAL_NETWORK)
                    } else {
                        viewModel.onIntent(HistoryIntent.OnLocalNetworkPermissionResult(granted = true))
                    }
                }

                is HistoryEffect.NavigateToFavoriteAdd -> {
                    currentOnNavigateToFavoriteAdd(effect.favoriteId)
                }
            }
        }
    }

    HistoryContent(
        uiState =
            uiState.copy(
                isImportingFavorites = isImportingFavorites,
                isTransferringFavorites = isTransferringFavorites,
            ),
        onIntent = { intent ->
            when (intent) {
                HistoryIntent.ClickImportFavorites -> currentOnClickImportFavorites()
                else -> viewModel.onIntent(intent)
            }
        },
        modifier = modifier,
        bottomOverlayPadding = bottomOverlayPadding,
        is24HourFormat = is24HourFormat,
    )
}

@Composable
fun HistoryContent(
    uiState: HistoryUiState,
    onIntent: (HistoryIntent) -> Unit,
    modifier: Modifier = Modifier,
    bottomOverlayPadding: Dp = 0.dp,
    is24HourFormat: Boolean = rememberIs24HourFormat(),
) {
    Box(
        modifier = modifier.fillMaxSize(),
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp)
                    .padding(top = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (uiState.isTemporaryMode) {
                TemporaryModeBanner()
            }

            HistorySegmentSelector(
                selectedSegment = uiState.selectedSegment,
                onSelectSegment = { segment ->
                    onIntent(HistoryIntent.SelectSegment(segment))
                },
            )

            Crossfade(
                targetState = uiState.selectedSegment,
                animationSpec = tween(durationMillis = HISTORY_SEGMENT_TRANSITION_MILLIS),
                label = "historySegmentTransition",
                modifier = Modifier.weight(1f),
            ) { segment ->
                when (segment) {
                    HistorySegment.FAVORITES -> {
                        FavoritesSection(
                            uiState = uiState,
                            onIntent = onIntent,
                            bottomOverlayPadding = bottomOverlayPadding,
                            is24HourFormat = is24HourFormat,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }

                    HistorySegment.RECENT_HISTORIES -> {
                        RecentHistoriesSection(
                            uiState = uiState,
                            onIntent = onIntent,
                            bottomOverlayPadding = bottomOverlayPadding,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = uiState.selectedSegment == HistorySegment.FAVORITES && uiState.canModifyStorage,
            modifier =
                Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 16.dp, bottom = 16.dp + bottomOverlayPadding),
            enter =
                fadeIn(animationSpec = tween(durationMillis = HISTORY_FAB_ENTER_MILLIS)) +
                    scaleIn(
                        animationSpec = tween(durationMillis = HISTORY_FAB_ENTER_MILLIS),
                        initialScale = HISTORY_FAB_SCALE_FACTOR,
                    ),
            exit =
                fadeOut(animationSpec = tween(durationMillis = HISTORY_FAB_EXIT_MILLIS)) +
                    scaleOut(
                        animationSpec = tween(durationMillis = HISTORY_FAB_EXIT_MILLIS),
                        targetScale = HISTORY_FAB_SCALE_FACTOR,
                    ),
        ) {
            ExtendedFloatingActionButton(
                onClick = { onIntent(HistoryIntent.ClickAddFavorite) },
                containerColor = ImtwolTheme.colors.brand,
                contentColor = ImtwolTheme.colors.onBrand,
                icon = {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_add),
                        contentDescription = null,
                    )
                },
                text = {
                    Text(
                        text = stringResource(id = R.string.favorite_add_fab_label),
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
            )
        }
    }
}

@Composable
private fun HistorySegmentSelector(
    selectedSegment: HistorySegment,
    onSelectSegment: (HistorySegment) -> Unit,
    modifier: Modifier = Modifier,
) {
    val segments = HistorySegment.entries
    SingleChoiceSegmentedButtonRow(
        modifier = modifier.fillMaxWidth(),
    ) {
        segments.forEachIndexed { index, segment ->
            val labelResId =
                when (segment) {
                    HistorySegment.FAVORITES -> R.string.history_segment_favorites
                    HistorySegment.RECENT_HISTORIES -> R.string.history_segment_recent
                }
            SegmentedButton(
                selected = selectedSegment == segment,
                onClick = { onSelectSegment(segment) },
                shape =
                    SegmentedButtonDefaults.itemShape(
                        index = index,
                        count = segments.size,
                    ),
                colors =
                    SegmentedButtonDefaults.colors(
                        activeContainerColor = ImtwolTheme.colors.surfaceElevated,
                        activeContentColor = ImtwolTheme.colors.onBackground,
                        inactiveContainerColor = ImtwolTheme.colors.background,
                        inactiveContentColor = ImtwolTheme.colors.onBackgroundMuted,
                        activeBorderColor = ImtwolTheme.colors.divider,
                        inactiveBorderColor = ImtwolTheme.colors.divider,
                    ),
                icon = {},
            ) {
                Text(
                    text = stringResource(id = labelResId),
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun FavoritesSection(
    uiState: HistoryUiState,
    onIntent: (HistoryIntent) -> Unit,
    bottomOverlayPadding: Dp,
    is24HourFormat: Boolean,
    modifier: Modifier = Modifier,
) {
    if (uiState.favorites.isEmpty()) {
        HistoryEmptyState(
            iconResId = R.drawable.ic_star_outline,
            title = stringResource(id = R.string.favorite_empty_title),
            description =
                stringResource(
                    id =
                        if (uiState.isTemporaryMode) {
                            R.string.favorite_empty_temporary_description
                        } else {
                            R.string.favorite_empty_description
                        },
                ),
            action =
                if (uiState.canModifyStorage) {
                    {
                        OutlinedButton(
                            onClick = { onIntent(HistoryIntent.ClickImportFavorites) },
                            enabled = uiState.canImportFavorites,
                            border = BorderStroke(CARD_BORDER_WIDTH, ImtwolTheme.colors.border),
                            colors =
                                ButtonDefaults.outlinedButtonColors(
                                    contentColor = ImtwolTheme.colors.onBackground,
                                ),
                        ) {
                            if (uiState.isImportingFavorites) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(CARD_ACTION_PROGRESS_SIZE),
                                    strokeWidth = 2.dp,
                                    color = ImtwolTheme.colors.onBackgroundMuted,
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = stringResource(id = R.string.settings_import_favorites_in_progress),
                                    style = MaterialTheme.typography.labelLarge,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            } else {
                                Text(
                                    text = stringResource(id = R.string.favorite_empty_import_action),
                                    style = MaterialTheme.typography.labelLarge,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                } else {
                    null
                },
            modifier = modifier.fillMaxWidth().padding(bottom = bottomOverlayPadding),
        )
        return
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        FavoriteSortSelectorRow(
            selectedSortOrder = uiState.favoriteSortOrder,
            enabled = uiState.canModifyStorage,
            onSelectSortOrder = { sortOrder ->
                onIntent(HistoryIntent.SelectSortOrder(sortOrder))
            },
        )

        LazyColumn(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .weight(1f),
            contentPadding = PaddingValues(bottom = FAVORITE_LIST_BOTTOM_PADDING + bottomOverlayPadding),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            items(
                items = uiState.favorites,
                key = { it.id },
            ) { favorite ->
                FavoriteItemCard(
                    favorite = favorite,
                    canScheduleExactAlarms = uiState.canScheduleExactAlarms,
                    is24HourFormat = is24HourFormat,
                    isSendingThisItem = uiState.sendingItemKey == favoriteSendingKey(favorite.id),
                    isSendingAny = uiState.isSending,
                    canModifyStorage = uiState.canModifyStorage && !uiState.isMutatingFavorite(favorite.id),
                    onClickSend = { onIntent(HistoryIntent.ClickSendFavorite(favorite.id)) },
                    onClickEdit = { onIntent(HistoryIntent.ClickEditFavorite(favorite.id)) },
                    onClickDelete = { onIntent(HistoryIntent.ClickDeleteFavorite(favorite.id)) },
                )
            }
        }
    }
}

@Composable
private fun FavoriteSortSelectorRow(
    selectedSortOrder: FavoriteSortOrder,
    enabled: Boolean,
    onSelectSortOrder: (FavoriteSortOrder) -> Unit,
    modifier: Modifier = Modifier,
) {
    var expanded by remember { mutableStateOf(false) }
    val sortMenuCd = stringResource(id = R.string.favorite_sort_menu_cd)

    Box(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.CenterEnd,
    ) {
        Box {
            TextButton(
                onClick = { expanded = true },
                enabled = enabled,
                modifier = Modifier.semantics { contentDescription = sortMenuCd },
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_sort),
                    contentDescription = null,
                    modifier = Modifier.size(SORT_ICON_SIZE),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = WolMessageMapper.toLabel(selectedSortOrder).asString(),
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            DropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false },
                containerColor = ImtwolTheme.colors.surfaceElevated,
            ) {
                FavoriteSortOrder.entries.forEach { sortOrder ->
                    val selected = sortOrder == selectedSortOrder
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = WolMessageMapper.toLabel(sortOrder).asString(),
                                style = MaterialTheme.typography.bodyLarge,
                                color =
                                    if (selected) {
                                        ImtwolTheme.colors.brand
                                    } else {
                                        ImtwolTheme.colors.onBackground
                                    },
                            )
                        },
                        onClick = {
                            expanded = false
                            onSelectSortOrder(sortOrder)
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun FavoriteItemCard(
    favorite: Favorite,
    canScheduleExactAlarms: Boolean,
    is24HourFormat: Boolean,
    isSendingThisItem: Boolean,
    isSendingAny: Boolean,
    canModifyStorage: Boolean,
    onClickSend: () -> Unit,
    onClickEdit: () -> Unit,
    onClickDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var menuExpanded by remember { mutableStateOf(false) }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = ImtwolTheme.colors.surface,
        border =
            BorderStroke(
                width = CARD_BORDER_WIDTH,
                color = ImtwolTheme.colors.divider,
            ),
    ) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, top = 12.dp, end = 4.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = favorite.displayName,
                    style = MaterialTheme.typography.titleMedium,
                    color = ImtwolTheme.colors.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = WolTargetFormatter.formatSummary(favorite.target),
                    style = MaterialTheme.typography.bodyMedium,
                    color = ImtwolTheme.colors.onBackgroundMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                favorite.schedule?.takeIf { it.enabled }?.let { schedule ->
                    FavoriteScheduleBadges(
                        schedule = schedule,
                        is24HourFormat = is24HourFormat,
                        canScheduleExactAlarms = canScheduleExactAlarms,
                    )
                }
            }

            IconButton(
                onClick = onClickSend,
                enabled = !isSendingAny,
            ) {
                if (isSendingThisItem) {
                    val sendingCd = stringResource(id = R.string.connect_sending_cd)
                    CircularProgressIndicator(
                        modifier =
                            Modifier
                                .size(CARD_ACTION_PROGRESS_SIZE)
                                .semantics { contentDescription = sendingCd },
                        strokeWidth = 2.dp,
                        color = ImtwolTheme.colors.brand,
                    )
                } else {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_power_settings_new),
                        contentDescription =
                            stringResource(
                                id = R.string.favorite_send_cd,
                                favorite.displayName,
                            ),
                        tint = ImtwolTheme.colors.brand,
                    )
                }
            }

            Box {
                IconButton(
                    onClick = { menuExpanded = true },
                    enabled = canModifyStorage,
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_more_vert),
                        contentDescription =
                            stringResource(
                                id = R.string.favorite_more_cd,
                                favorite.displayName,
                            ),
                        tint = ImtwolTheme.colors.onBackgroundMuted,
                    )
                }

                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false },
                    containerColor = ImtwolTheme.colors.surfaceElevated,
                ) {
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = stringResource(id = R.string.action_edit),
                                style = MaterialTheme.typography.bodyLarge,
                            )
                        },
                        leadingIcon = {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_edit),
                                contentDescription = null,
                                modifier = Modifier.size(MENU_ICON_SIZE),
                            )
                        },
                        onClick = {
                            menuExpanded = false
                            onClickEdit()
                        },
                    )
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = stringResource(id = R.string.action_delete),
                                style = MaterialTheme.typography.bodyLarge,
                                color = ImtwolTheme.colors.error,
                            )
                        },
                        leadingIcon = {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_delete),
                                contentDescription = null,
                                tint = ImtwolTheme.colors.error,
                                modifier = Modifier.size(MENU_ICON_SIZE),
                            )
                        },
                        onClick = {
                            menuExpanded = false
                            onClickDelete()
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun RecentHistoriesSection(
    uiState: HistoryUiState,
    onIntent: (HistoryIntent) -> Unit,
    bottomOverlayPadding: Dp,
    modifier: Modifier = Modifier,
) {
    if (uiState.histories.isEmpty()) {
        HistoryEmptyState(
            iconResId = R.drawable.ic_history,
            title = stringResource(id = R.string.history_empty_title),
            description =
                stringResource(
                    id =
                        if (uiState.isTemporaryMode) {
                            R.string.history_empty_temporary_description
                        } else {
                            R.string.history_empty_description
                        },
                ),
            modifier = modifier.fillMaxWidth().padding(bottom = bottomOverlayPadding),
        )
        return
    }

    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(bottom = HISTORY_LIST_BOTTOM_PADDING + bottomOverlayPadding),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        items(
            items = uiState.histories,
            key = { it.id },
        ) { history ->
            val isMutatingThisHistory = uiState.isMutatingHistory(history.id)
            val canModifyThisHistory = uiState.canModifyStorage && !isMutatingThisHistory
            val canPromote = canModifyThisHistory && history.target !in uiState.favoriteTargets
            RecentHistoryItemCard(
                history = history,
                canPromoteToFavorite = canPromote,
                isSendingThisItem = uiState.sendingItemKey == historySendingKey(history.id),
                isSendingAny = uiState.isSending,
                canModifyStorage = canModifyThisHistory,
                onClickPromote = { onIntent(HistoryIntent.ClickPromoteHistory(history.id)) },
                onClickResend = { onIntent(HistoryIntent.ClickSendHistory(history.id)) },
                onClickDelete = { onIntent(HistoryIntent.ClickDeleteHistory(history.id)) },
            )
        }
    }
}

@Composable
private fun RecentHistoryItemCard(
    history: SendHistory,
    canPromoteToFavorite: Boolean,
    isSendingThisItem: Boolean,
    isSendingAny: Boolean,
    canModifyStorage: Boolean,
    onClickPromote: () -> Unit,
    onClickResend: () -> Unit,
    onClickDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = ImtwolTheme.colors.surface,
        border =
            BorderStroke(
                width = CARD_BORDER_WIDTH,
                color = ImtwolTheme.colors.divider,
            ),
    ) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, top = 12.dp, end = 4.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = history.displayName,
                    style = MaterialTheme.typography.titleMedium,
                    color = ImtwolTheme.colors.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = WolTargetFormatter.formatSummary(history.target),
                    style = MaterialTheme.typography.bodyMedium,
                    color = ImtwolTheme.colors.onBackgroundMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = HistoryTimestampFormatter.format(history.sentAtEpochMillis),
                    style = MaterialTheme.typography.labelMedium,
                    color = ImtwolTheme.colors.onBackgroundMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            if (canPromoteToFavorite) {
                IconButton(onClick = onClickPromote) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_star_outline),
                        contentDescription =
                            stringResource(
                                id = R.string.history_promote_cd,
                                history.displayName,
                            ),
                        tint = ImtwolTheme.colors.onBackgroundMuted,
                    )
                }
            }

            IconButton(
                onClick = onClickResend,
                enabled = !isSendingAny,
            ) {
                if (isSendingThisItem) {
                    val sendingCd = stringResource(id = R.string.connect_sending_cd)
                    CircularProgressIndicator(
                        modifier =
                            Modifier
                                .size(CARD_ACTION_PROGRESS_SIZE)
                                .semantics { contentDescription = sendingCd },
                        strokeWidth = 2.dp,
                        color = ImtwolTheme.colors.brand,
                    )
                } else {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_power_settings_new),
                        contentDescription =
                            stringResource(
                                id = R.string.history_resend_cd,
                                history.displayName,
                            ),
                        tint = ImtwolTheme.colors.brand,
                    )
                }
            }

            IconButton(
                onClick = onClickDelete,
                enabled = canModifyStorage,
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_delete),
                    contentDescription =
                        stringResource(
                            id = R.string.history_delete_cd,
                            history.displayName,
                        ),
                    tint = ImtwolTheme.colors.onBackgroundMuted,
                )
            }
        }
    }
}

@Composable
private fun FavoriteScheduleBadges(
    schedule: FavoriteSchedule,
    is24HourFormat: Boolean,
    canScheduleExactAlarms: Boolean,
    modifier: Modifier = Modifier,
) {
    val summary = FavoriteScheduleFormatter.formatSummary(schedule = schedule, is24HourFormat = is24HourFormat)
    val summaryCd = stringResource(id = R.string.favorite_schedule_summary_cd, summary)

    FlowRow(
        modifier = modifier.padding(top = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Surface(
            shape = MaterialTheme.shapes.small,
            color = ImtwolTheme.colors.surfaceElevated,
            contentColor = ImtwolTheme.colors.onBackground,
            modifier = Modifier.clearAndSetSemantics { contentDescription = summaryCd },
        ) {
            Text(
                text = summary,
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            )
        }

        if (!canScheduleExactAlarms) {
            Surface(
                shape = MaterialTheme.shapes.small,
                color = ImtwolTheme.colors.warningSurface,
                contentColor = ImtwolTheme.colors.onWarningSurface,
            ) {
                Text(
                    text = stringResource(id = R.string.favorite_schedule_permission_required_badge),
                    style = MaterialTheme.typography.labelMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                )
            }
        }
    }
}

@Composable
private fun HistoryEmptyState(
    @DrawableRes iconResId: Int,
    title: String,
    description: String,
    modifier: Modifier = Modifier,
    action: (@Composable () -> Unit)? = null,
) {
    Column(
        modifier =
            modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            painter = painterResource(id = iconResId),
            contentDescription = null,
            modifier = Modifier.size(EMPTY_ICON_SIZE),
            tint = ImtwolTheme.colors.onBackgroundMuted,
        )
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = ImtwolTheme.colors.onBackground,
            textAlign = TextAlign.Center,
        )
        Text(
            text = description,
            style = MaterialTheme.typography.bodyMedium,
            color = ImtwolTheme.colors.onBackgroundMuted,
            textAlign = TextAlign.Center,
        )
        if (action != null) {
            Spacer(modifier = Modifier.height(8.dp))
            action()
        }
    }
}

private val PreviewFavoriteOne =
    Favorite(
        id = "fav-1",
        target =
            WolTarget(
                macAddress = "AA:BB:CC:DD:EE:01",
                host = TargetHost.Broadcast,
                port = 9,
            ),
        alias = "Home desktop",
        createdAtEpochMillis = 1_000L,
        schedule = FavoriteSchedule.defaultEnabled(),
    )

private val PreviewFavoriteTwo =
    Favorite(
        id = "fav-2",
        target =
            WolTarget(
                macAddress = "AA:BB:CC:DD:EE:02",
                host = TargetHost.Domain("nas.example.com"),
                port = 7,
            ),
        alias = "",
        createdAtEpochMillis = 2_000L,
    )

private val PreviewHistorySaved =
    SendHistory(
        id = "hist-1",
        target = PreviewFavoriteOne.target,
        alias = "Home desktop",
        sentAtEpochMillis = 1_765_700_000_000L,
    )

private val PreviewHistoryUnsaved =
    SendHistory(
        id = "hist-2",
        target =
            WolTarget(
                macAddress = "11:22:33:44:55:66",
                host = TargetHost.Ipv4("192.168.0.50"),
                port = 9,
            ),
        alias = "Lab server",
        sentAtEpochMillis = 1_765_690_000_000L,
    )

@Preview(name = "Favorites Light (EN)", locale = "en", showBackground = true)
@Preview(name = "Favorites Light (KO)", locale = "ko", showBackground = true)
@Composable
private fun HistoryFavoritesLightPreview() {
    ImtwolTheme(themeMode = ThemeMode.LIGHT) {
        Surface(color = ImtwolTheme.colors.background) {
            HistoryContent(
                uiState =
                    HistoryUiState(
                        selectedSegment = HistorySegment.FAVORITES,
                        favorites = listOf(PreviewFavoriteOne, PreviewFavoriteTwo),
                        favoriteTargets = setOf(PreviewFavoriteOne.target, PreviewFavoriteTwo.target),
                        canScheduleExactAlarms = true,
                    ),
                onIntent = {},
                is24HourFormat = true,
            )
        }
    }
}

@Preview(name = "Favorites Permission Warning Dark (EN)", locale = "en", showBackground = true)
@Preview(name = "Favorites Permission Warning Dark (KO)", locale = "ko", showBackground = true)
@Composable
private fun HistoryFavoritesPermissionWarningDarkPreview() {
    ImtwolTheme(themeMode = ThemeMode.DARK) {
        Surface(color = ImtwolTheme.colors.background) {
            HistoryContent(
                uiState =
                    HistoryUiState(
                        selectedSegment = HistorySegment.FAVORITES,
                        favorites = listOf(PreviewFavoriteOne, PreviewFavoriteTwo),
                        favoriteTargets = setOf(PreviewFavoriteOne.target, PreviewFavoriteTwo.target),
                        canScheduleExactAlarms = false,
                    ),
                onIntent = {},
                is24HourFormat = false,
            )
        }
    }
}

@Preview(name = "Recent Dark (EN)", locale = "en", showBackground = true)
@Preview(name = "Recent Dark (KO)", locale = "ko", showBackground = true)
@Composable
private fun HistoryRecentDarkPreview() {
    ImtwolTheme(themeMode = ThemeMode.DARK) {
        Surface(color = ImtwolTheme.colors.background) {
            HistoryContent(
                uiState =
                    HistoryUiState(
                        selectedSegment = HistorySegment.RECENT_HISTORIES,
                        favorites = listOf(PreviewFavoriteOne),
                        favoriteTargets = setOf(PreviewFavoriteOne.target),
                        histories = listOf(PreviewHistorySaved, PreviewHistoryUnsaved),
                    ),
                onIntent = {},
            )
        }
    }
}

@Preview(name = "Favorites Empty Light (EN)", locale = "en", showBackground = true)
@Preview(name = "Favorites Empty Light (KO)", locale = "ko", showBackground = true)
@Composable
private fun HistoryEmptyLightPreview() {
    ImtwolTheme(themeMode = ThemeMode.LIGHT) {
        Surface(color = ImtwolTheme.colors.background) {
            HistoryContent(
                uiState = HistoryUiState(selectedSegment = HistorySegment.FAVORITES),
                onIntent = {},
            )
        }
    }
}

@Preview(name = "Temporary Mode Dark (KO)", locale = "ko", showBackground = true)
@Composable
private fun HistoryTemporaryModeDarkPreview() {
    ImtwolTheme(themeMode = ThemeMode.DARK) {
        Surface(color = ImtwolTheme.colors.background) {
            HistoryContent(
                uiState =
                    HistoryUiState(
                        selectedSegment = HistorySegment.FAVORITES,
                        isTemporaryMode = true,
                    ),
                onIntent = {},
            )
        }
    }
}
