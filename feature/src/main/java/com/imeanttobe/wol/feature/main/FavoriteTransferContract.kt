package com.imeanttobe.wol.feature.main

import com.imeanttobe.wol.feature.common.UiText

data class FavoriteTransferUiState(
    val favoriteCount: Int = 0,
    val isTemporaryMode: Boolean = false,
    val isExporting: Boolean = false,
    val isImporting: Boolean = false,
) {
    val isTransferring: Boolean
        get() = isExporting || isImporting

    val canExport: Boolean
        get() = !isTemporaryMode && favoriteCount > 0 && !isTransferring

    val canImport: Boolean
        get() = !isTemporaryMode && !isTransferring
}

sealed interface FavoriteTransferIntent {
    data object ClickExport : FavoriteTransferIntent

    data class ExportToUri(
        val documentUri: String,
    ) : FavoriteTransferIntent

    data object ClickImport : FavoriteTransferIntent

    data class ImportFromUri(
        val documentUri: String,
    ) : FavoriteTransferIntent

    data object OnPickerUnavailable : FavoriteTransferIntent
}

sealed interface FavoriteTransferEffect {
    data class ShowSnackbar(
        val message: UiText,
        val isLongDuration: Boolean = false,
    ) : FavoriteTransferEffect

    data class LaunchExportPicker(
        val suggestedFileName: String,
    ) : FavoriteTransferEffect

    data object LaunchImportPicker : FavoriteTransferEffect
}
