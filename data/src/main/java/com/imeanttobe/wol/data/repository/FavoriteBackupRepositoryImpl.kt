package com.imeanttobe.wol.data.repository

import com.imeanttobe.wol.data.backup.DocumentReadBytesResult
import com.imeanttobe.wol.data.backup.DocumentStreamGateway
import com.imeanttobe.wol.data.backup.DocumentWriteBytesResult
import com.imeanttobe.wol.data.backup.FavoriteBackupJsonCodec
import com.imeanttobe.wol.domain.model.Favorite
import com.imeanttobe.wol.domain.model.FavoriteBackupReadResult
import com.imeanttobe.wol.domain.model.FavoriteBackupWriteResult
import com.imeanttobe.wol.domain.model.FavoriteTransferError
import com.imeanttobe.wol.domain.repository.FavoriteBackupRepository
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class FavoriteBackupRepositoryImpl
    @Inject
    constructor(
        private val documentStreamGateway: DocumentStreamGateway,
        private val codec: FavoriteBackupJsonCodec,
    ) : FavoriteBackupRepository {
        override suspend fun writeFavorites(
            documentUri: String,
            favorites: List<Favorite>,
            exportedAtEpochMillis: Long,
        ): FavoriteBackupWriteResult {
            val encodedBytes =
                codec.encode(
                    favorites = favorites,
                    exportedAtEpochMillis = exportedAtEpochMillis,
                )
            return when (documentStreamGateway.writeBytes(documentUri, encodedBytes)) {
                DocumentWriteBytesResult.Success -> FavoriteBackupWriteResult.Success
                DocumentWriteBytesResult.Failed -> FavoriteBackupWriteResult.Failure(FavoriteTransferError.WriteFailed)
            }
        }

        override suspend fun readFavorites(documentUri: String): FavoriteBackupReadResult =
            when (val readResult = documentStreamGateway.readBytes(documentUri, MAX_BACKUP_FILE_BYTES)) {
                is DocumentReadBytesResult.Success -> {
                    codec.decode(readResult.bytes)
                }

                DocumentReadBytesResult.TooLarge -> {
                    FavoriteBackupReadResult.Failure(FavoriteTransferError.FileTooLarge)
                }

                DocumentReadBytesResult.Failed -> {
                    FavoriteBackupReadResult.Failure(FavoriteTransferError.ReadFailed)
                }
            }

        companion object {
            const val MAX_BACKUP_FILE_BYTES = 1024 * 1024
        }
    }
