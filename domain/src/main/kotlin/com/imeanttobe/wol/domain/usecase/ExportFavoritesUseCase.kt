package com.imeanttobe.wol.domain.usecase

import com.imeanttobe.wol.domain.model.FavoriteBackupWriteResult
import com.imeanttobe.wol.domain.model.FavoriteExportResult
import com.imeanttobe.wol.domain.model.FavoriteTransferError
import com.imeanttobe.wol.domain.model.StorageMode
import com.imeanttobe.wol.domain.model.StorageReadResult
import com.imeanttobe.wol.domain.repository.FavoriteBackupRepository
import com.imeanttobe.wol.domain.repository.WolStorageRepository
import javax.inject.Inject

class ExportFavoritesUseCase internal constructor(
    private val storageRepository: WolStorageRepository,
    private val backupRepository: FavoriteBackupRepository,
    private val nowEpochMillis: () -> Long,
) {
    @Inject
    constructor(
        storageRepository: WolStorageRepository,
        backupRepository: FavoriteBackupRepository,
    ) : this(
        storageRepository = storageRepository,
        backupRepository = backupRepository,
        nowEpochMillis = System::currentTimeMillis,
    )

    suspend operator fun invoke(documentUri: String): FavoriteExportResult {
        if (storageRepository.storageMode.value == StorageMode.TEMPORARY) {
            return FavoriteExportResult.Failure(FavoriteTransferError.BlockedInTemporaryMode)
        }

        val favorites =
            when (val readResult = storageRepository.readSnapshot()) {
                is StorageReadResult.Success -> readResult.snapshot.sortedFavorites

                is StorageReadResult.Corrupted,
                is StorageReadResult.IoFailure,
                -> return FavoriteExportResult.Failure(FavoriteTransferError.StorageIoFailure)
            }

        if (favorites.isEmpty()) {
            return FavoriteExportResult.Failure(FavoriteTransferError.NoFavoritesToExport)
        }

        return when (
            val writeResult =
                backupRepository.writeFavorites(
                    documentUri = documentUri,
                    favorites = favorites,
                    exportedAtEpochMillis = nowEpochMillis(),
                )
        ) {
            FavoriteBackupWriteResult.Success -> FavoriteExportResult.Success(favorites.size)
            is FavoriteBackupWriteResult.Failure -> FavoriteExportResult.Failure(writeResult.error)
        }
    }
}
