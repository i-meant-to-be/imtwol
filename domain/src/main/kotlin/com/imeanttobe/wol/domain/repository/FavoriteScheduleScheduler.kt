package com.imeanttobe.wol.domain.repository

import com.imeanttobe.wol.domain.model.Favorite

interface FavoriteScheduleScheduler {
    fun canScheduleExactAlarms(): Boolean

    suspend fun schedule(favorite: Favorite)

    suspend fun cancel(favoriteId: String)

    suspend fun syncAll(favorites: List<Favorite>)

    suspend fun cancelAll()
}
