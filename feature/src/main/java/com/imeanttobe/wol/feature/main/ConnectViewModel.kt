package com.imeanttobe.wol.feature.main

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.imeanttobe.wol.domain.model.Favorite
import com.imeanttobe.wol.domain.model.StorageMode
import com.imeanttobe.wol.domain.model.StorageWriteResult
import com.imeanttobe.wol.domain.model.WolInputErrors
import com.imeanttobe.wol.domain.model.WolSendFailureReason
import com.imeanttobe.wol.domain.model.WolSendResult
import com.imeanttobe.wol.domain.model.WolTarget
import com.imeanttobe.wol.domain.model.WolTargetInput
import com.imeanttobe.wol.domain.usecase.ObserveAppSnapshotUseCase
import com.imeanttobe.wol.domain.usecase.ObserveStorageModeUseCase
import com.imeanttobe.wol.domain.usecase.SelectFavoriteUseCase
import com.imeanttobe.wol.domain.usecase.SendWakeOnLanResult
import com.imeanttobe.wol.domain.usecase.SendWakeOnLanUseCase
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
class ConnectViewModel
    @Inject
    constructor(
        private val observeAppSnapshotUseCase: ObserveAppSnapshotUseCase,
        private val observeStorageModeUseCase: ObserveStorageModeUseCase,
        private val selectFavoriteUseCase: SelectFavoriteUseCase,
        private val sendWakeOnLanUseCase: SendWakeOnLanUseCase,
    ) : ViewModel() {
        private val _uiState = MutableStateFlow(ConnectUiState())
        val uiState: StateFlow<ConnectUiState> = _uiState.asStateFlow()

        private val _effect = Channel<ConnectEffect>(Channel.BUFFERED)
        val effect: Flow<ConnectEffect> = _effect.receiveAsFlow()

        private var pendingPermissionRequest: PendingConnectRequest? = null

        init {
            observeState()
        }

        fun onIntent(intent: ConnectIntent) {
            when (intent) {
                is ConnectIntent.SelectFavorite -> {
                    selectFavorite(intent.favoriteId)
                }

                ConnectIntent.SelectDirectInput -> {
                    selectDirectInput()
                }

                is ConnectIntent.ChangeMac -> {
                    _uiState.update {
                        it.copy(
                            macInput = intent.value,
                            inputErrors = it.inputErrors.copy(macError = null),
                        )
                    }
                }

                is ConnectIntent.ChangeHost -> {
                    _uiState.update {
                        it.copy(
                            hostInput = intent.value,
                            inputErrors = it.inputErrors.copy(hostError = null),
                        )
                    }
                }

                is ConnectIntent.ChangePort -> {
                    _uiState.update {
                        it.copy(
                            portInput = intent.value,
                            inputErrors = it.inputErrors.copy(portError = null),
                        )
                    }
                }

                is ConnectIntent.ChangeAlias -> {
                    _uiState.update {
                        it.copy(aliasInput = intent.value)
                    }
                }

                is ConnectIntent.ToggleSaveToFavorite -> {
                    _uiState.update { current ->
                        if (current.isTemporaryMode) {
                            current.copy(shouldSaveToFavorite = false)
                        } else {
                            current.copy(shouldSaveToFavorite = intent.checked)
                        }
                    }
                }

                ConnectIntent.ClickConnect -> {
                    sendCurrentTarget(allowPermissionPrompt = true)
                }

                is ConnectIntent.OnLocalNetworkPermissionResult -> {
                    handleLocalNetworkPermissionResult(intent.granted)
                }
            }
        }

        private fun observeState() {
            viewModelScope.launch {
                var hasObservedSnapshot = false
                var previousHadFavorites = false

                combine(
                    observeAppSnapshotUseCase(),
                    observeStorageModeUseCase(),
                ) { snapshot, storageMode ->
                    snapshot to storageMode
                }.collect { (snapshot, storageMode) ->
                    val isTemporaryMode = storageMode == StorageMode.TEMPORARY
                    val sortedFavorites =
                        if (isTemporaryMode) {
                            emptyList()
                        } else {
                            snapshot.sortedFavorites
                        }
                    val resolvedSelectedId =
                        resolveSelectedFavoriteId(
                            favorites = sortedFavorites,
                            preferredId = snapshot.selectedFavoriteId,
                        )

                    _uiState.update { current ->
                        val nextMode =
                            when {
                                isTemporaryMode || sortedFavorites.isEmpty() -> ConnectInputMode.DIRECT_INPUT
                                !hasObservedSnapshot -> ConnectInputMode.FAVORITE
                                !previousHadFavorites -> ConnectInputMode.FAVORITE
                                else -> current.mode
                            }
                        current.copy(
                            mode = nextMode,
                            favorites = sortedFavorites,
                            selectedFavoriteId = resolvedSelectedId,
                            shouldSaveToFavorite = if (isTemporaryMode) false else current.shouldSaveToFavorite,
                            inputErrors =
                                if (nextMode == ConnectInputMode.FAVORITE) {
                                    WolInputErrors()
                                } else {
                                    current.inputErrors
                                },
                            isTemporaryMode = isTemporaryMode,
                            isAdEnabled = snapshot.isAdEnabled,
                        )
                    }

                    hasObservedSnapshot = true
                    previousHadFavorites = sortedFavorites.isNotEmpty()
                }
            }
        }

        private fun selectFavorite(favoriteId: String) {
            val current = _uiState.value
            if (current.isTemporaryMode || current.favorites.none { it.id == favoriteId }) {
                return
            }

            _uiState.update {
                it.copy(
                    mode = ConnectInputMode.FAVORITE,
                    selectedFavoriteId = favoriteId,
                    inputErrors = WolInputErrors(),
                )
            }

            viewModelScope.launch {
                when (val result = selectFavoriteUseCase(favoriteId)) {
                    is StorageWriteResult.Success -> {
                        Unit
                    }

                    is StorageWriteResult.Failure -> {
                        _effect.send(ConnectEffect.ShowSnackbar(WolMessageMapper.toMessage(result.error)))
                    }
                }
            }
        }

        private fun selectDirectInput() {
            _uiState.update {
                it.copy(mode = ConnectInputMode.DIRECT_INPUT)
            }
        }

        private fun sendCurrentTarget(allowPermissionPrompt: Boolean) {
            val current = _uiState.value
            if (current.isSending || pendingPermissionRequest != null) {
                return
            }

            val request =
                if (current.mode == ConnectInputMode.FAVORITE) {
                    val selectedFavorite = current.selectedFavorite ?: return
                    PendingConnectRequest.FavoriteTarget(
                        target = selectedFavorite.target,
                        alias = selectedFavorite.alias,
                    )
                } else {
                    PendingConnectRequest.DirectInput(
                        input =
                            WolTargetInput(
                                macAddress = current.macInput,
                                host = current.hostInput,
                                port = current.portInput,
                                alias = current.aliasInput,
                            ),
                        saveToFavorite = current.shouldSaveToFavorite && !current.isTemporaryMode,
                    )
                }

            executeSend(request, allowPermissionPrompt = allowPermissionPrompt)
        }

        private fun executeSend(
            request: PendingConnectRequest,
            allowPermissionPrompt: Boolean,
        ) {
            _uiState.update { it.copy(isSending = true) }

            viewModelScope.launch {
                val result =
                    try {
                        when (request) {
                            is PendingConnectRequest.FavoriteTarget -> {
                                sendWakeOnLanUseCase(
                                    target = request.target,
                                    alias = request.alias,
                                )
                            }

                            is PendingConnectRequest.DirectInput -> {
                                sendWakeOnLanUseCase(
                                    input = request.input,
                                    saveToFavorite = request.saveToFavorite,
                                )
                            }
                        }
                    } catch (cancellationException: CancellationException) {
                        _uiState.update { it.copy(isSending = false) }
                        throw cancellationException
                    }

                handleSendResult(
                    result = result,
                    request = request,
                    allowPermissionPrompt = allowPermissionPrompt,
                )
            }
        }

        private fun handleLocalNetworkPermissionResult(granted: Boolean) {
            val pendingRequest = pendingPermissionRequest ?: return
            pendingPermissionRequest = null
            if (granted) {
                if (_uiState.value.isSending) {
                    return
                }
                executeSend(pendingRequest, allowPermissionPrompt = false)
            } else {
                viewModelScope.launch {
                    _effect.send(localNetworkPermissionDeniedSnackbar())
                }
            }
        }

        private suspend fun handleSendResult(
            result: SendWakeOnLanResult,
            request: PendingConnectRequest,
            allowPermissionPrompt: Boolean,
        ) {
            when (result) {
                is SendWakeOnLanResult.ValidationFailed -> {
                    _uiState.update {
                        it.copy(
                            isSending = false,
                            inputErrors = result.errors,
                        )
                    }
                }

                is SendWakeOnLanResult.SendFailed -> {
                    _uiState.update { it.copy(isSending = false) }
                    if (result.reason == WolSendFailureReason.LocalNetworkPermissionRequired) {
                        if (allowPermissionPrompt) {
                            pendingPermissionRequest = request
                            _effect.send(ConnectEffect.RequestLocalNetworkPermission)
                        } else {
                            _effect.send(localNetworkPermissionDeniedSnackbar())
                        }
                    } else {
                        _effect.send(ConnectEffect.ShowSnackbar(WolMessageMapper.toMessage(result.reason)))
                    }
                }

                is SendWakeOnLanResult.Sent -> {
                    _uiState.update { current ->
                        val savedFavorite = result.savedFavorite
                        if (savedFavorite != null && !current.isTemporaryMode) {
                            current.copy(
                                mode = ConnectInputMode.FAVORITE,
                                selectedFavoriteId = savedFavorite.id,
                                macInput = "",
                                hostInput = "",
                                portInput = "",
                                aliasInput = "",
                                shouldSaveToFavorite = false,
                                inputErrors = WolInputErrors(),
                                isSending = false,
                            )
                        } else {
                            current.copy(
                                inputErrors = WolInputErrors(),
                                isSending = false,
                            )
                        }
                    }

                    _effect.send(
                        ConnectEffect.ShowSnackbar(WolMessageMapper.toMessage(WolSendResult.Success)),
                    )

                    result.favoriteSaveError?.let { error ->
                        _effect.send(ConnectEffect.ShowSnackbar(WolMessageMapper.toMessage(error)))
                    }
                    result.historySaveError?.let { error ->
                        _effect.send(ConnectEffect.ShowSnackbar(WolMessageMapper.toMessage(error)))
                    }
                }
            }
        }

        private fun localNetworkPermissionDeniedSnackbar(): ConnectEffect.ShowSnackbar =
            ConnectEffect.ShowSnackbar(
                message = WolMessageMapper.toMessage(WolSendFailureReason.LocalNetworkPermissionRequired),
                actionLabel = UiText.StringResource(R.string.action_open_settings),
                openAppSettingsOnAction = true,
            )

        private fun resolveSelectedFavoriteId(
            favorites: List<Favorite>,
            preferredId: String?,
        ): String? {
            if (favorites.isEmpty()) {
                return null
            }
            if (preferredId != null && favorites.any { it.id == preferredId }) {
                return preferredId
            }
            return favorites.first().id
        }

        private sealed interface PendingConnectRequest {
            data class FavoriteTarget(
                val target: WolTarget,
                val alias: String,
            ) : PendingConnectRequest

            data class DirectInput(
                val input: WolTargetInput,
                val saveToFavorite: Boolean,
            ) : PendingConnectRequest
        }
    }
