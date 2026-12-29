package com.imeanttobe.wol.data.local

import com.imeanttobe.wol.domain.model.FavoriteSchedule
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
enum class LocalScheduleDayOfWeek {
    MONDAY,
    TUESDAY,
    WEDNESDAY,
    THURSDAY,
    FRIDAY,
    SATURDAY,
    SUNDAY,
}

@Serializable
data class LocalFavoriteSchedule(
    val enabled: Boolean = false,
    val hour: Int = FavoriteSchedule.DEFAULT_HOUR,
    val minute: Int = FavoriteSchedule.DEFAULT_MINUTE,
    val daysOfWeek: List<LocalScheduleDayOfWeek> = emptyList(),
) {
    init {
        require(hour in FavoriteSchedule.MIN_HOUR..FavoriteSchedule.MAX_HOUR) {
            "hour must be in ${FavoriteSchedule.MIN_HOUR}..${FavoriteSchedule.MAX_HOUR}, was $hour"
        }
        require(minute in FavoriteSchedule.MIN_MINUTE..FavoriteSchedule.MAX_MINUTE) {
            "minute must be in ${FavoriteSchedule.MIN_MINUTE}..${FavoriteSchedule.MAX_MINUTE}, was $minute"
        }
        require(!enabled || daysOfWeek.isNotEmpty()) {
            "daysOfWeek must not be empty when schedule is enabled"
        }
    }
}

@Serializable
data class LocalFavorite(
    val id: String = "",
    val target: LocalWolTarget = LocalWolTarget(),
    val alias: String = "",
    val createdAtEpochMillis: Long = 0L,
    val updatedAtEpochMillis: Long = 0L,
    val lastUsedAtEpochMillis: Long? = null,
    val schedule: LocalFavoriteSchedule? = null,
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
    val isAdEnabled: Boolean = true,
)
