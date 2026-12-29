package com.imeanttobe.wol.domain.model

enum class StorageMode {
    PERSISTENT,
    TEMPORARY,
}

data class AppSnapshot(
    val favorites: List<Favorite> = emptyList(),
    val histories: List<SendHistory> = emptyList(),
    val selectedFavoriteId: String? = null,
    val favoriteSortOrder: FavoriteSortOrder = FavoriteSortOrder.RECENTLY_USED,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val isAdEnabled: Boolean = true,
) {
    val sortedFavorites: List<Favorite>
        get() = favorites.sortedByOrder(favoriteSortOrder)

    val sortedHistories: List<SendHistory>
        get() =
            histories.sortedWith(
                compareByDescending<SendHistory> { it.sentAtEpochMillis }.thenBy { it.id },
            )

    val selectedFavorite: Favorite?
        get() = selectedFavoriteId?.let { id -> favorites.firstOrNull { it.id == id } }

    companion object {
        const val MAX_FAVORITES = 30
        const val MAX_HISTORIES = 100
    }
}
