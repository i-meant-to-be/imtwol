package com.imeanttobe.wol.feature.splash

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.imeanttobe.wol.domain.model.StorageLoadResult
import com.imeanttobe.wol.domain.model.StorageWriteError
import com.imeanttobe.wol.domain.model.StorageWriteResult
import com.imeanttobe.wol.domain.usecase.EnterTemporaryModeUseCase
import com.imeanttobe.wol.domain.usecase.PreloadAppSnapshotUseCase
import com.imeanttobe.wol.domain.usecase.ResetStorageUseCase
import com.imeanttobe.wol.feature.R
import com.imeanttobe.wol.feature.common.UiText
import com.imeanttobe.wol.feature.common.WolMessageMapper
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.async
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SplashViewModel
    @Inject
    constructor(
        private val preloadAppSnapshotUseCase: PreloadAppSnapshotUseCase,
        private val resetStorageUseCase: ResetStorageUseCase,
        private val enterTemporaryModeUseCase: EnterTemporaryModeUseCase,
    ) : ViewModel() {
        private val _uiState = MutableStateFlow(SplashUiState())
        val uiState: StateFlow<SplashUiState> = _uiState.asStateFlow()

        private val _effect = Channel<SplashEffect>(Channel.BUFFERED)
        val effect: Flow<SplashEffect> = _effect.receiveAsFlow()

        init {
            startPreload()
        }

        fun onIntent(intent: SplashIntent) {
            when (intent) {
                SplashIntent.ClickResetStorage -> resetStorage()
                SplashIntent.ClickContinueTemporaryMode -> continueTemporaryMode()
            }
        }

        private fun startPreload() {
            viewModelScope.launch {
                val loadResult =
                    coroutineScope {
                        val loadDeferred = async { preloadAppSnapshotUseCase() }
                        delay(MIN_SPLASH_DURATION_MILLIS)
                        loadDeferred.await()
                    }
                handleLoadResult(loadResult)
            }
        }

        private suspend fun handleLoadResult(loadResult: StorageLoadResult) {
            when (loadResult) {
                is StorageLoadResult.Loaded -> {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            isReadyForMain = true,
                        )
                    }
                    _effect.send(SplashEffect.NavigateToMain(initialSnackbarMessage = null))
                }

                is StorageLoadResult.TemporaryFallback -> {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            isReadyForMain = true,
                        )
                    }
                    _effect.send(
                        SplashEffect.NavigateToMain(
                            initialSnackbarMessage = WolMessageMapper.toMessage(loadResult.reason),
                        ),
                    )
                }

                is StorageLoadResult.Corrupted -> {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            isReadyForMain = false,
                            isCorruptionDialogVisible = true,
                            recoveryErrorMessage = null,
                        )
                    }
                }
            }
        }

        private fun resetStorage() {
            val current = _uiState.value
            if (!current.isCorruptionDialogVisible || current.isProcessingRecovery) {
                return
            }

            _uiState.update {
                it.copy(
                    isProcessingRecovery = true,
                    recoveryErrorMessage = null,
                )
            }

            viewModelScope.launch {
                when (val result = resetStorageUseCase()) {
                    is StorageWriteResult.Success -> {
                        _uiState.update {
                            it.copy(
                                isReadyForMain = true,
                                isProcessingRecovery = false,
                                isCorruptionDialogVisible = false,
                                recoveryErrorMessage = null,
                            )
                        }
                        _effect.send(SplashEffect.NavigateToMain(initialSnackbarMessage = null))
                    }

                    is StorageWriteResult.Failure -> {
                        val errorMessage =
                            when (result.error) {
                                is StorageWriteError.StorageIoFailure -> {
                                    UiText.StringResource(R.string.splash_error_reset_failed)
                                }

                                else -> {
                                    WolMessageMapper.toMessage(result.error)
                                }
                            }
                        _uiState.update {
                            it.copy(
                                isProcessingRecovery = false,
                                recoveryErrorMessage = errorMessage,
                            )
                        }
                    }
                }
            }
        }

        private fun continueTemporaryMode() {
            val current = _uiState.value
            if (!current.isCorruptionDialogVisible || current.isProcessingRecovery) {
                return
            }

            _uiState.update {
                it.copy(
                    isProcessingRecovery = true,
                    recoveryErrorMessage = null,
                )
            }

            viewModelScope.launch {
                enterTemporaryModeUseCase()
                _uiState.update {
                    it.copy(
                        isReadyForMain = true,
                        isProcessingRecovery = false,
                        isCorruptionDialogVisible = false,
                        recoveryErrorMessage = null,
                    )
                }
                _effect.send(
                    SplashEffect.NavigateToMain(
                        initialSnackbarMessage = UiText.StringResource(R.string.fallback_temporary_mode_corrupted),
                    ),
                )
            }
        }

        companion object {
            const val MIN_SPLASH_DURATION_MILLIS = 1_000L
        }
    }
