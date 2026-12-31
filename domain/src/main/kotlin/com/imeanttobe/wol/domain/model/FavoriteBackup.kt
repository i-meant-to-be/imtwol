package com.imeanttobe.wol.domain.model

sealed interface BackupFavoriteEntry {
    data class Parsed(
        val input: WolTargetInput,
        val schedule: FavoriteSchedule? = null,
    ) : BackupFavoriteEntry

    data object Malformed : BackupFavoriteEntry
}

sealed interface FavoriteTransferError {
    data object NoFavoritesToExport : FavoriteTransferError

    data object BlockedInTemporaryMode : FavoriteTransferError

    data object ReadFailed : FavoriteTransferError

    data object WriteFailed : FavoriteTransferError

    data object InvalidFileFormat : FavoriteTransferError

    data object UnsupportedSchemaVersion : FavoriteTransferError

    data object FileTooLarge : FavoriteTransferError

    data object StorageIoFailure : FavoriteTransferError
}

sealed interface FavoriteBackupWriteResult {
    data object Success : FavoriteBackupWriteResult

    data class Failure(
        val error: FavoriteTransferError,
    ) : FavoriteBackupWriteResult
}

sealed interface FavoriteBackupReadResult {
    data class Success(
        val entries: List<BackupFavoriteEntry>,
    ) : FavoriteBackupReadResult

    data class Failure(
        val error: FavoriteTransferError,
    ) : FavoriteBackupReadResult
}

sealed interface FavoriteExportResult {
    data class Success(
        val exportedCount: Int,
    ) : FavoriteExportResult

    data class Failure(
        val error: FavoriteTransferError,
    ) : FavoriteExportResult
}

data class FavoriteImportSummary(
    val totalEntryCount: Int,
    val addedCount: Int,
    val duplicateCount: Int,
    val invalidCount: Int,
    val limitSkippedCount: Int,
    val hasDisabledImportedSchedule: Boolean = false,
) {
    val skippedCount: Int
        get() = duplicateCount + invalidCount + limitSkippedCount
}

sealed interface FavoriteImportResult {
    data class Success(
        val summary: FavoriteImportSummary,
    ) : FavoriteImportResult

    data class Failure(
        val error: FavoriteTransferError,
    ) : FavoriteImportResult
}
