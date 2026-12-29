package com.imeanttobe.wol.feature.favoriteadd

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.imeanttobe.wol.domain.model.StorageMode
import com.imeanttobe.wol.domain.model.StorageWriteError
import com.imeanttobe.wol.domain.model.WolInputErrors
import com.imeanttobe.wol.domain.model.WolTargetInput
import com.imeanttobe.wol.domain.usecase.AddFavoriteUseCase
import com.imeanttobe.wol.domain.usecase.ObserveAppSnapshotUseCase
import com.imeanttobe.wol.domain.usecase.ObserveStorageModeUseCase
import com.imeanttobe.wol.domain.usecase.SaveFavoriteResult
import com.imeanttobe.wol.domain.usecase.UpdateFavoriteUseCase
import com.imeanttobe.wol.feature.R
import com.imeanttobe.wol.feature.common.UiText
import com.imeanttobe.wol.feature.common.WolMessageMapper
import com.imeanttobe.wol.feature.common.WolTargetFormatter
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@HiltViewModel(assistedFactory = FavoriteAddViewModel.Factory::class)
class FavoriteAddViewModel
    @AssistedInject
    constructor(
        @Assisted private val favoriteId: String?,
        private val observeAppSnapshotUseCase: ObserveAppSnapshotUseCase,
        private val observeStorageModeUseCase: ObserveStorageModeUseCase,
        private val addFavoriteUseCase: AddFavoriteUseCase,
        private val updateFavoriteUseCase: UpdateFavoriteUseCase,
    ) : ViewModel() {
        @AssistedFactory
        interface Factory {
            fun create(favoriteId: String?): FavoriteAddViewModel
        }

        private val _uiState =
            MutableStateFlow(
                FavoriteAddUiState(
                    favoriteId = favoriteId,
                    isLoading = favoriteId != null,
                ),
            )
        val uiState: StateFlow<FavoriteAddUiState> = _uiState.asStateFlow()

        private val _effect = Channel<FavoriteAddEffect>(Channel.BUFFERED)
        val effect: Flow<FavoriteAddEffect> = _effect.receiveAsFlow()

        init {
            observeStorageMode()
            if (favoriteId != null) {
                loadFavoriteForEdit(favoriteId)
            }
        }

        fun onIntent(intent: FavoriteAddIntent) {
            when (intent) {
                is FavoriteAddIntent.ChangeMac -> {
                    _uiState.update {
                        it.copy(
                            macInput = intent.value,
                            inputErrors = it.inputErrors.copy(macError = null),
                        )
                    }
                }

                is FavoriteAddIntent.ChangeHost -> {
                    _uiState.update {
                        it.copy(
                            hostInput = intent.value,
                            inputErrors = it.inputErrors.copy(hostError = null),
                        )
                    }
                }

                is FavoriteAddIntent.ChangePort -> {
                    _uiState.update {
                        it.copy(
                            portInput = intent.value,
                            inputErrors = it.inputErrors.copy(portError = null),
                        )
                    }
                }

                is FavoriteAddIntent.ChangeAlias -> {
                    _uiState.update {
                        it.copy(aliasInput = intent.value)
                    }
                }

                FavoriteAddIntent.ClickSave -> {
                    saveFavorite()
                }

                FavoriteAddIntent.ClickBack -> {
                    viewModelScope.launch {
                        _effect.send(FavoriteAddEffect.NavigateBack)
                    }
                }
            }
        }

        private fun observeStorageMode() {
            viewModelScope.launch {
                observeStorageModeUseCase().collect { storageMode ->
                    _uiState.update { current ->
                        current.copy(isTemporaryMode = storageMode == StorageMode.TEMPORARY)
                    }
                }
            }
        }

        private fun loadFavoriteForEdit(targetId: String) {
            viewModelScope.launch {
                val storageMode = observeStorageModeUseCase().first()
                if (storageMode == StorageMode.TEMPORARY) {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            isTemporaryMode = true,
                        )
                    }
                    return@launch
                }

                val snapshot = observeAppSnapshotUseCase().first()
                val existing = snapshot.favorites.firstOrNull { it.id == targetId }
                if (existing == null) {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            isTargetMissing = true,
                        )
                    }
                } else {
                    _uiState.update {
                        it.copy(
                            macInput = existing.target.macAddress,
                            hostInput = WolTargetFormatter.formatHostInput(existing.target.host),
                            portInput = existing.target.port.toString(),
                            aliasInput = existing.alias,
                            isLoading = false,
                            isTargetMissing = false,
                        )
                    }
                }
            }
        }

        private fun saveFavorite() {
            val current = _uiState.value
            if (current.isSaving || current.isLoading || current.isTargetMissing) {
                return
            }
            if (current.isTemporaryMode) {
                viewModelScope.launch {
                    _effect.send(
                        FavoriteAddEffect.ShowSnackbar(
                            WolMessageMapper.toMessage(StorageWriteError.BlockedInTemporaryMode),
                        ),
                    )
                }
                return
            }

            val input =
                WolTargetInput(
                    macAddress = current.macInput,
                    host = current.hostInput,
                    port = current.portInput,
                    alias = current.aliasInput,
                )

            _uiState.update { it.copy(isSaving = true) }

            viewModelScope.launch {
                val result =
                    try {
                        val editTargetId = current.favoriteId
                        if (editTargetId == null) {
                            addFavoriteUseCase(input)
                        } else {
                            updateFavoriteUseCase(favoriteId = editTargetId, input = input)
                        }
                    } catch (cancellationException: CancellationException) {
                        _uiState.update { it.copy(isSaving = false) }
                        throw cancellationException
                    }

                handleSaveResult(result = result, isEditMode = current.isEditMode)
            }
        }

        private suspend fun handleSaveResult(
            result: SaveFavoriteResult,
            isEditMode: Boolean,
        ) {
            when (result) {
                is SaveFavoriteResult.ValidationFailed -> {
                    _uiState.update {
                        it.copy(
                            isSaving = false,
                            inputErrors = result.errors,
                        )
                    }
                }

                SaveFavoriteResult.ExactAlarmPermissionRequired -> {
                    _uiState.update { it.copy(isSaving = false) }
                }

                is SaveFavoriteResult.Saved -> {
                    _uiState.update {
                        it.copy(
                            isSaving = false,
                            inputErrors = WolInputErrors(),
                        )
                    }
                    val savedMessageResId =
                        if (isEditMode) {
                            R.string.favorite_edit_saved_message
                        } else {
                            R.string.favorite_add_saved_message
                        }
                    _effect.send(
                        FavoriteAddEffect.NavigateBackWithSavedMessage(
                            UiText.StringResource(savedMessageResId),
                        ),
                    )
                }

                is SaveFavoriteResult.Failed -> {
                    _uiState.update { it.copy(isSaving = false) }
                    _effect.send(
                        FavoriteAddEffect.ShowSnackbar(
                            WolMessageMapper.toMessage(result.error),
                        ),
                    )
                }
            }
        }
    }
