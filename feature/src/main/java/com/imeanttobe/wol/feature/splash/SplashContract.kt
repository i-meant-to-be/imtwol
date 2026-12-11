package com.imeanttobe.wol.feature.splash

import com.imeanttobe.wol.feature.common.UiText

data class SplashUiState(
    val isLoading: Boolean = true,
    val isLoadingIndicatorVisible: Boolean = false,
    val isCorruptionDialogVisible: Boolean = false,
    val isProcessingRecovery: Boolean = false,
    val recoveryErrorMessage: UiText? = null,
)

sealed interface SplashIntent {
    data object ClickResetStorage : SplashIntent

    data object ClickContinueTemporaryMode : SplashIntent
}

sealed interface SplashEffect {
    data class NavigateToMain(
        val initialSnackbarMessage: UiText? = null,
    ) : SplashEffect
}
