package com.imeanttobe.wol.data.schedule

import com.imeanttobe.wol.domain.model.Favorite
import com.imeanttobe.wol.domain.repository.FavoriteScheduleScheduler
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class NoOpFavoriteScheduleScheduler
    @Inject
    constructor() : FavoriteScheduleScheduler {
        override fun canScheduleExactAlarms(): Boolean = false

        override suspend fun schedule(favorite: Favorite) = Unit

        override suspend fun cancel(favoriteId: String) = Unit

        override suspend fun syncAll(favorites: List<Favorite>) = Unit

        override suspend fun cancelAll() = Unit
    }
