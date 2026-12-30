package com.imeanttobe.wol.feature.favoriteadd

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.imeanttobe.wol.domain.model.FavoriteSchedule
import com.imeanttobe.wol.domain.model.FavoriteScheduleInput
import com.imeanttobe.wol.domain.model.FavoriteScheduleUpdate
import com.imeanttobe.wol.domain.model.StorageMode
import com.imeanttobe.wol.domain.model.StorageWriteError
import com.imeanttobe.wol.domain.model.WolInputErrors
import com.imeanttobe.wol.domain.model.WolTargetInput
import com.imeanttobe.wol.domain.model.isLocalNetworkTarget
import com.imeanttobe.wol.domain.usecase.AddFavoriteUseCase
import com.imeanttobe.wol.domain.usecase.CanScheduleExactAlarmsUseCase
import com.imeanttobe.wol.domain.usecase.FavoriteInputValidationResult
import com.imeanttobe.wol.domain.usecase.ObserveAppSnapshotUseCase
import com.imeanttobe.wol.domain.usecase.ObserveStorageModeUseCase
import com.imeanttobe.wol.domain.usecase.SaveFavoriteResult
import com.imeanttobe.wol.domain.usecase.SyncFavoriteSchedulesUseCase
import com.imeanttobe.wol.domain.usecase.UpdateFavoriteUseCase
import com.imeanttobe.wol.domain.usecase.ValidateFavoriteInputUseCase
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
import java.time.DayOfWeek

@HiltViewModel(assistedFactory = FavoriteAddViewModel.Factory::class)
class FavoriteAddViewModel
    @AssistedInject
    constructor(
        @Assisted private val favoriteId: String?,
        private val observeAppSnapshotUseCase: ObserveAppSnapshotUseCase,
        private val observeStorageModeUseCase: ObserveStorageModeUseCase,
        private val validateFavoriteInputUseCase: ValidateFavoriteInputUseCase,
        private val canScheduleExactAlarmsUseCase: CanScheduleExactAlarmsUseCase,
        private val syncFavoriteSchedulesUseCase: SyncFavoriteSchedulesUseCase,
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
                    canScheduleExactAlarms = canScheduleExactAlarmsUseCase(),
                    isLoading = favoriteId != null,
                ),
            )
        val uiState: StateFlow<FavoriteAddUiState> = _uiState.asStateFlow()

        private val _effect = Channel<FavoriteAddEffect>(Channel.BUFFERED)
        val effect: Flow<FavoriteAddEffect> = _effect.receiveAsFlow()

        private var pendingSaveRequest: PendingSaveRequest? = null

        init {
            observeStorageMode()
            if (favoriteId != null) {
                loadFavoriteForEdit(favoriteId)
            }
        }

        fun onIntent(intent: FavoriteAddIntent) {
            when (intent) {
                is FavoriteAddInputIntent -> updateTargetField(intent)
                is FavoriteAddIntent.ToggleScheduleEnabled -> toggleScheduleEnabled(intent.enabled)
                FavoriteAddIntent.ClickScheduleTime -> openScheduleTimePicker()
                is FavoriteAddIntent.ConfirmScheduleTime -> confirmScheduleTime(intent.hour, intent.minute)
                is FavoriteAddIntent.ToggleScheduleDay -> toggleScheduleDay(intent.dayOfWeek)
                FavoriteAddIntent.ClickOpenExactAlarmSettings -> openExactAlarmSettings()
                FavoriteAddIntent.DismissDialog -> _uiState.update { it.copy(activeDialog = null) }
                FavoriteAddIntent.RefreshExactAlarmPermission -> refreshExactAlarmPermissionState()
                is FavoriteAddPermissionIntent -> handlePermissionResult(intent)
                FavoriteAddIntent.ClickSave -> saveFavorite()
                FavoriteAddIntent.ClickBack -> navigateBack()
            }
        }

        private fun updateTargetField(intent: FavoriteAddInputIntent) {
            pendingSaveRequest = null
            _uiState.update { state ->
                when (intent) {
                    is FavoriteAddIntent.ChangeMac -> {
                        state.copy(
                            macInput = intent.value,
                            inputErrors = state.inputErrors.copy(macError = null),
                        )
                    }

                    is FavoriteAddIntent.ChangeHost -> {
                        state.copy(
                            hostInput = intent.value,
                            inputErrors = state.inputErrors.copy(hostError = null),
                        )
                    }

                    is FavoriteAddIntent.ChangePort -> {
                        state.copy(
                            portInput = intent.value,
                            inputErrors = state.inputErrors.copy(portError = null),
                        )
                    }

                    is FavoriteAddIntent.ChangeAlias -> {
                        state.copy(aliasInput = intent.value)
                    }
                }
            }
        }

        private fun openScheduleTimePicker() {
            val current = _uiState.value
            if (current.canEditForm && current.isScheduleEnabled) {
                _uiState.update { it.copy(activeDialog = FavoriteAddDialog.TimePicker) }
            }
        }

        private fun openExactAlarmSettings() {
            _uiState.update { it.copy(activeDialog = null) }
            viewModelScope.launch {
                _effect.send(FavoriteAddEffect.OpenExactAlarmSettings)
            }
        }

        private fun handlePermissionResult(intent: FavoriteAddPermissionIntent) {
            when (intent) {
                is FavoriteAddIntent.OnLocalNetworkPermissionResult -> {
                    handleLocalNetworkPermissionResult(intent.granted)
                }

                is FavoriteAddIntent.OnNotificationPermissionResult -> {
                    handleNotificationPermissionResult(intent.granted)
                }
            }
        }

        private fun navigateBack() {
            pendingSaveRequest = null
            viewModelScope.launch {
                _effect.send(FavoriteAddEffect.NavigateBack)
            }
        }

        private fun observeStorageMode() {
            viewModelScope.launch {
                observeStorageModeUseCase().collect { storageMode ->
                    val isTemporary = storageMode == StorageMode.TEMPORARY
                    if (isTemporary) {
                        pendingSaveRequest = null
                    }
                    _uiState.update { current ->
                        current.copy(
                            isTemporaryMode = isTemporary,
                            activeDialog = if (isTemporary) null else current.activeDialog,
                        )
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
                    val schedule = existing.schedule
                    _uiState.update {
                        it.copy(
                            macInput = existing.target.macAddress,
                            hostInput = WolTargetFormatter.formatHostInput(existing.target.host),
                            portInput = existing.target.port.toString(),
                            aliasInput = existing.alias,
                            hasConfiguredSchedule = schedule != null,
                            isScheduleEnabled = schedule?.enabled == true,
                            scheduleHour = schedule?.hour ?: FavoriteSchedule.DEFAULT_HOUR,
                            scheduleMinute = schedule?.minute ?: FavoriteSchedule.DEFAULT_MINUTE,
                            scheduleDays = schedule?.daysOfWeek ?: FavoriteSchedule.ALL_DAYS,
                            canScheduleExactAlarms = canScheduleExactAlarmsUseCase(),
                            isLoading = false,
                            isTargetMissing = false,
                        )
                    }
                }
            }
        }

        private fun toggleScheduleEnabled(enabled: Boolean) {
            val current = _uiState.value
            if (!current.canEditForm) {
                return
            }
            pendingSaveRequest = null
            if (enabled) {
                val exactAlarmsAllowed = refreshExactAlarmPermissionState()
                _uiState.update { state ->
                    state.copy(
                        hasConfiguredSchedule = true,
                        isScheduleEnabled = true,
                        scheduleHour =
                            if (state.hasConfiguredSchedule) {
                                state.scheduleHour
                            } else {
                                FavoriteSchedule.DEFAULT_HOUR
                            },
                        scheduleMinute =
                            if (state.hasConfiguredSchedule) {
                                state.scheduleMinute
                            } else {
                                FavoriteSchedule.DEFAULT_MINUTE
                            },
                        scheduleDays =
                            if (state.hasConfiguredSchedule) {
                                state.scheduleDays
                            } else {
                                FavoriteSchedule.ALL_DAYS
                            },
                        canScheduleExactAlarms = exactAlarmsAllowed,
                        inputErrors = state.inputErrors.copy(scheduleError = null),
                    )
                }
            } else {
                _uiState.update { state ->
                    state.copy(
                        isScheduleEnabled = false,
                        activeDialog = null,
                        inputErrors = state.inputErrors.copy(scheduleError = null),
                    )
                }
            }
        }

        private fun confirmScheduleTime(
            hour: Int,
            minute: Int,
        ) {
            if (!_uiState.value.canEditForm) {
                return
            }
            pendingSaveRequest = null
            val coercedHour = hour.coerceIn(FavoriteSchedule.MIN_HOUR, FavoriteSchedule.MAX_HOUR)
            val coercedMinute = minute.coerceIn(FavoriteSchedule.MIN_MINUTE, FavoriteSchedule.MAX_MINUTE)
            _uiState.update { state ->
                state.copy(
                    hasConfiguredSchedule = true,
                    scheduleHour = coercedHour,
                    scheduleMinute = coercedMinute,
                    activeDialog = null,
                    inputErrors = state.inputErrors.copy(scheduleError = null),
                )
            }
        }

        private fun toggleScheduleDay(dayOfWeek: DayOfWeek) {
            val current = _uiState.value
            if (!current.canEditForm || !current.isScheduleEnabled) {
                return
            }
            pendingSaveRequest = null
            _uiState.update { state ->
                val updatedDays =
                    if (dayOfWeek in state.scheduleDays) {
                        state.scheduleDays - dayOfWeek
                    } else {
                        state.scheduleDays + dayOfWeek
                    }
                state.copy(
                    hasConfiguredSchedule = true,
                    scheduleDays = updatedDays,
                    inputErrors = state.inputErrors.copy(scheduleError = null),
                )
            }
        }

        private fun refreshExactAlarmPermissionState(): Boolean {
            val current = _uiState.value
            val wasAllowed = current.canScheduleExactAlarms
            val isAllowed = canScheduleExactAlarmsUseCase()
            _uiState.update { state ->
                val nextDialog =
                    if (isAllowed && state.activeDialog == FavoriteAddDialog.ExactAlarmPermission) {
                        null
                    } else {
                        state.activeDialog
                    }
                state.copy(
                    canScheduleExactAlarms = isAllowed,
                    activeDialog = nextDialog,
                )
            }
            if (!wasAllowed && isAllowed && !current.isTemporaryMode) {
                viewModelScope.launch {
                    syncFavoriteSchedulesUseCase()
                }
            }
            return isAllowed
        }

        private fun saveFavorite() {
            val current = _uiState.value
            if (isSaveBlocked(current)) return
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

            val input = current.toTargetInput()
            val scheduleInput = current.toScheduleInputOrNull()

            if (!current.isScheduleEnabled) {
                executeSave(
                    PendingSaveRequest(
                        editTargetId = current.favoriteId,
                        isEditMode = current.isEditMode,
                        input = input,
                        scheduleInput = scheduleInput,
                        isLocalTarget = false,
                    ),
                )
                return
            }

            startScheduledSave(current = current, input = input, scheduleInput = scheduleInput)
        }

        private fun isSaveBlocked(current: FavoriteAddUiState): Boolean =
            current.isSaving || current.isLoading || current.isTargetMissing || pendingSaveRequest != null

        private fun startScheduledSave(
            current: FavoriteAddUiState,
            input: WolTargetInput,
            scheduleInput: FavoriteScheduleInput?,
        ) {
            when (val validation = validateFavoriteInputUseCase(input, scheduleInput)) {
                is FavoriteInputValidationResult.Invalid -> {
                    _uiState.update { it.copy(inputErrors = validation.errors) }
                }

                is FavoriteInputValidationResult.Valid -> {
                    if (!refreshExactAlarmPermissionState()) {
                        _uiState.update {
                            it.copy(
                                canScheduleExactAlarms = false,
                                activeDialog = FavoriteAddDialog.ExactAlarmPermission,
                            )
                        }
                        return
                    }
                    _uiState.update {
                        it.copy(
                            canScheduleExactAlarms = true,
                            inputErrors = WolInputErrors(),
                        )
                    }
                    pendingSaveRequest =
                        PendingSaveRequest(
                            editTargetId = current.favoriteId,
                            isEditMode = current.isEditMode,
                            input = input,
                            scheduleInput = scheduleInput,
                            isLocalTarget =
                                validation.targetInput.target.host
                                    .isLocalNetworkTarget(),
                        )
                    continuePendingSave()
                }
            }
        }

        private fun FavoriteAddUiState.toTargetInput(): WolTargetInput =
            WolTargetInput(
                macAddress = macInput,
                host = hostInput,
                port = portInput,
                alias = aliasInput,
            )

        private fun FavoriteAddUiState.toScheduleInputOrNull(): FavoriteScheduleInput? =
            if (hasConfiguredSchedule || isScheduleEnabled) {
                FavoriteScheduleInput(
                    enabled = isScheduleEnabled,
                    hour = scheduleHour,
                    minute = scheduleMinute,
                    daysOfWeek = scheduleDays,
                )
            } else {
                null
            }

        private fun handleLocalNetworkPermissionResult(granted: Boolean) {
            val pending = pendingSaveRequest ?: return
            pendingSaveRequest =
                pending.copy(
                    localNetworkPermissionChecked = true,
                    localNetworkPermissionDenied = !granted,
                )
            continuePendingSave()
        }

        private fun handleNotificationPermissionResult(granted: Boolean) {
            val pending = pendingSaveRequest ?: return
            pendingSaveRequest =
                pending.copy(
                    notificationPermissionChecked = true,
                    notificationPermissionDenied = !granted,
                )
            continuePendingSave()
        }

        private fun continuePendingSave() {
            val pending = pendingSaveRequest ?: return
            when {
                pending.isLocalTarget && !pending.localNetworkPermissionChecked -> {
                    viewModelScope.launch {
                        _effect.send(FavoriteAddEffect.RequestLocalNetworkPermission)
                    }
                }

                !pending.notificationPermissionChecked -> {
                    viewModelScope.launch {
                        _effect.send(FavoriteAddEffect.RequestNotificationPermission)
                    }
                }

                else -> {
                    pendingSaveRequest = null
                    executeSave(pending)
                }
            }
        }

        private fun executeSave(request: PendingSaveRequest) {
            _uiState.update { it.copy(isSaving = true) }

            viewModelScope.launch {
                val result =
                    try {
                        val editTargetId = request.editTargetId
                        if (editTargetId == null) {
                            addFavoriteUseCase(
                                input = request.input,
                                scheduleInput = request.scheduleInput,
                            )
                        } else {
                            updateFavoriteUseCase(
                                favoriteId = editTargetId,
                                input = request.input,
                                scheduleUpdate = FavoriteScheduleUpdate.Overwrite(request.scheduleInput),
                            )
                        }
                    } catch (cancellationException: CancellationException) {
                        _uiState.update { it.copy(isSaving = false) }
                        throw cancellationException
                    }

                handleSaveResult(
                    result = result,
                    isEditMode = request.isEditMode,
                    localNetworkPermissionDenied = request.localNetworkPermissionDenied,
                    notificationPermissionDenied = request.notificationPermissionDenied,
                )
            }
        }

        private suspend fun handleSaveResult(
            result: SaveFavoriteResult,
            isEditMode: Boolean,
            localNetworkPermissionDenied: Boolean,
            notificationPermissionDenied: Boolean,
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
                    _uiState.update {
                        it.copy(
                            isSaving = false,
                            canScheduleExactAlarms = false,
                            activeDialog = FavoriteAddDialog.ExactAlarmPermission,
                        )
                    }
                }

                is SaveFavoriteResult.Saved -> {
                    _uiState.update {
                        it.copy(
                            isSaving = false,
                            inputErrors = WolInputErrors(),
                        )
                    }
                    val savedMessageResId =
                        resolveSavedMessageResId(
                            isEditMode = isEditMode,
                            localNetworkPermissionDenied = localNetworkPermissionDenied,
                            notificationPermissionDenied = notificationPermissionDenied,
                        )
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

        private fun resolveSavedMessageResId(
            isEditMode: Boolean,
            localNetworkPermissionDenied: Boolean,
            notificationPermissionDenied: Boolean,
        ): Int =
            when {
                localNetworkPermissionDenied && isEditMode -> {
                    R.string.favorite_edit_saved_local_network_warning
                }

                localNetworkPermissionDenied -> {
                    R.string.favorite_add_saved_local_network_warning
                }

                notificationPermissionDenied && isEditMode -> {
                    R.string.favorite_edit_saved_notification_warning
                }

                notificationPermissionDenied -> {
                    R.string.favorite_add_saved_notification_warning
                }

                isEditMode -> {
                    R.string.favorite_edit_saved_message
                }

                else -> {
                    R.string.favorite_add_saved_message
                }
            }

        private data class PendingSaveRequest(
            val editTargetId: String?,
            val isEditMode: Boolean,
            val input: WolTargetInput,
            val scheduleInput: FavoriteScheduleInput?,
            val isLocalTarget: Boolean,
            val localNetworkPermissionChecked: Boolean = false,
            val localNetworkPermissionDenied: Boolean = false,
            val notificationPermissionChecked: Boolean = false,
            val notificationPermissionDenied: Boolean = false,
        )
    }
