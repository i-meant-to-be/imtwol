package com.imeanttobe.wol.feature.main

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.imeanttobe.wol.domain.model.AppLanguage
import com.imeanttobe.wol.domain.model.StorageMode
import com.imeanttobe.wol.domain.model.StorageWriteError
import com.imeanttobe.wol.domain.model.StorageWriteResult
import com.imeanttobe.wol.domain.model.ThemeMode
import com.imeanttobe.wol.domain.usecase.ClearHistoriesUseCase
import com.imeanttobe.wol.domain.usecase.ObserveAppLanguageUseCase
import com.imeanttobe.wol.domain.usecase.ObserveAppSnapshotUseCase
import com.imeanttobe.wol.domain.usecase.ObserveStorageModeUseCase
import com.imeanttobe.wol.domain.usecase.UpdateAdEnabledUseCase
import com.imeanttobe.wol.domain.usecase.UpdateAppLanguageUseCase
import com.imeanttobe.wol.domain.usecase.UpdateThemeModeUseCase
import com.imeanttobe.wol.feature.R
import com.imeanttobe.wol.feature.common.UiText
import com.imeanttobe.wol.feature.common.WolMessageMapper
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel
    @Inject
    constructor(
        private val observeAppSnapshotUseCase: ObserveAppSnapshotUseCase,
        private val observeStorageModeUseCase: ObserveStorageModeUseCase,
        private val observeAppLanguageUseCase: ObserveAppLanguageUseCase,
        private val updateThemeModeUseCase: UpdateThemeModeUseCase,
        private val updateAdEnabledUseCase: UpdateAdEnabledUseCase,
        private val updateAppLanguageUseCase: UpdateAppLanguageUseCase,
        private val clearHistoriesUseCase: ClearHistoriesUseCase,
    ) : ViewModel() {
        private val _uiState = MutableStateFlow(SettingsUiState())
        val uiState: StateFlow<SettingsUiState> = _uiState.asStateFlow()

        private val _effect = Channel<SettingsEffect>(Channel.BUFFERED)
        val effect: Flow<SettingsEffect> = _effect.receiveAsFlow()

        init {
            observeState()
        }

        fun onIntent(intent: SettingsIntent) {
            when (intent) {
                SettingsIntent.ClickThemeSetting -> openThemeSelection()

                is SettingsIntent.SelectThemeMode -> selectThemeMode(intent.themeMode)

                SettingsIntent.ClickLanguageSetting -> openDialog(SettingsDialog.LanguageSelection)

                is SettingsIntent.SelectAppLanguage -> selectAppLanguage(intent.language)

                is SettingsIntent.ToggleAdEnabled -> toggleAdEnabled(intent.enabled)

                SettingsIntent.ConfirmDisableAds -> confirmDisableAds()

                SettingsIntent.ClickExportFavorites,
                SettingsIntent.ClickImportFavorites,
                -> Unit

                SettingsIntent.ClickClearHistories -> openClearHistoriesConfirm()

                SettingsIntent.ConfirmClearHistories -> confirmClearHistories()

                SettingsIntent.ClickWolGuide -> openDialog(SettingsDialog.WolGuide)

                SettingsIntent.ClickPrivacyPolicy -> openDialog(SettingsDialog.PrivacyPolicy)

                SettingsIntent.ClickOpenSourceLicenses -> openDialog(SettingsDialog.OpenSourceLicenses)

                SettingsIntent.DismissDialog -> dismissDialog()
            }
        }

        private fun observeState() {
            viewModelScope.launch {
                combine(
                    observeAppSnapshotUseCase(),
                    observeStorageModeUseCase(),
                    observeAppLanguageUseCase(),
                ) { snapshot, storageMode, appLanguage ->
                    Triple(snapshot, storageMode, appLanguage)
                }.collect { (snapshot, storageMode, appLanguage) ->
                    val isTemporaryMode = storageMode == StorageMode.TEMPORARY
                    val favoriteCount = if (isTemporaryMode) 0 else snapshot.favorites.size
                    val historyCount = if (isTemporaryMode) 0 else snapshot.histories.size

                    _uiState.update { current ->
                        val nextDialog =
                            if (isTemporaryMode && current.activeDialog.requiresPersistentStorage()) {
                                null
                            } else {
                                current.activeDialog
                            }
                        current.copy(
                            themeMode = snapshot.themeMode,
                            isAdEnabled = snapshot.isAdEnabled,
                            appLanguage = appLanguage,
                            favoriteCount = favoriteCount,
                            historyCount = historyCount,
                            isTemporaryMode = isTemporaryMode,
                            activeDialog = nextDialog,
                        )
                    }
                }
            }
        }

        private fun openThemeSelection() {
            if (rejectIfTemporaryMode()) {
                return
            }
            openDialog(SettingsDialog.ThemeSelection)
        }

        private fun selectThemeMode(themeMode: ThemeMode) {
            if (rejectIfTemporaryMode()) {
                _uiState.update { it.copy(activeDialog = null) }
                return
            }
            val currentTheme = _uiState.value.themeMode
            _uiState.update { it.copy(activeDialog = null) }
            if (currentTheme == themeMode) {
                return
            }

            viewModelScope.launch {
                when (val result = updateThemeModeUseCase(themeMode)) {
                    is StorageWriteResult.Success -> {
                        Unit
                    }

                    is StorageWriteResult.Failure -> {
                        _effect.send(SettingsEffect.ShowSnackbar(WolMessageMapper.toMessage(result.error)))
                    }
                }
            }
        }

        private fun toggleAdEnabled(enabled: Boolean) {
            if (rejectIfTemporaryMode() || _uiState.value.isAdEnabled == enabled) {
                return
            }
            if (enabled) {
                updateAdEnabled(true)
            } else {
                openDialog(SettingsDialog.DisableAdsConfirm)
            }
        }

        private fun confirmDisableAds() {
            if (_uiState.value.activeDialog != SettingsDialog.DisableAdsConfirm) {
                return
            }
            dismissDialog()
            if (!rejectIfTemporaryMode()) {
                updateAdEnabled(false)
            }
        }

        private fun updateAdEnabled(enabled: Boolean) {
            viewModelScope.launch {
                val result = updateAdEnabledUseCase(enabled)
                if (result is StorageWriteResult.Failure) {
                    _effect.send(SettingsEffect.ShowSnackbar(WolMessageMapper.toMessage(result.error)))
                }
            }
        }

        private fun selectAppLanguage(language: AppLanguage) {
            val currentLanguage = _uiState.value.appLanguage
            _uiState.update { it.copy(activeDialog = null) }
            if (currentLanguage == language) {
                return
            }

            viewModelScope.launch {
                updateAppLanguageUseCase(language)
            }
        }

        private fun openClearHistoriesConfirm() {
            if (rejectIfTemporaryMode()) {
                return
            }
            val current = _uiState.value
            if (current.historyCount <= 0 || current.isClearingHistories) {
                return
            }
            openDialog(SettingsDialog.ClearHistoriesConfirm)
        }

        private fun confirmClearHistories() {
            if (rejectIfTemporaryMode()) {
                _uiState.update { it.copy(activeDialog = null) }
                return
            }
            if (_uiState.value.isClearingHistories) {
                return
            }

            _uiState.update { it.copy(isClearingHistories = true) }

            viewModelScope.launch {
                val result =
                    try {
                        clearHistoriesUseCase()
                    } catch (cancellationException: CancellationException) {
                        _uiState.update { it.copy(isClearingHistories = false) }
                        throw cancellationException
                    }

                _uiState.update {
                    it.copy(
                        isClearingHistories = false,
                        activeDialog = null,
                    )
                }

                when (result) {
                    is StorageWriteResult.Success -> {
                        _effect.send(
                            SettingsEffect.ShowSnackbar(
                                UiText.StringResource(R.string.settings_clear_histories_success),
                            ),
                        )
                    }

                    is StorageWriteResult.Failure -> {
                        _effect.send(
                            SettingsEffect.ShowSnackbar(WolMessageMapper.toMessage(result.error)),
                        )
                    }
                }
            }
        }

        private fun openDialog(dialog: SettingsDialog) {
            _uiState.update { it.copy(activeDialog = dialog) }
        }

        private fun dismissDialog() {
            if (_uiState.value.isClearingHistories) {
                return
            }
            _uiState.update { it.copy(activeDialog = null) }
        }

        private fun rejectIfTemporaryMode(): Boolean {
            if (!_uiState.value.isTemporaryMode) {
                return false
            }
            viewModelScope.launch {
                _effect.send(
                    SettingsEffect.ShowSnackbar(
                        WolMessageMapper.toMessage(StorageWriteError.BlockedInTemporaryMode),
                    ),
                )
            }
            return true
        }

        private fun SettingsDialog?.requiresPersistentStorage(): Boolean =
            this == SettingsDialog.ThemeSelection || this == SettingsDialog.ClearHistoriesConfirm ||
                this == SettingsDialog.DisableAdsConfirm
    }
