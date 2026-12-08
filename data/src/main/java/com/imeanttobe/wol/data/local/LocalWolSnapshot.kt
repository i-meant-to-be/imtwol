package com.imeanttobe.wol.data.local

import com.imeanttobe.wol.domain.model.WolTarget
import kotlinx.serialization.Serializable

@Serializable
enum class LocalHostType {
    BROADCAST,
    IPV4,
    DOMAIN,
}

@Serializable
enum class LocalFavoriteSortOrder {
    RECENTLY_USED,
    REGISTERED,
    ALIAS,
}

@Serializable
enum class LocalThemeMode {
    SYSTEM,
    LIGHT,
    DARK,
}

@Serializable
data class LocalWolTarget(
    val macAddress: String = "",
    val hostType: LocalHostType = LocalHostType.BROADCAST,
    val hostValue: String = "",
    val port: Int = WolTarget.DEFAULT_PORT,
)

@Serializable
data class LocalFavorite(
    val id: String = "",
    val target: LocalWolTarget = LocalWolTarget(),
    val alias: String = "",
    val createdAtEpochMillis: Long = 0L,
    val updatedAtEpochMillis: Long = 0L,
    val lastUsedAtEpochMillis: Long? = null,
)

@Serializable
data class LocalSendHistory(
    val id: String = "",
    val target: LocalWolTarget = LocalWolTarget(),
    val alias: String = "",
    val sentAtEpochMillis: Long = 0L,
)

@Serializable
data class LocalWolSnapshot(
    val favorites: List<LocalFavorite> = emptyList(),
    val histories: List<LocalSendHistory> = emptyList(),
    val selectedFavoriteId: String? = null,
    val favoriteSortOrder: LocalFavoriteSortOrder = LocalFavoriteSortOrder.RECENTLY_USED,
    val themeMode: LocalThemeMode = LocalThemeMode.SYSTEM,
)
