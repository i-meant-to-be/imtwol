package com.imeanttobe.wol.feature.main

import com.imeanttobe.wol.domain.model.Favorite
import com.imeanttobe.wol.domain.model.WolInputErrors
import com.imeanttobe.wol.feature.common.UiText

enum class ConnectInputMode {
    FAVORITE,
    DIRECT_INPUT,
}

data class ConnectUiState(
    val mode: ConnectInputMode = ConnectInputMode.DIRECT_INPUT,
    val favorites: List<Favorite> = emptyList(),
    val selectedFavoriteId: String? = null,
    val macInput: String = "",
    val hostInput: String = "",
    val portInput: String = "",
    val aliasInput: String = "",
    val shouldSaveToFavorite: Boolean = false,
    val inputErrors: WolInputErrors = WolInputErrors(),
    val isSending: Boolean = false,
    val isTemporaryMode: Boolean = false,
    val isAdEnabled: Boolean = false,
) {
    val hasFavorites: Boolean
        get() = favorites.isNotEmpty()

    val selectedFavorite: Favorite?
        get() = selectedFavoriteId?.let { id -> favorites.firstOrNull { it.id == id } }

    val shouldShowAdBanner: Boolean
        get() = isAdEnabled && !isTemporaryMode

    val canSaveToFavorite: Boolean
        get() = !isTemporaryMode
}

sealed interface ConnectIntent {
    data class SelectFavorite(
        val favoriteId: String,
    ) : ConnectIntent

    data object SelectDirectInput : ConnectIntent

    data class ChangeMac(
        val value: String,
    ) : ConnectIntent

    data class ChangeHost(
        val value: String,
    ) : ConnectIntent

    data class ChangePort(
        val value: String,
    ) : ConnectIntent

    data class ChangeAlias(
        val value: String,
    ) : ConnectIntent

    data class ToggleSaveToFavorite(
        val checked: Boolean,
    ) : ConnectIntent

    data object ClickConnect : ConnectIntent

    data class OnLocalNetworkPermissionResult(
        val granted: Boolean,
    ) : ConnectIntent
}

sealed interface ConnectEffect {
    data class ShowSnackbar(
        val message: UiText,
        val actionLabel: UiText? = null,
        val openAppSettingsOnAction: Boolean = false,
    ) : ConnectEffect

    data object RequestLocalNetworkPermission : ConnectEffect
}
