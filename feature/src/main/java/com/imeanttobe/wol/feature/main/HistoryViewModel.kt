package com.imeanttobe.wol.feature.main

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.imeanttobe.wol.domain.model.FavoriteSortOrder
import com.imeanttobe.wol.domain.model.StorageMode
import com.imeanttobe.wol.domain.model.StorageWriteError
import com.imeanttobe.wol.domain.model.StorageWriteResult
import com.imeanttobe.wol.domain.model.WolSendFailureReason
import com.imeanttobe.wol.domain.model.WolSendResult
import com.imeanttobe.wol.domain.model.WolTarget
import com.imeanttobe.wol.domain.usecase.CanScheduleExactAlarmsUseCase
import com.imeanttobe.wol.domain.usecase.DeleteFavoriteUseCase
import com.imeanttobe.wol.domain.usecase.DeleteHistoryUseCase
import com.imeanttobe.wol.domain.usecase.ObserveAppSnapshotUseCase
import com.imeanttobe.wol.domain.usecase.ObserveStorageModeUseCase
import com.imeanttobe.wol.domain.usecase.PromoteHistoryToFavoriteUseCase
import com.imeanttobe.wol.domain.usecase.RestoreFavoriteUseCase
import com.imeanttobe.wol.domain.usecase.RestoreHistoryUseCase
import com.imeanttobe.wol.domain.usecase.SendWakeOnLanResult
import com.imeanttobe.wol.domain.usecase.SendWakeOnLanUseCase
import com.imeanttobe.wol.domain.usecase.SyncFavoriteSchedulesUseCase
import com.imeanttobe.wol.domain.usecase.UpdateFavoriteSortOrderUseCase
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
class HistoryViewModel
    @Inject
    constructor(
        private val observeAppSnapshotUseCase: ObserveAppSnapshotUseCase,
        private val observeStorageModeUseCase: ObserveStorageModeUseCase,
        private val sendWakeOnLanUseCase: SendWakeOnLanUseCase,
        private val updateFavoriteSortOrderUseCase: UpdateFavoriteSortOrderUseCase,
        private val deleteFavoriteUseCase: DeleteFavoriteUseCase,
        private val restoreFavoriteUseCase: RestoreFavoriteUseCase,
        private val promoteHistoryToFavoriteUseCase: PromoteHistoryToFavoriteUseCase,
        private val deleteHistoryUseCase: DeleteHistoryUseCase,
        private val restoreHistoryUseCase: RestoreHistoryUseCase,
        private val canScheduleExactAlarmsUseCase: CanScheduleExactAlarmsUseCase,
        private val syncFavoriteSchedulesUseCase: SyncFavoriteSchedulesUseCase,
    ) : ViewModel() {
        private val _uiState =
            MutableStateFlow(
                HistoryUiState(
                    canScheduleExactAlarms = canScheduleExactAlarmsUseCase(),
                ),
            )
        val uiState: StateFlow<HistoryUiState> = _uiState.asStateFlow()

        private val _effect = Channel<HistoryEffect>(Channel.BUFFERED)
        val effect: Flow<HistoryEffect> = _effect.receiveAsFlow()

        private var pendingPermissionTarget: PendingSendTarget? = null

        init {
            observeState()
        }

        fun onIntent(intent: HistoryIntent) {
            when (intent) {
                is HistoryIntent.SelectSegment -> {
                    _uiState.update {
                        it.copy(selectedSegment = intent.segment)
                    }
                }

                is HistoryIntent.SelectSortOrder -> {
                    selectSortOrder(intent.sortOrder)
                }

                HistoryIntent.ClickAddFavorite -> {
                    navigateToFavoriteAdd(favoriteId = null)
                }

                HistoryIntent.ClickImportFavorites -> {
                    Unit
                }

                is HistoryIntent.ClickEditFavorite -> {
                    navigateToFavoriteAdd(favoriteId = intent.favoriteId)
                }

                is HistoryIntent.ClickSendFavorite -> {
                    sendFavorite(intent.favoriteId)
                }

                is HistoryIntent.ClickDeleteFavorite -> {
                    deleteFavorite(intent.favoriteId)
                }

                is HistoryIntent.ClickSendHistory -> {
                    sendHistory(intent.historyId)
                }

                is HistoryIntent.ClickPromoteHistory -> {
                    promoteHistory(intent.historyId)
                }

                is HistoryIntent.ClickDeleteHistory -> {
                    deleteHistory(intent.historyId)
                }

                is HistoryIntent.PerformUndo -> {
                    performUndo(intent.action)
                }

                is HistoryIntent.OnLocalNetworkPermissionResult -> {
                    handleLocalNetworkPermissionResult(intent.granted)
                }

                HistoryIntent.RefreshExactAlarmPermission -> {
                    refreshExactAlarmPermission()
                }
            }
        }

        private fun refreshExactAlarmPermission() {
            val current = _uiState.value
            val wasAllowed = current.canScheduleExactAlarms
            val isAllowed = canScheduleExactAlarmsUseCase()
            if (wasAllowed != isAllowed) {
                _uiState.update { it.copy(canScheduleExactAlarms = isAllowed) }
            }
            if (!wasAllowed && isAllowed && !current.isTemporaryMode) {
                viewModelScope.launch {
                    syncFavoriteSchedulesUseCase()
                }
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
                    val sortedFavorites = if (isTemporaryMode) emptyList() else snapshot.sortedFavorites
                    val sortedHistories = if (isTemporaryMode) emptyList() else snapshot.sortedHistories
                    val favoriteTargets = sortedFavorites.mapTo(mutableSetOf()) { it.target }

                    _uiState.update { current ->
                        current.copy(
                            favorites = sortedFavorites,
                            favoriteTargets = favoriteTargets,
                            histories = sortedHistories,
                            favoriteSortOrder = snapshot.favoriteSortOrder,
                            isTemporaryMode = isTemporaryMode,
                        )
                    }
                }
            }
        }

        private fun navigateToFavoriteAdd(favoriteId: String?) {
            if (rejectIfTemporaryMode()) {
                return
            }
            viewModelScope.launch {
                _effect.send(HistoryEffect.NavigateToFavoriteAdd(favoriteId))
            }
        }

        private fun selectSortOrder(sortOrder: FavoriteSortOrder) {
            if (rejectIfTemporaryMode()) {
                return
            }
            if (_uiState.value.favoriteSortOrder == sortOrder) {
                return
            }

            viewModelScope.launch {
                when (val result = updateFavoriteSortOrderUseCase(sortOrder)) {
                    is StorageWriteResult.Success -> {
                        Unit
                    }

                    is StorageWriteResult.Failure -> {
                        _effect.send(HistoryEffect.ShowSnackbar(WolMessageMapper.toMessage(result.error)))
                    }
                }
            }
        }

        private fun sendFavorite(favoriteId: String) {
            val current = _uiState.value
            if (current.isSending || pendingPermissionTarget != null) {
                return
            }
            val favorite = current.favorites.firstOrNull { it.id == favoriteId } ?: return
            sendTarget(
                itemKey = favoriteSendingKey(favorite.id),
                target = favorite.target,
                alias = favorite.alias,
                allowPermissionPrompt = true,
            )
        }

        private fun sendHistory(historyId: String) {
            val current = _uiState.value
            if (current.isSending || pendingPermissionTarget != null) {
                return
            }
            val history = current.histories.firstOrNull { it.id == historyId } ?: return
            sendTarget(
                itemKey = historySendingKey(history.id),
                target = history.target,
                alias = history.alias,
                allowPermissionPrompt = true,
            )
        }

        private fun sendTarget(
            itemKey: String,
            target: WolTarget,
            alias: String,
            allowPermissionPrompt: Boolean,
        ) {
            _uiState.update { it.copy(sendingItemKey = itemKey) }

            viewModelScope.launch {
                val result =
                    try {
                        sendWakeOnLanUseCase(target = target, alias = alias)
                    } catch (cancellationException: CancellationException) {
                        _uiState.update { it.copy(sendingItemKey = null) }
                        throw cancellationException
                    }

                _uiState.update { it.copy(sendingItemKey = null) }
                handleSendResult(
                    result = result,
                    pendingTarget =
                        PendingSendTarget(
                            itemKey = itemKey,
                            target = target,
                            alias = alias,
                        ),
                    allowPermissionPrompt = allowPermissionPrompt,
                )
            }
        }

        private fun handleLocalNetworkPermissionResult(granted: Boolean) {
            val pending = pendingPermissionTarget ?: return
            pendingPermissionTarget = null
            if (granted) {
                if (_uiState.value.isSending) {
                    return
                }
                sendTarget(
                    itemKey = pending.itemKey,
                    target = pending.target,
                    alias = pending.alias,
                    allowPermissionPrompt = false,
                )
            } else {
                viewModelScope.launch {
                    _effect.send(localNetworkPermissionDeniedSnackbar())
                }
            }
        }

        private suspend fun handleSendResult(
            result: SendWakeOnLanResult,
            pendingTarget: PendingSendTarget,
            allowPermissionPrompt: Boolean,
        ) {
            when (result) {
                is SendWakeOnLanResult.ValidationFailed -> {
                    Unit
                }

                is SendWakeOnLanResult.SendFailed -> {
                    if (result.reason == WolSendFailureReason.LocalNetworkPermissionRequired) {
                        if (allowPermissionPrompt) {
                            pendingPermissionTarget = pendingTarget
                            _effect.send(HistoryEffect.RequestLocalNetworkPermission)
                        } else {
                            _effect.send(localNetworkPermissionDeniedSnackbar())
                        }
                    } else {
                        _effect.send(HistoryEffect.ShowSnackbar(WolMessageMapper.toMessage(result.reason)))
                    }
                }

                is SendWakeOnLanResult.Sent -> {
                    _effect.send(
                        HistoryEffect.ShowSnackbar(WolMessageMapper.toMessage(WolSendResult.Success)),
                    )

                    result.favoriteSaveError?.let { error ->
                        _effect.send(HistoryEffect.ShowSnackbar(WolMessageMapper.toMessage(error)))
                    }
                    result.historySaveError?.let { error ->
                        _effect.send(HistoryEffect.ShowSnackbar(WolMessageMapper.toMessage(error)))
                    }
                }
            }
        }

        private fun localNetworkPermissionDeniedSnackbar(): HistoryEffect.ShowSnackbar =
            HistoryEffect.ShowSnackbar(
                message = WolMessageMapper.toMessage(WolSendFailureReason.LocalNetworkPermissionRequired),
                actionLabel = UiText.StringResource(R.string.action_open_settings),
                openAppSettingsOnAction = true,
            )

        private fun deleteFavorite(favoriteId: String) {
            if (rejectIfTemporaryMode()) {
                return
            }
            val mutationKey = favoriteMutationKey(favoriteId)
            if (mutationKey in _uiState.value.pendingMutationKeys) {
                return
            }

            launchGuardedMutation(mutationKey) {
                when (val result = deleteFavoriteUseCase(favoriteId)) {
                    is StorageWriteResult.Success -> {
                        val deleted = result.value
                        _effect.send(
                            HistoryEffect.ShowSnackbar(
                                message =
                                    UiText.StringResource(
                                        R.string.favorite_deleted_message,
                                        deleted.favorite.displayName,
                                    ),
                                actionLabel = UiText.StringResource(R.string.action_undo),
                                undoAction = HistoryUndoAction.RestoreFavorite(deleted),
                            ),
                        )
                    }

                    is StorageWriteResult.Failure -> {
                        _effect.send(HistoryEffect.ShowSnackbar(WolMessageMapper.toMessage(result.error)))
                    }
                }
            }
        }

        private fun promoteHistory(historyId: String) {
            if (rejectIfTemporaryMode()) {
                return
            }
            val mutationKey = historyMutationKey(historyId)
            val current = _uiState.value
            if (mutationKey in current.pendingMutationKeys) {
                return
            }
            val history = current.histories.firstOrNull { it.id == historyId } ?: return

            launchGuardedMutation(mutationKey) {
                when (val result = promoteHistoryToFavoriteUseCase(history)) {
                    is StorageWriteResult.Success -> {
                        _effect.send(
                            HistoryEffect.ShowSnackbar(
                                UiText.StringResource(
                                    R.string.history_promoted_to_favorite,
                                    result.value.displayName,
                                ),
                            ),
                        )
                    }

                    is StorageWriteResult.Failure -> {
                        _effect.send(HistoryEffect.ShowSnackbar(WolMessageMapper.toMessage(result.error)))
                    }
                }
            }
        }

        private fun deleteHistory(historyId: String) {
            if (rejectIfTemporaryMode()) {
                return
            }
            val mutationKey = historyMutationKey(historyId)
            if (mutationKey in _uiState.value.pendingMutationKeys) {
                return
            }

            launchGuardedMutation(mutationKey) {
                when (val result = deleteHistoryUseCase(historyId)) {
                    is StorageWriteResult.Success -> {
                        val deleted = result.value ?: return@launchGuardedMutation
                        _effect.send(
                            HistoryEffect.ShowSnackbar(
                                message =
                                    UiText.StringResource(
                                        R.string.history_deleted_message,
                                        deleted.history.displayName,
                                    ),
                                actionLabel = UiText.StringResource(R.string.action_undo),
                                undoAction = HistoryUndoAction.RestoreHistory(deleted),
                            ),
                        )
                    }

                    is StorageWriteResult.Failure -> {
                        _effect.send(HistoryEffect.ShowSnackbar(WolMessageMapper.toMessage(result.error)))
                    }
                }
            }
        }

        private fun launchGuardedMutation(
            mutationKey: String,
            block: suspend () -> Unit,
        ) {
            _uiState.update { it.copy(pendingMutationKeys = it.pendingMutationKeys + mutationKey) }

            viewModelScope.launch {
                try {
                    block()
                } finally {
                    _uiState.update { it.copy(pendingMutationKeys = it.pendingMutationKeys - mutationKey) }
                }
            }
        }

        private fun performUndo(action: HistoryUndoAction) {
            if (rejectIfTemporaryMode()) {
                return
            }

            viewModelScope.launch {
                val result =
                    when (action) {
                        is HistoryUndoAction.RestoreFavorite -> restoreFavoriteUseCase(action.deletedFavorite)
                        is HistoryUndoAction.RestoreHistory -> restoreHistoryUseCase(action.deletedHistory)
                    }
                if (result is StorageWriteResult.Failure) {
                    _effect.send(HistoryEffect.ShowSnackbar(WolMessageMapper.toMessage(result.error)))
                }
            }
        }

        private fun rejectIfTemporaryMode(): Boolean {
            if (!_uiState.value.isTemporaryMode) {
                return false
            }
            viewModelScope.launch {
                _effect.send(
                    HistoryEffect.ShowSnackbar(
                        WolMessageMapper.toMessage(StorageWriteError.BlockedInTemporaryMode),
                    ),
                )
            }
            return true
        }

        private data class PendingSendTarget(
            val itemKey: String,
            val target: WolTarget,
            val alias: String,
        )
    }
