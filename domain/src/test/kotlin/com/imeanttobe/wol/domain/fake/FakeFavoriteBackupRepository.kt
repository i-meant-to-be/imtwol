package com.imeanttobe.wol.domain.fake

import com.imeanttobe.wol.domain.model.Favorite
import com.imeanttobe.wol.domain.model.FavoriteBackupReadResult
import com.imeanttobe.wol.domain.model.FavoriteBackupWriteResult
import com.imeanttobe.wol.domain.repository.FavoriteBackupRepository

internal class FakeFavoriteBackupRepository : FavoriteBackupRepository {
    var writeResult: FavoriteBackupWriteResult = FavoriteBackupWriteResult.Success
    var readResult: FavoriteBackupReadResult = FavoriteBackupReadResult.Success(emptyList())

    var lastWriteUri: String? = null
        private set
    var lastWrittenFavorites: List<Favorite>? = null
        private set
    var lastExportedAtEpochMillis: Long? = null
        private set
    var lastReadUri: String? = null
        private set

    var writeCallCount: Int = 0
        private set
    var readCallCount: Int = 0
        private set

    override suspend fun writeFavorites(
        documentUri: String,
        favorites: List<Favorite>,
        exportedAtEpochMillis: Long,
    ): FavoriteBackupWriteResult {
        writeCallCount += 1
        lastWriteUri = documentUri
        lastWrittenFavorites = favorites
        lastExportedAtEpochMillis = exportedAtEpochMillis
        return writeResult
    }

    override suspend fun readFavorites(documentUri: String): FavoriteBackupReadResult {
        readCallCount += 1
        lastReadUri = documentUri
        return readResult
    }
}
