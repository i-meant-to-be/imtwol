package com.imeanttobe.wol.feature.splash

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.imeanttobe.wol.domain.model.ThemeMode
import com.imeanttobe.wol.feature.R
import com.imeanttobe.wol.feature.common.UiText
import com.imeanttobe.wol.feature.common.asString
import com.imeanttobe.wol.feature.theme.ImtwolTheme

@Composable
fun SplashContent(
    uiState: SplashUiState,
    onIntent: (SplashIntent) -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.fillMaxSize(),
        color = ImtwolTheme.colors.background,
    ) {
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
        properties =
            DialogProperties(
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
                        color = ImtwolTheme.colors.error,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = onClickResetStorage,
                enabled = !isProcessingRecovery,
                colors =
                    ButtonDefaults.textButtonColors(
                        contentColor = ImtwolTheme.colors.error,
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

@Preview(showBackground = true, locale = "en")
@Composable
private fun SplashContentCorruptedDialogEnLightPreview() {
    ImtwolTheme(themeMode = ThemeMode.LIGHT) {
        SplashContent(
            uiState =
                SplashUiState(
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
            uiState =
                SplashUiState(
                    isLoading = false,
                    isCorruptionDialogVisible = true,
                    recoveryErrorMessage = UiText.StringResource(R.string.splash_error_reset_failed),
                ),
            onIntent = {},
        )
    }
}
