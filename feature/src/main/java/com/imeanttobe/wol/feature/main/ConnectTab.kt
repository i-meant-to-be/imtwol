package com.imeanttobe.wol.feature.main

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenu
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.imeanttobe.wol.domain.model.Favorite
import com.imeanttobe.wol.domain.model.MacValidationError
import com.imeanttobe.wol.domain.model.TargetHost
import com.imeanttobe.wol.domain.model.ThemeMode
import com.imeanttobe.wol.domain.model.WolInputErrors
import com.imeanttobe.wol.domain.model.WolTarget
import com.imeanttobe.wol.feature.R
import com.imeanttobe.wol.feature.common.UiText
import com.imeanttobe.wol.feature.common.WolTargetFormatter
import com.imeanttobe.wol.feature.common.openAppDetailsSettings
import com.imeanttobe.wol.feature.component.TemporaryModeBanner
import com.imeanttobe.wol.feature.component.WolTargetInputForm
import com.imeanttobe.wol.feature.theme.ImtwolTheme
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

private val CONNECT_BUTTON_SIZE = 136.dp
private val CONNECT_BUTTON_ICON_SIZE = 48.dp
private val CONNECT_BUTTON_PROGRESS_SIZE = 32.dp
private val CONNECT_BUTTON_BOTTOM_CLEARANCE = 24.dp
private val CONNECT_BUTTON_TOP_SPACING = 24.dp
private val CONNECT_BUTTON_DEFAULT_ELEVATION = 6.dp
private val CONNECT_BUTTON_PRESSED_ELEVATION = 2.dp
private val CONNECT_BUTTON_FOCUSED_ELEVATION = 6.dp
private val CONNECT_BUTTON_HOVERED_ELEVATION = 8.dp
private val CONNECT_BUTTON_DISABLED_ELEVATION = 4.dp

@Composable
fun ConnectTab(
    onShowSnackbar: suspend (message: UiText, actionLabel: UiText?) -> SnackbarResult,
    modifier: Modifier = Modifier,
    bottomOverlayPadding: Dp = 0.dp,
    adBannerContent: @Composable (isImeVisible: Boolean) -> Unit = {},
    viewModel: ConnectViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val currentOnShowSnackbar by rememberUpdatedState(onShowSnackbar)
    val permissionLauncher =
        rememberLauncherForActivityResult(
            contract = ActivityResultContracts.RequestPermission(),
        ) { granted ->
            viewModel.onIntent(ConnectIntent.OnLocalNetworkPermissionResult(granted))
        }

    LaunchedEffect(viewModel) {
        var snackbarJob: Job? = null
        viewModel.effect.collect { effect ->
            when (effect) {
                is ConnectEffect.ShowSnackbar -> {
                    snackbarJob?.cancel()
                    snackbarJob =
                        launch {
                            val result = currentOnShowSnackbar(effect.message, effect.actionLabel)
                            if (result == SnackbarResult.ActionPerformed && effect.openAppSettingsOnAction) {
                                context.openAppDetailsSettings()
                            }
                        }
                }

                ConnectEffect.RequestLocalNetworkPermission -> {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.CINNAMON_BUN) {
                        permissionLauncher.launch(Manifest.permission.ACCESS_LOCAL_NETWORK)
                    } else {
                        viewModel.onIntent(ConnectIntent.OnLocalNetworkPermissionResult(granted = false))
                    }
                }
            }
        }
    }

    ConnectContent(
        uiState = uiState,
        onIntent = viewModel::onIntent,
        modifier = modifier,
        bottomOverlayPadding = bottomOverlayPadding,
        adBannerContent = adBannerContent,
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ConnectContent(
    uiState: ConnectUiState,
    onIntent: (ConnectIntent) -> Unit,
    modifier: Modifier = Modifier,
    bottomOverlayPadding: Dp = 0.dp,
    adBannerContent: @Composable (isImeVisible: Boolean) -> Unit = {},
) {
    Column(modifier = modifier.fillMaxSize()) {
        if (uiState.shouldShowAdBanner) {
            adBannerContent(WindowInsets.isImeVisible)
        }
        ConnectForm(
            uiState = uiState,
            onIntent = onIntent,
            modifier = Modifier.weight(1f),
            bottomOverlayPadding = bottomOverlayPadding,
        )
    }
}

@Composable
private fun ConnectForm(
    uiState: ConnectUiState,
    onIntent: (ConnectIntent) -> Unit,
    modifier: Modifier = Modifier,
    bottomOverlayPadding: Dp = 0.dp,
) {
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current

    BoxWithConstraints(
        modifier = modifier.fillMaxSize(),
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .heightIn(min = maxHeight)
                    .padding(horizontal = 16.dp)
                    .padding(top = 12.dp, bottom = CONNECT_BUTTON_BOTTOM_CLEARANCE + bottomOverlayPadding),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (uiState.isTemporaryMode) {
                    TemporaryModeBanner()
                }

                if (uiState.hasFavorites) {
                    TargetModeDropdown(
                        favorites = uiState.favorites,
                        mode = uiState.mode,
                        selectedFavorite = uiState.selectedFavorite,
                        enabled = !uiState.isSending,
                        onSelectFavorite = { favoriteId ->
                            onIntent(ConnectIntent.SelectFavorite(favoriteId))
                        },
                        onSelectDirectInput = {
                            onIntent(ConnectIntent.SelectDirectInput)
                        },
                    )
                }

                when (uiState.mode) {
                    ConnectInputMode.FAVORITE -> {
                        uiState.selectedFavorite?.let { favorite ->
                            Text(
                                text = WolTargetFormatter.formatSummary(favorite.target),
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 4.dp),
                                style = MaterialTheme.typography.bodyMedium,
                                color = ImtwolTheme.colors.onBackgroundMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }

                    ConnectInputMode.DIRECT_INPUT -> {
                        WolTargetInputForm(
                            macInput = uiState.macInput,
                            onMacChange = { onIntent(ConnectIntent.ChangeMac(it)) },
                            hostInput = uiState.hostInput,
                            onHostChange = { onIntent(ConnectIntent.ChangeHost(it)) },
                            portInput = uiState.portInput,
                            onPortChange = { onIntent(ConnectIntent.ChangePort(it)) },
                            aliasInput = uiState.aliasInput,
                            onAliasChange = { onIntent(ConnectIntent.ChangeAlias(it)) },
                            errors = uiState.inputErrors,
                            enabled = !uiState.isSending,
                            onDoneAction = {
                                focusManager.clearFocus()
                                keyboardController?.hide()
                                onIntent(ConnectIntent.ClickConnect)
                            },
                        )

                        SaveToFavoriteCheckboxRow(
                            checked = uiState.shouldSaveToFavorite,
                            enabled = !uiState.isSending && uiState.canSaveToFavorite,
                            onCheckedChange = { checked ->
                                onIntent(ConnectIntent.ToggleSaveToFavorite(checked))
                            },
                        )
                    }
                }
            }

            Box(
                modifier = Modifier.padding(top = CONNECT_BUTTON_TOP_SPACING),
                contentAlignment = Alignment.Center,
            ) {
                ConnectActionButton(
                    isSending = uiState.isSending,
                    onClick = { onIntent(ConnectIntent.ClickConnect) },
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TargetModeDropdown(
    favorites: List<Favorite>,
    mode: ConnectInputMode,
    selectedFavorite: Favorite?,
    enabled: Boolean,
    onSelectFavorite: (String) -> Unit,
    onSelectDirectInput: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var expanded by remember { mutableStateOf(false) }
    val directInputLabel = stringResource(R.string.connect_mode_direct_input)
    val selectedText =
        when (mode) {
            ConnectInputMode.FAVORITE -> selectedFavorite?.displayName ?: directInputLabel
            ConnectInputMode.DIRECT_INPUT -> directInputLabel
        }

    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { nextExpanded ->
            if (enabled) {
                expanded = nextExpanded
            }
        },
        modifier = modifier.fillMaxWidth(),
    ) {
        OutlinedTextField(
            value = selectedText,
            onValueChange = {},
            modifier =
                Modifier
                    .menuAnchor(
                        type = ExposedDropdownMenuAnchorType.PrimaryNotEditable,
                        enabled = enabled,
                    ).fillMaxWidth(),
            enabled = enabled,
            readOnly = true,
            singleLine = true,
            label = {
                Text(
                    text = stringResource(R.string.connect_target_label),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            },
            trailingIcon = {
                ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded)
            },
        )

        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            containerColor = ImtwolTheme.colors.surfaceElevated,
        ) {
            favorites.forEach { favorite ->
                DropdownMenuItem(
                    text = {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                text = favorite.displayName,
                                style = MaterialTheme.typography.bodyLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = WolTargetFormatter.formatSummary(favorite.target),
                                style = MaterialTheme.typography.bodySmall,
                                color = ImtwolTheme.colors.onBackgroundMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    },
                    onClick = {
                        expanded = false
                        onSelectFavorite(favorite.id)
                    },
                )
            }
            HorizontalDivider(color = ImtwolTheme.colors.divider)
            DropdownMenuItem(
                text = {
                    Text(
                        text = directInputLabel,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                onClick = {
                    expanded = false
                    onSelectDirectInput()
                },
            )
        }
    }
}

@Composable
private fun SaveToFavoriteCheckboxRow(
    checked: Boolean,
    enabled: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clip(MaterialTheme.shapes.small)
                .toggleable(
                    value = checked,
                    enabled = enabled,
                    role = Role.Checkbox,
                    onValueChange = onCheckedChange,
                ).padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(
            checked = checked,
            onCheckedChange = null,
            enabled = enabled,
            colors =
                CheckboxDefaults.colors(
                    checkedColor = ImtwolTheme.colors.brand,
                    uncheckedColor = ImtwolTheme.colors.border,
                    checkmarkColor = ImtwolTheme.colors.onBrand,
                    disabledCheckedColor = ImtwolTheme.colors.onBackground.copy(alpha = 0.38f),
                    disabledUncheckedColor = ImtwolTheme.colors.border.copy(alpha = 0.38f),
                ),
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = stringResource(R.string.connect_save_to_favorite_label),
            style = MaterialTheme.typography.bodyLarge,
            color =
                if (enabled) {
                    ImtwolTheme.colors.onBackground
                } else {
                    ImtwolTheme.colors.onBackgroundMuted
                },
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun ConnectActionButton(
    isSending: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val sendingDescription = stringResource(R.string.connect_sending_cd)

    Button(
        onClick = onClick,
        modifier = modifier.size(CONNECT_BUTTON_SIZE),
        enabled = !isSending,
        shape = CircleShape,
        elevation =
            ButtonDefaults.buttonElevation(
                defaultElevation = CONNECT_BUTTON_DEFAULT_ELEVATION,
                pressedElevation = CONNECT_BUTTON_PRESSED_ELEVATION,
                focusedElevation = CONNECT_BUTTON_FOCUSED_ELEVATION,
                hoveredElevation = CONNECT_BUTTON_HOVERED_ELEVATION,
                disabledElevation = CONNECT_BUTTON_DISABLED_ELEVATION,
            ),
        contentPadding = PaddingValues(12.dp),
        colors =
            ButtonDefaults.buttonColors(
                containerColor = ImtwolTheme.colors.brand,
                contentColor = ImtwolTheme.colors.onBrand,
                disabledContainerColor = ImtwolTheme.colors.brand.copy(alpha = 0.72f),
                disabledContentColor = ImtwolTheme.colors.onBrand,
            ),
    ) {
        if (isSending) {
            CircularProgressIndicator(
                modifier =
                    Modifier
                        .size(CONNECT_BUTTON_PROGRESS_SIZE)
                        .semantics {
                            contentDescription = sendingDescription
                        },
                color = ImtwolTheme.colors.onBrand,
                strokeWidth = 3.dp,
            )
        } else {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_power_settings_new),
                    contentDescription = null,
                    modifier = Modifier.size(CONNECT_BUTTON_ICON_SIZE),
                )
                Text(
                    text = stringResource(R.string.action_connect),
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

private val PreviewFavorite =
    Favorite(
        id = "preview-1",
        target =
            WolTarget(
                macAddress = "AA:BB:CC:DD:EE:FF",
                host = TargetHost.Broadcast,
                port = 9,
            ),
        alias = "Home desktop",
        createdAtEpochMillis = 1_000L,
    )

@Preview(name = "Favorite Mode Light (EN)", locale = "en", showBackground = true)
@Preview(name = "Favorite Mode Light (KO)", locale = "ko", showBackground = true)
@Composable
private fun ConnectContentFavoriteLightPreview() {
    ImtwolTheme(themeMode = ThemeMode.LIGHT) {
        Surface(color = ImtwolTheme.colors.background) {
            ConnectContent(
                uiState =
                    ConnectUiState(
                        mode = ConnectInputMode.FAVORITE,
                        isAdEnabled = true,
                        favorites = listOf(PreviewFavorite),
                        selectedFavoriteId = PreviewFavorite.id,
                    ),
                onIntent = {},
                adBannerContent = { SampleAdBanner(it) },
            )
        }
    }
}

@Preview(name = "Favorite Mode Dark (EN)", locale = "en", showBackground = true)
@Preview(name = "Favorite Mode Dark (KO)", locale = "ko", showBackground = true)
@Composable
private fun ConnectContentFavoriteDarkPreview() {
    ImtwolTheme(themeMode = ThemeMode.DARK) {
        Surface(color = ImtwolTheme.colors.background) {
            ConnectContent(
                uiState =
                    ConnectUiState(
                        mode = ConnectInputMode.FAVORITE,
                        isAdEnabled = true,
                        favorites = listOf(PreviewFavorite),
                        selectedFavoriteId = PreviewFavorite.id,
                    ),
                onIntent = {},
                adBannerContent = { SampleAdBanner(it) },
            )
        }
    }
}

@Preview(name = "Direct Input Light (EN)", locale = "en", showBackground = true)
@Preview(name = "Direct Input Light (KO)", locale = "ko", showBackground = true)
@Composable
private fun ConnectContentDirectInputLightPreview() {
    ImtwolTheme(themeMode = ThemeMode.LIGHT) {
        Surface(color = ImtwolTheme.colors.background) {
            ConnectContent(
                uiState =
                    ConnectUiState(
                        mode = ConnectInputMode.DIRECT_INPUT,
                        macInput = "AA:BB:CC:DD:EE:FF",
                        shouldSaveToFavorite = true,
                    ),
                onIntent = {},
            )
        }
    }
}

@Preview(name = "Temporary Mode Dark (EN)", locale = "en", showBackground = true)
@Preview(name = "Temporary Mode Dark (KO)", locale = "ko", showBackground = true)
@Composable
private fun ConnectContentTemporaryDarkPreview() {
    ImtwolTheme(themeMode = ThemeMode.DARK) {
        Surface(color = ImtwolTheme.colors.background) {
            ConnectContent(
                uiState =
                    ConnectUiState(
                        mode = ConnectInputMode.DIRECT_INPUT,
                        isTemporaryMode = true,
                        inputErrors = WolInputErrors(macError = MacValidationError.BLANK),
                    ),
                onIntent = {},
            )
        }
    }
}
