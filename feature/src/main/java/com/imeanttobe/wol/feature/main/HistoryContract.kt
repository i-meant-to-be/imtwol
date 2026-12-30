package com.imeanttobe.wol.feature.main

import com.imeanttobe.wol.domain.model.DeletedFavorite
import com.imeanttobe.wol.domain.model.DeletedHistory
import com.imeanttobe.wol.domain.model.Favorite
import com.imeanttobe.wol.domain.model.FavoriteSortOrder
import com.imeanttobe.wol.domain.model.SendHistory
import com.imeanttobe.wol.domain.model.WolTarget
import com.imeanttobe.wol.feature.common.UiText

enum class HistorySegment {
    FAVORITES,
    RECENT_HISTORIES,
}

data class HistoryUiState(
    val selectedSegment: HistorySegment = HistorySegment.FAVORITES,
    val favorites: List<Favorite> = emptyList(),
    val favoriteTargets: Set<WolTarget> = emptySet(),
    val histories: List<SendHistory> = emptyList(),
    val favoriteSortOrder: FavoriteSortOrder = FavoriteSortOrder.RECENTLY_USED,
    val sendingItemKey: String? = null,
    val pendingMutationKeys: Set<String> = emptySet(),
    val canScheduleExactAlarms: Boolean = true,
    val isTemporaryMode: Boolean = false,
    val isImportingFavorites: Boolean = false,
    val isTransferringFavorites: Boolean = false,
) {
    val isSending: Boolean
        get() = sendingItemKey != null

    val canModifyStorage: Boolean
        get() = !isTemporaryMode

    val canImportFavorites: Boolean
        get() = !isTemporaryMode && !isImportingFavorites && !isTransferringFavorites

    fun isMutatingFavorite(favoriteId: String): Boolean = favoriteMutationKey(favoriteId) in pendingMutationKeys

    fun isMutatingHistory(historyId: String): Boolean = historyMutationKey(historyId) in pendingMutationKeys
}

sealed interface HistoryUndoAction {
    data class RestoreFavorite(
        val deletedFavorite: DeletedFavorite,
    ) : HistoryUndoAction

    data class RestoreHistory(
        val deletedHistory: DeletedHistory,
    ) : HistoryUndoAction
}

sealed interface HistoryIntent {
    data class SelectSegment(
        val segment: HistorySegment,
    ) : HistoryIntent

    data class SelectSortOrder(
        val sortOrder: FavoriteSortOrder,
    ) : HistoryIntent

    data object ClickAddFavorite : HistoryIntent

    data object ClickImportFavorites : HistoryIntent

    data class ClickEditFavorite(
        val favoriteId: String,
    ) : HistoryIntent

    data class ClickSendFavorite(
        val favoriteId: String,
    ) : HistoryIntent

    data class ClickDeleteFavorite(
        val favoriteId: String,
    ) : HistoryIntent

    data class ClickSendHistory(
        val historyId: String,
    ) : HistoryIntent

    data class ClickPromoteHistory(
        val historyId: String,
    ) : HistoryIntent

    data class ClickDeleteHistory(
        val historyId: String,
    ) : HistoryIntent

    data class PerformUndo(
        val action: HistoryUndoAction,
    ) : HistoryIntent

    data class OnLocalNetworkPermissionResult(
        val granted: Boolean,
    ) : HistoryIntent

    data object RefreshExactAlarmPermission : HistoryIntent
}

sealed interface HistoryEffect {
    data class ShowSnackbar(
        val message: UiText,
        val actionLabel: UiText? = null,
        val undoAction: HistoryUndoAction? = null,
        val openAppSettingsOnAction: Boolean = false,
    ) : HistoryEffect

    data object RequestLocalNetworkPermission : HistoryEffect

    data class NavigateToFavoriteAdd(
        val favoriteId: String?,
    ) : HistoryEffect
}

internal fun favoriteSendingKey(favoriteId: String): String = "favorite:$favoriteId"

internal fun historySendingKey(historyId: String): String = "history:$historyId"

internal fun favoriteMutationKey(favoriteId: String): String = "mutate:favorite:$favoriteId"

internal fun historyMutationKey(historyId: String): String = "mutate:history:$historyId"
