package com.imeanttobe.wol.domain.model

import java.util.Locale

enum class FavoriteSortOrder {
    RECENTLY_USED,
    REGISTERED,
    ALIAS,
}

data class Favorite(
    val id: String,
    val target: WolTarget,
    val alias: String = "",
    val createdAtEpochMillis: Long,
    val updatedAtEpochMillis: Long = createdAtEpochMillis,
    val lastUsedAtEpochMillis: Long? = null,
    val schedule: FavoriteSchedule? = null,
) {
    val displayName: String
        get() = alias.ifBlank { target.macAddress }
}

data class DeletedFavorite(
    val favorite: Favorite,
    val previousSelectedFavoriteId: String?,
)

fun List<Favorite>.sortedByOrder(sortOrder: FavoriteSortOrder): List<Favorite> {
    val comparator =
        when (sortOrder) {
            FavoriteSortOrder.RECENTLY_USED -> {
                compareBy<Favorite> { it.lastUsedAtEpochMillis == null }
                    .thenByDescending { it.lastUsedAtEpochMillis ?: Long.MIN_VALUE }
                    .thenByDescending { it.updatedAtEpochMillis }
                    .thenByDescending { it.createdAtEpochMillis }
                    .thenBy { it.id }
            }

            FavoriteSortOrder.REGISTERED -> {
                compareByDescending<Favorite> { it.updatedAtEpochMillis }
                    .thenByDescending { it.createdAtEpochMillis }
                    .thenBy { it.id }
            }

            FavoriteSortOrder.ALIAS -> {
                compareBy<Favorite> { it.alias.isBlank() }
                    .thenBy { if (it.alias.isBlank()) "" else it.alias.lowercase(Locale.ROOT) }
                    .thenBy { if (it.alias.isBlank()) "" else it.alias }
                    .thenBy { it.target.macAddress }
                    .thenByDescending { it.updatedAtEpochMillis }
                    .thenBy { it.id }
            }
        }
    return sortedWith(comparator)
}
