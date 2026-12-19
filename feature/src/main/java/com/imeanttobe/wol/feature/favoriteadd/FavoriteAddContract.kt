package com.imeanttobe.wol.feature.favoriteadd

import com.imeanttobe.wol.domain.model.WolInputErrors
import com.imeanttobe.wol.feature.common.UiText

data class FavoriteAddUiState(
    val favoriteId: String? = null,
    val macInput: String = "",
    val hostInput: String = "",
    val portInput: String = "",
    val aliasInput: String = "",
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
}

sealed interface FavoriteAddIntent {
    data class ChangeMac(
        val value: String,
    ) : FavoriteAddIntent

    data class ChangeHost(
        val value: String,
    ) : FavoriteAddIntent

    data class ChangePort(
        val value: String,
    ) : FavoriteAddIntent

    data class ChangeAlias(
        val value: String,
    ) : FavoriteAddIntent

    data object ClickSave : FavoriteAddIntent

    data object ClickBack : FavoriteAddIntent
}

sealed interface FavoriteAddEffect {
    data class ShowSnackbar(
        val message: UiText,
    ) : FavoriteAddEffect

    data object NavigateBack : FavoriteAddEffect

    data class NavigateBackWithSavedMessage(
        val message: UiText,
    ) : FavoriteAddEffect
}
