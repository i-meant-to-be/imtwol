package com.imeanttobe.wol.feature.main

import com.imeanttobe.wol.domain.model.AppLanguage
import com.imeanttobe.wol.domain.model.ThemeMode
import com.imeanttobe.wol.feature.common.UiText

sealed interface SettingsDialog {
    data object ThemeSelection : SettingsDialog

    data object LanguageSelection : SettingsDialog

    data object ClearHistoriesConfirm : SettingsDialog

    data object WolGuide : SettingsDialog

    data object PrivacyPolicy : SettingsDialog

    data object OpenSourceLicenses : SettingsDialog
}

data class SettingsUiState(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val appLanguage: AppLanguage = AppLanguage.SYSTEM,
    val historyCount: Int = 0,
    val isTemporaryMode: Boolean = false,
    val isClearingHistories: Boolean = false,
    val activeDialog: SettingsDialog? = null,
) {
    val canModifyStorage: Boolean
        get() = !isTemporaryMode

    val canClearHistories: Boolean
        get() = !isTemporaryMode && historyCount > 0 && !isClearingHistories
}

sealed interface SettingsIntent {
    data object ClickThemeSetting : SettingsIntent

    data class SelectThemeMode(
        val themeMode: ThemeMode,
    ) : SettingsIntent

    data object ClickLanguageSetting : SettingsIntent

    data class SelectAppLanguage(
        val language: AppLanguage,
    ) : SettingsIntent

    data object ClickClearHistories : SettingsIntent

    data object ConfirmClearHistories : SettingsIntent

    data object ClickWolGuide : SettingsIntent

    data object ClickPrivacyPolicy : SettingsIntent

    data object ClickOpenSourceLicenses : SettingsIntent

    data object DismissDialog : SettingsIntent
}

sealed interface SettingsEffect {
    data class ShowSnackbar(
        val message: UiText,
    ) : SettingsEffect
}
