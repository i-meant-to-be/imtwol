package com.imeanttobe.wol.feature.favoriteadd

import com.imeanttobe.wol.domain.model.FavoriteSchedule
import com.imeanttobe.wol.domain.model.WolInputErrors
import com.imeanttobe.wol.feature.common.UiText
import java.time.DayOfWeek

sealed interface FavoriteAddDialog {
    data object TimePicker : FavoriteAddDialog

    data object ExactAlarmPermission : FavoriteAddDialog
}

data class FavoriteAddUiState(
    val favoriteId: String? = null,
    val macInput: String = "",
    val hostInput: String = "",
    val portInput: String = "",
    val aliasInput: String = "",
    val hasConfiguredSchedule: Boolean = false,
    val isScheduleEnabled: Boolean = false,
    val scheduleHour: Int = FavoriteSchedule.DEFAULT_HOUR,
    val scheduleMinute: Int = FavoriteSchedule.DEFAULT_MINUTE,
    val scheduleDays: Set<DayOfWeek> = FavoriteSchedule.ALL_DAYS,
    val canScheduleExactAlarms: Boolean = true,
    val activeDialog: FavoriteAddDialog? = null,
    val inputErrors: WolInputErrors = WolInputErrors(),
    val isLoading: Boolean = false,
    val isSaving: Boolean = false,
    val isTargetMissing: Boolean = false,
    val isTemporaryMode: Boolean = false,
) {
    val isEditMode: Boolean
        get() = favoriteId != null

    val canEditForm: Boolean
        get() = !isLoading && !isSaving && !isTargetMissing && !isTemporaryMode

    val canSave: Boolean
        get() = canEditForm

    val shouldShowExactAlarmWarning: Boolean
        get() = isScheduleEnabled && !canScheduleExactAlarms && !isTemporaryMode && !isLoading && !isTargetMissing
}

sealed interface FavoriteAddInputIntent : FavoriteAddIntent

sealed interface FavoriteAddPermissionIntent : FavoriteAddIntent

sealed interface FavoriteAddIntent {
    data class ChangeMac(
        val value: String,
    ) : FavoriteAddInputIntent

    data class ChangeHost(
        val value: String,
    ) : FavoriteAddInputIntent

    data class ChangePort(
        val value: String,
    ) : FavoriteAddInputIntent

    data class ChangeAlias(
        val value: String,
    ) : FavoriteAddInputIntent

    data class ToggleScheduleEnabled(
        val enabled: Boolean,
    ) : FavoriteAddIntent

    data object ClickScheduleTime : FavoriteAddIntent

    data class ConfirmScheduleTime(
        val hour: Int,
        val minute: Int,
    ) : FavoriteAddIntent

    data class ToggleScheduleDay(
        val dayOfWeek: DayOfWeek,
    ) : FavoriteAddIntent

    data object ClickOpenExactAlarmSettings : FavoriteAddIntent

    data object DismissDialog : FavoriteAddIntent

    data object RefreshExactAlarmPermission : FavoriteAddIntent

    data class OnLocalNetworkPermissionResult(
        val granted: Boolean,
    ) : FavoriteAddPermissionIntent

    data class OnNotificationPermissionResult(
        val granted: Boolean,
    ) : FavoriteAddPermissionIntent

    data object ClickSave : FavoriteAddIntent

    data object ClickBack : FavoriteAddIntent
}

sealed interface FavoriteAddEffect {
    data class ShowSnackbar(
        val message: UiText,
    ) : FavoriteAddEffect

    data object OpenExactAlarmSettings : FavoriteAddEffect

    data object RequestLocalNetworkPermission : FavoriteAddEffect

    data object RequestNotificationPermission : FavoriteAddEffect

    data object NavigateBack : FavoriteAddEffect

    data class NavigateBackWithSavedMessage(
        val message: UiText,
    ) : FavoriteAddEffect
}
