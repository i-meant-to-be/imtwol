package com.imeanttobe.wol.feature.main

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.imeanttobe.wol.domain.model.FavoriteImportResult
import com.imeanttobe.wol.domain.model.StorageMode
import com.imeanttobe.wol.domain.model.StorageWriteError
import com.imeanttobe.wol.domain.usecase.ExportFavoritesUseCase
import com.imeanttobe.wol.domain.usecase.ImportFavoritesUseCase
import com.imeanttobe.wol.domain.usecase.ObserveAppSnapshotUseCase
import com.imeanttobe.wol.domain.usecase.ObserveStorageModeUseCase
import com.imeanttobe.wol.feature.R
import com.imeanttobe.wol.feature.common.FavoriteBackupFileContract
import com.imeanttobe.wol.feature.common.FavoriteBackupMessageMapper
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
class FavoriteTransferViewModel
    @Inject
    constructor(
        private val observeAppSnapshotUseCase: ObserveAppSnapshotUseCase,
        private val observeStorageModeUseCase: ObserveStorageModeUseCase,
        private val exportFavoritesUseCase: ExportFavoritesUseCase,
        private val importFavoritesUseCase: ImportFavoritesUseCase,
    ) : ViewModel() {
        private val _uiState = MutableStateFlow(FavoriteTransferUiState())
        val uiState: StateFlow<FavoriteTransferUiState> = _uiState.asStateFlow()

        private val _effect = Channel<FavoriteTransferEffect>(Channel.BUFFERED)
        val effect: Flow<FavoriteTransferEffect> = _effect.receiveAsFlow()

        init {
            observeState()
        }

        fun onIntent(intent: FavoriteTransferIntent) {
            when (intent) {
                FavoriteTransferIntent.ClickExport -> requestExport()
                is FavoriteTransferIntent.ExportToUri -> exportFavorites(intent.documentUri)
                FavoriteTransferIntent.ClickImport -> requestImport()
                is FavoriteTransferIntent.ImportFromUri -> importFavorites(intent.documentUri)
                FavoriteTransferIntent.OnPickerUnavailable -> emitPickerUnavailable()
            }
        }

        private fun observeState() {
            viewModelScope.launch {
                combine(
                    observeAppSnapshotUseCase(),
                    observeStorageModeUseCase(),
                ) { snapshot, storageMode ->
                    snapshot to storageMode
                }.collect { (snapshot, storageMode) ->
                    val isTemporaryMode = storageMode == StorageMode.TEMPORARY
                    val favoriteCount = if (isTemporaryMode) 0 else snapshot.favorites.size
                    _uiState.update { current ->
                        current.copy(
                            favoriteCount = favoriteCount,
                            isTemporaryMode = isTemporaryMode,
                        )
                    }
                }
            }
        }

        private fun requestExport() {
            if (rejectIfTemporaryMode() || !_uiState.value.canExport) {
                return
            }
            viewModelScope.launch {
                _effect.send(
                    FavoriteTransferEffect.LaunchExportPicker(
                        suggestedFileName = FavoriteBackupFileContract.defaultExportFileName(),
                    ),
                )
            }
        }

        private fun exportFavorites(documentUri: String) {
            if (rejectIfTemporaryMode() || _uiState.value.isTransferring) {
                return
            }
            _uiState.update { it.copy(isExporting = true) }

            viewModelScope.launch {
                val result =
                    try {
                        exportFavoritesUseCase(documentUri)
                    } catch (cancellationException: CancellationException) {
                        _uiState.update { it.copy(isExporting = false) }
                        throw cancellationException
                    }

                _uiState.update { it.copy(isExporting = false) }
                _effect.send(
                    FavoriteTransferEffect.ShowSnackbar(
                        FavoriteBackupMessageMapper.toMessage(result),
                    ),
                )
            }
        }

        private fun requestImport() {
            if (rejectIfTemporaryMode() || !_uiState.value.canImport) {
                return
            }
            viewModelScope.launch {
                _effect.send(FavoriteTransferEffect.LaunchImportPicker)
            }
        }

        private fun importFavorites(documentUri: String) {
            if (rejectIfTemporaryMode() || _uiState.value.isTransferring) {
                return
            }
            _uiState.update { it.copy(isImporting = true) }

            viewModelScope.launch {
                val result =
                    try {
                        importFavoritesUseCase(documentUri)
                    } catch (cancellationException: CancellationException) {
                        _uiState.update { it.copy(isImporting = false) }
                        throw cancellationException
                    }

                _uiState.update { it.copy(isImporting = false) }
                _effect.send(
                    FavoriteTransferEffect.ShowSnackbar(
                        message = FavoriteBackupMessageMapper.toMessage(result),
                        isLongDuration =
                            result is FavoriteImportResult.Success &&
                                result.summary.hasDisabledImportedSchedule,
                    ),
                )
            }
        }

        private fun emitPickerUnavailable() {
            viewModelScope.launch {
                _effect.send(
                    FavoriteTransferEffect.ShowSnackbar(
                        UiText.StringResource(R.string.error_favorite_backup_picker_unavailable),
                    ),
                )
            }
        }

        private fun rejectIfTemporaryMode(): Boolean {
            if (!_uiState.value.isTemporaryMode) {
                return false
            }
            viewModelScope.launch {
                _effect.send(
                    FavoriteTransferEffect.ShowSnackbar(
                        WolMessageMapper.toMessage(StorageWriteError.BlockedInTemporaryMode),
                    ),
                )
            }
            return true
        }
    }
