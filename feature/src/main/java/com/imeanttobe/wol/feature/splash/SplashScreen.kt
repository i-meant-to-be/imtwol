package com.imeanttobe.wol.feature.splash

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.imeanttobe.wol.domain.model.ThemeMode
import com.imeanttobe.wol.feature.R
import com.imeanttobe.wol.feature.common.UiText
import com.imeanttobe.wol.feature.common.asString
import com.imeanttobe.wol.feature.component.ImtwolBrandText
import com.imeanttobe.wol.feature.theme.ImtwolTheme

@Composable
fun SplashScreen(
    onNavigateToMain: (initialSnackbarMessage: UiText?) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SplashViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val currentOnNavigateToMain by rememberUpdatedState(onNavigateToMain)

    LaunchedEffect(viewModel) {
        viewModel.effect.collect { effect ->
            when (effect) {
                is SplashEffect.NavigateToMain -> {
                    currentOnNavigateToMain(effect.initialSnackbarMessage)
                }
            }
        }
    }

    SplashContent(
        uiState = uiState,
        onIntent = viewModel::onIntent,
        modifier = modifier,
    )
}

@Composable
fun SplashContent(
    uiState: SplashUiState,
    onIntent: (SplashIntent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val loadingDescription = stringResource(R.string.splash_loading_cd)

    Surface(
        modifier = modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .padding(horizontal = 24.dp),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Spacer(modifier = Modifier.height(INDICATOR_SLOT_HEIGHT))
                ImtwolBrandText()
                Box(
                    modifier = Modifier.height(INDICATOR_SLOT_HEIGHT),
                    contentAlignment = Alignment.BottomCenter,
                ) {
                    if (uiState.isLoadingIndicatorVisible) {
                        CircularProgressIndicator(
                            modifier = Modifier
                                .size(24.dp)
                                .semantics {
                                    contentDescription = loadingDescription
                                },
                            strokeWidth = 2.5.dp,
                        )
                    }
                }
            }
        }

        if (uiState.isCorruptionDialogVisible) {
            StorageCorruptedDialog(
                isProcessingRecovery = uiState.isProcessingRecovery,
                errorMessage = uiState.recoveryErrorMessage,
                onClickResetStorage = { onIntent(SplashIntent.ClickResetStorage) },
                onClickContinueTemporaryMode = { onIntent(SplashIntent.ClickContinueTemporaryMode) },
            )
        }
    }
}

@Composable
private fun StorageCorruptedDialog(
    isProcessingRecovery: Boolean,
    errorMessage: UiText?,
    onClickResetStorage: () -> Unit,
    onClickContinueTemporaryMode: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = {},
        properties = DialogProperties(
            dismissOnBackPress = false,
            dismissOnClickOutside = false,
        ),
        title = {
            Text(
                text = stringResource(R.string.splash_corrupted_dialog_title),
                style = MaterialTheme.typography.titleMedium,
            )
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = stringResource(R.string.splash_corrupted_dialog_description),
                    style = MaterialTheme.typography.bodyMedium,
                )
                if (errorMessage != null) {
                    Text(
                        text = errorMessage.asString(),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = onClickResetStorage,
                enabled = !isProcessingRecovery,
                colors = ButtonDefaults.textButtonColors(
                    contentColor = MaterialTheme.colorScheme.error,
                ),
            ) {
                Text(
                    text = stringResource(R.string.splash_action_reset_storage),
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        },
        dismissButton = {
            TextButton(
                onClick = onClickContinueTemporaryMode,
                enabled = !isProcessingRecovery,
            ) {
                Text(
                    text = stringResource(R.string.splash_action_continue_temporary),
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        },
    )
}

private val INDICATOR_SLOT_HEIGHT = 48.dp

@Preview(showBackground = true)
@Composable
private fun SplashContentDefaultLightPreview() {
    ImtwolTheme(themeMode = ThemeMode.LIGHT) {
        SplashContent(
            uiState = SplashUiState(
                isLoading = true,
                isLoadingIndicatorVisible = false,
            ),
            onIntent = {},
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun SplashContentLoadingDarkPreview() {
    ImtwolTheme(themeMode = ThemeMode.DARK) {
        SplashContent(
            uiState = SplashUiState(
                isLoading = true,
                isLoadingIndicatorVisible = true,
            ),
            onIntent = {},
        )
    }
}

@Preview(showBackground = true, locale = "en")
@Composable
private fun SplashContentCorruptedDialogEnLightPreview() {
    ImtwolTheme(themeMode = ThemeMode.LIGHT) {
        SplashContent(
            uiState = SplashUiState(
                isLoading = false,
                isCorruptionDialogVisible = true,
            ),
            onIntent = {},
        )
    }
}

@Preview(showBackground = true, locale = "ko")
@Composable
private fun SplashContentCorruptedDialogKoDarkPreview() {
    ImtwolTheme(themeMode = ThemeMode.DARK) {
        SplashContent(
            uiState = SplashUiState(
                isLoading = false,
                isCorruptionDialogVisible = true,
                recoveryErrorMessage = UiText.StringResource(R.string.splash_error_reset_failed),
            ),
            onIntent = {},
        )
    }
}
