package com.imeanttobe.wol.data.repository

import com.imeanttobe.wol.data.local.LocalFavorite
import com.imeanttobe.wol.data.local.LocalFavoriteSchedule
import com.imeanttobe.wol.data.local.LocalFavoriteSortOrder
import com.imeanttobe.wol.data.local.LocalHostType
import com.imeanttobe.wol.data.local.LocalScheduleDayOfWeek
import com.imeanttobe.wol.data.local.LocalSendHistory
import com.imeanttobe.wol.data.local.LocalThemeMode
import com.imeanttobe.wol.data.local.LocalWolSnapshot
import com.imeanttobe.wol.data.local.LocalWolTarget
import com.imeanttobe.wol.domain.model.AppSnapshot
import com.imeanttobe.wol.domain.model.Favorite
import com.imeanttobe.wol.domain.model.FavoriteSchedule
import com.imeanttobe.wol.domain.model.FavoriteSortOrder
import com.imeanttobe.wol.domain.model.SendHistory
import com.imeanttobe.wol.domain.model.TargetHost
import com.imeanttobe.wol.domain.model.ThemeMode
import com.imeanttobe.wol.domain.model.WolTarget
import java.time.DayOfWeek

internal fun LocalWolSnapshot.toDomain(): AppSnapshot =
    AppSnapshot(
        favorites = favorites.map { it.toDomain() },
        histories = histories.map { it.toDomain() },
        selectedFavoriteId = selectedFavoriteId,
        favoriteSortOrder = favoriteSortOrder.toDomain(),
        themeMode = themeMode.toDomain(),
        isAdEnabled = isAdEnabled,
    )

internal fun AppSnapshot.toLocal(): LocalWolSnapshot =
    LocalWolSnapshot(
        favorites = favorites.map { it.toLocal() },
        histories = histories.map { it.toLocal() },
        selectedFavoriteId = selectedFavoriteId,
        favoriteSortOrder = favoriteSortOrder.toLocal(),
        themeMode = themeMode.toLocal(),
        isAdEnabled = isAdEnabled,
    )

private fun LocalFavorite.toDomain(): Favorite =
    Favorite(
        id = id,
        target = target.toDomain(),
        alias = alias,
        createdAtEpochMillis = createdAtEpochMillis,
        updatedAtEpochMillis = updatedAtEpochMillis,
        lastUsedAtEpochMillis = lastUsedAtEpochMillis,
        schedule = schedule?.toDomain(),
    )

private fun Favorite.toLocal(): LocalFavorite =
    LocalFavorite(
        id = id,
        target = target.toLocal(),
        alias = alias,
        createdAtEpochMillis = createdAtEpochMillis,
        updatedAtEpochMillis = updatedAtEpochMillis,
        lastUsedAtEpochMillis = lastUsedAtEpochMillis,
        schedule = schedule?.toLocal(),
    )

internal fun LocalFavoriteSchedule.toDomain(): FavoriteSchedule =
    FavoriteSchedule(
        enabled = enabled,
        hour = hour,
        minute = minute,
        daysOfWeek = daysOfWeek.mapTo(linkedSetOf()) { it.toDomain() },
    )

internal fun FavoriteSchedule.toLocal(): LocalFavoriteSchedule =
    LocalFavoriteSchedule(
        enabled = enabled,
        hour = hour,
        minute = minute,
        daysOfWeek = daysOfWeek.sorted().map { it.toLocal() },
    )

private fun LocalScheduleDayOfWeek.toDomain(): DayOfWeek =
    when (this) {
        LocalScheduleDayOfWeek.MONDAY -> DayOfWeek.MONDAY
        LocalScheduleDayOfWeek.TUESDAY -> DayOfWeek.TUESDAY
        LocalScheduleDayOfWeek.WEDNESDAY -> DayOfWeek.WEDNESDAY
        LocalScheduleDayOfWeek.THURSDAY -> DayOfWeek.THURSDAY
        LocalScheduleDayOfWeek.FRIDAY -> DayOfWeek.FRIDAY
        LocalScheduleDayOfWeek.SATURDAY -> DayOfWeek.SATURDAY
        LocalScheduleDayOfWeek.SUNDAY -> DayOfWeek.SUNDAY
    }

private fun DayOfWeek.toLocal(): LocalScheduleDayOfWeek =
    when (this) {
        DayOfWeek.MONDAY -> LocalScheduleDayOfWeek.MONDAY
        DayOfWeek.TUESDAY -> LocalScheduleDayOfWeek.TUESDAY
        DayOfWeek.WEDNESDAY -> LocalScheduleDayOfWeek.WEDNESDAY
        DayOfWeek.THURSDAY -> LocalScheduleDayOfWeek.THURSDAY
        DayOfWeek.FRIDAY -> LocalScheduleDayOfWeek.FRIDAY
        DayOfWeek.SATURDAY -> LocalScheduleDayOfWeek.SATURDAY
        DayOfWeek.SUNDAY -> LocalScheduleDayOfWeek.SUNDAY
    }

private fun LocalSendHistory.toDomain(): SendHistory =
    SendHistory(
        id = id,
        target = target.toDomain(),
        alias = alias,
        sentAtEpochMillis = sentAtEpochMillis,
    )

private fun SendHistory.toLocal(): LocalSendHistory =
    LocalSendHistory(
        id = id,
        target = target.toLocal(),
        alias = alias,
        sentAtEpochMillis = sentAtEpochMillis,
    )

private fun LocalWolTarget.toDomain(): WolTarget =
    WolTarget(
        macAddress = macAddress,
        host =
            when (hostType) {
                LocalHostType.BROADCAST -> TargetHost.Broadcast
                LocalHostType.IPV4 -> if (hostValue.isBlank()) TargetHost.Broadcast else TargetHost.Ipv4(hostValue)
                LocalHostType.DOMAIN -> if (hostValue.isBlank()) TargetHost.Broadcast else TargetHost.Domain(hostValue)
            },
        port = port,
    )

private fun WolTarget.toLocal(): LocalWolTarget {
    val (hostType, hostValue) =
        when (val targetHost = host) {
            TargetHost.Broadcast -> LocalHostType.BROADCAST to ""
            is TargetHost.Ipv4 -> LocalHostType.IPV4 to targetHost.address
            is TargetHost.Domain -> LocalHostType.DOMAIN to targetHost.hostname
        }
    return LocalWolTarget(
        macAddress = macAddress,
        hostType = hostType,
        hostValue = hostValue,
        port = port,
    )
}

private fun LocalFavoriteSortOrder.toDomain(): FavoriteSortOrder =
    when (this) {
        LocalFavoriteSortOrder.RECENTLY_USED -> FavoriteSortOrder.RECENTLY_USED
        LocalFavoriteSortOrder.REGISTERED -> FavoriteSortOrder.REGISTERED
        LocalFavoriteSortOrder.ALIAS -> FavoriteSortOrder.ALIAS
    }

private fun FavoriteSortOrder.toLocal(): LocalFavoriteSortOrder =
    when (this) {
        FavoriteSortOrder.RECENTLY_USED -> LocalFavoriteSortOrder.RECENTLY_USED
        FavoriteSortOrder.REGISTERED -> LocalFavoriteSortOrder.REGISTERED
        FavoriteSortOrder.ALIAS -> LocalFavoriteSortOrder.ALIAS
    }

private fun LocalThemeMode.toDomain(): ThemeMode =
    when (this) {
        LocalThemeMode.SYSTEM -> ThemeMode.SYSTEM
        LocalThemeMode.LIGHT -> ThemeMode.LIGHT
        LocalThemeMode.DARK -> ThemeMode.DARK
    }

private fun ThemeMode.toLocal(): LocalThemeMode =
    when (this) {
        ThemeMode.SYSTEM -> LocalThemeMode.SYSTEM
        ThemeMode.LIGHT -> LocalThemeMode.LIGHT
        ThemeMode.DARK -> LocalThemeMode.DARK
    }
