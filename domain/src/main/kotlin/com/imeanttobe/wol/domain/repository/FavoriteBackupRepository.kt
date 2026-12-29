package com.imeanttobe.wol.domain.repository

import com.imeanttobe.wol.domain.model.Favorite
import com.imeanttobe.wol.domain.model.FavoriteBackupReadResult
import com.imeanttobe.wol.domain.model.FavoriteBackupWriteResult

interface FavoriteBackupRepository {
    suspend fun writeFavorites(
        documentUri: String,
        favorites: List<Favorite>,
        exportedAtEpochMillis: Long,
    ): FavoriteBackupWriteResult

    suspend fun readFavorites(documentUri: String): FavoriteBackupReadResult
}
