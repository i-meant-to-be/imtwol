package com.imeanttobe.wol.feature.favoriteadd

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.imeanttobe.wol.domain.model.MacValidationError
import com.imeanttobe.wol.domain.model.ThemeMode
import com.imeanttobe.wol.domain.model.WolInputErrors
import com.imeanttobe.wol.feature.R
import com.imeanttobe.wol.feature.common.UiText
import com.imeanttobe.wol.feature.common.asString
import com.imeanttobe.wol.feature.component.ImtwolSnackbarHost
import com.imeanttobe.wol.feature.component.TemporaryModeBanner
import com.imeanttobe.wol.feature.component.WolTargetInputForm
import com.imeanttobe.wol.feature.theme.ImtwolTheme
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

private val SAVE_BUTTON_MIN_HEIGHT = 52.dp
private val SAVE_PROGRESS_SIZE = 20.dp

@Composable
fun FavoriteAddScreen(
    favoriteId: String?,
    onNavigateBack: () -> Unit,
    onSaved: (UiText) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: FavoriteAddViewModel =
        hiltViewModel<FavoriteAddViewModel, FavoriteAddViewModel.Factory>(
            key = favoriteId ?: "new-favorite",
            creationCallback = { factory -> factory.create(favoriteId) },
        ),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current
    val currentOnNavigateBack by rememberUpdatedState(onNavigateBack)
    val currentOnSaved by rememberUpdatedState(onSaved)

    LaunchedEffect(viewModel) {
        var snackbarJob: Job? = null
        viewModel.effect.collect { effect ->
            when (effect) {
                is FavoriteAddEffect.ShowSnackbar -> {
                    snackbarJob?.cancel()
                    snackbarHostState.currentSnackbarData?.dismiss()
                    snackbarJob =
                        launch {
                            snackbarHostState.showSnackbar(effect.message.asString(context))
                        }
                }

                FavoriteAddEffect.NavigateBack -> {
                    currentOnNavigateBack()
                }

                is FavoriteAddEffect.NavigateBackWithSavedMessage -> {
                    currentOnSaved(effect.message)
                }
            }
        }
    }

    FavoriteAddContent(
        uiState = uiState,
        onIntent = viewModel::onIntent,
        snackbarHostState = snackbarHostState,
        modifier = modifier,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FavoriteAddContent(
    uiState: FavoriteAddUiState,
    onIntent: (FavoriteAddIntent) -> Unit,
    snackbarHostState: SnackbarHostState,
    modifier: Modifier = Modifier,
) {
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val titleResId =
        if (uiState.isEditMode) {
            R.string.favorite_edit_title
        } else {
            R.string.favorite_add_title
        }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = ImtwolTheme.colors.background,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = stringResource(id = titleResId),
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 1,
                    )
                },
                navigationIcon = {
                    IconButton(onClick = { onIntent(FavoriteAddIntent.ClickBack) }) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_arrow_back),
                            contentDescription = stringResource(id = R.string.action_navigate_back),
                        )
                    }
                },
                colors =
                    TopAppBarDefaults.topAppBarColors(
                        containerColor = ImtwolTheme.colors.background,
                        scrolledContainerColor = ImtwolTheme.colors.background,
                        titleContentColor = ImtwolTheme.colors.onBackground,
                        navigationIconContentColor = ImtwolTheme.colors.onBackground,
                    ),
            )
        },
        snackbarHost = {
            ImtwolSnackbarHost(hostState = snackbarHostState)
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
            when {
                uiState.isLoading -> {
                    val loadingCd = stringResource(id = R.string.favorite_edit_loading_cd)
                    CircularProgressIndicator(
                        modifier =
                            Modifier
                                .align(Alignment.Center)
                                .semantics { contentDescription = loadingCd },
                    )
                }

                uiState.isTargetMissing -> {
                    Column(
                        modifier =
                            Modifier
                                .align(Alignment.Center)
                                .padding(horizontal = 24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        Text(
                            text = stringResource(id = R.string.error_favorite_not_found),
                            style = MaterialTheme.typography.bodyLarge,
                            color = ImtwolTheme.colors.onBackgroundMuted,
                            textAlign = TextAlign.Center,
                        )
                        OutlinedButton(onClick = { onIntent(FavoriteAddIntent.ClickBack) }) {
                            Text(
                                text = stringResource(id = R.string.favorite_edit_missing_action),
                                style = MaterialTheme.typography.labelLarge,
                            )
                        }
                    }
                }

                else -> {
                    Column(
                        modifier =
                            Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState())
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        if (uiState.isTemporaryMode) {
                            TemporaryModeBanner()
                        }

                        WolTargetInputForm(
                            macInput = uiState.macInput,
                            onMacChange = { onIntent(FavoriteAddIntent.ChangeMac(it)) },
                            hostInput = uiState.hostInput,
                            onHostChange = { onIntent(FavoriteAddIntent.ChangeHost(it)) },
                            portInput = uiState.portInput,
                            onPortChange = { onIntent(FavoriteAddIntent.ChangePort(it)) },
                            aliasInput = uiState.aliasInput,
                            onAliasChange = { onIntent(FavoriteAddIntent.ChangeAlias(it)) },
                            errors = uiState.inputErrors,
                            enabled = uiState.canEditForm,
                            onDoneAction = {
                                focusManager.clearFocus()
                                keyboardController?.hide()
                                onIntent(FavoriteAddIntent.ClickSave)
                            },
                        )

                        val saveButtonColors =
                            if (uiState.isSaving) {
                                ButtonDefaults.buttonColors(
                                    containerColor = ImtwolTheme.colors.brand,
                                    contentColor = ImtwolTheme.colors.onBrand,
                                    disabledContainerColor = ImtwolTheme.colors.brand.copy(alpha = 0.72f),
                                    disabledContentColor = ImtwolTheme.colors.onBrand,
                                )
                            } else {
                                ButtonDefaults.buttonColors(
                                    containerColor = ImtwolTheme.colors.brand,
                                    contentColor = ImtwolTheme.colors.onBrand,
                                )
                            }

                        Button(
                            onClick = {
                                focusManager.clearFocus()
                                keyboardController?.hide()
                                onIntent(FavoriteAddIntent.ClickSave)
                            },
                            enabled = uiState.canSave,
                            colors = saveButtonColors,
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = SAVE_BUTTON_MIN_HEIGHT),
                        ) {
                            if (uiState.isSaving) {
                                val savingCd = stringResource(id = R.string.favorite_add_saving_cd)
                                CircularProgressIndicator(
                                    modifier =
                                        Modifier
                                            .size(SAVE_PROGRESS_SIZE)
                                            .semantics { contentDescription = savingCd },
                                    strokeWidth = 2.5.dp,
                                    color = ImtwolTheme.colors.onBrand,
                                )
                            } else {
                                Text(
                                    text = stringResource(id = R.string.action_save),
                                    style = MaterialTheme.typography.labelLarge,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Preview(name = "Add Light (EN)", locale = "en", showBackground = true)
@Preview(name = "Add Light (KO)", locale = "ko", showBackground = true)
@Composable
private fun FavoriteAddLightPreview() {
    ImtwolTheme(themeMode = ThemeMode.LIGHT) {
        FavoriteAddContent(
            uiState =
                FavoriteAddUiState(
                    macInput = "AA:BB:CC:DD:EE:FF",
                    hostInput = "home.example.com",
                    portInput = "9",
                    aliasInput = "Home desktop",
                ),
            onIntent = {},
            snackbarHostState = remember { SnackbarHostState() },
        )
    }
}

@Preview(name = "Edit Dark (EN)", locale = "en", showBackground = true)
@Preview(name = "Edit Dark (KO)", locale = "ko", showBackground = true)
@Composable
private fun FavoriteEditDarkPreview() {
    ImtwolTheme(themeMode = ThemeMode.DARK) {
        FavoriteAddContent(
            uiState =
                FavoriteAddUiState(
                    favoriteId = "fav-1",
                    macInput = "AA:BB:CC:DD:EE:FF",
                    hostInput = "",
                    portInput = "9",
                    aliasInput = "Home desktop",
                    inputErrors = WolInputErrors(macError = MacValidationError.INVALID_FORMAT),
                ),
            onIntent = {},
            snackbarHostState = remember { SnackbarHostState() },
        )
    }
}

@Preview(name = "Missing Target Dark (KO)", locale = "ko", showBackground = true)
@Composable
private fun FavoriteEditMissingPreview() {
    ImtwolTheme(themeMode = ThemeMode.DARK) {
        FavoriteAddContent(
            uiState =
                FavoriteAddUiState(
                    favoriteId = "missing-id",
                    isTargetMissing = true,
                ),
            onIntent = {},
            snackbarHostState = remember { SnackbarHostState() },
        )
    }
}
