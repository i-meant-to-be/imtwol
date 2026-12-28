package com.imeanttobe.wol.domain.fake

import com.imeanttobe.wol.domain.model.Favorite
import com.imeanttobe.wol.domain.repository.FavoriteScheduleScheduler

internal class FakeFavoriteScheduleScheduler(
    var canScheduleExactAlarmsValue: Boolean = true,
) : FavoriteScheduleScheduler {
    private val _scheduledFavorites = mutableListOf<Favorite>()
    val scheduledFavorites: List<Favorite>
        get() = _scheduledFavorites.toList()

    private val _cancelledFavoriteIds = mutableListOf<String>()
    val cancelledFavoriteIds: List<String>
        get() = _cancelledFavoriteIds.toList()

    private val _syncedSnapshots = mutableListOf<List<Favorite>>()
    val syncedSnapshots: List<List<Favorite>>
        get() = _syncedSnapshots.toList()

    private val _events = mutableListOf<String>()
    val events: List<String>
        get() = _events.toList()

    var cancelAllCount: Int = 0
        private set

    override fun canScheduleExactAlarms(): Boolean = canScheduleExactAlarmsValue

    override suspend fun schedule(favorite: Favorite) {
        _scheduledFavorites += favorite
        _events += "schedule:${favorite.id}"
    }

    override suspend fun cancel(favoriteId: String) {
        _cancelledFavoriteIds += favoriteId
        _events += "cancel:$favoriteId"
    }

    override suspend fun syncAll(favorites: List<Favorite>) {
        _syncedSnapshots += favorites
        _events += "syncAll:${favorites.size}"
    }

    override suspend fun cancelAll() {
        cancelAllCount += 1
        _events += "cancelAll"
    }
}
