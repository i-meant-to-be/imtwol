package com.imeanttobe.wol.feature.common

import com.imeanttobe.wol.domain.model.AppSnapshot
import com.imeanttobe.wol.domain.model.FavoriteExportResult
import com.imeanttobe.wol.domain.model.FavoriteImportResult
import com.imeanttobe.wol.domain.model.FavoriteImportSummary
import com.imeanttobe.wol.domain.model.FavoriteTransferError
import com.imeanttobe.wol.feature.R

object FavoriteBackupMessageMapper {
    fun toMessage(result: FavoriteExportResult): UiText =
        when (result) {
            is FavoriteExportResult.Success -> {
                UiText.StringResource(R.string.favorite_export_success, result.exportedCount)
            }

            is FavoriteExportResult.Failure -> {
                toMessage(result.error)
            }
        }

    fun toMessage(result: FavoriteImportResult): UiText =
        when (result) {
            is FavoriteImportResult.Success -> toSummaryMessage(result.summary)
            is FavoriteImportResult.Failure -> toMessage(result.error)
        }

    fun toMessage(error: FavoriteTransferError): UiText =
        when (error) {
            FavoriteTransferError.NoFavoritesToExport -> {
                UiText.StringResource(R.string.error_favorite_backup_no_favorites)
            }

            FavoriteTransferError.BlockedInTemporaryMode -> {
                UiText.StringResource(R.string.error_blocked_in_temporary_mode)
            }

            FavoriteTransferError.ReadFailed -> {
                UiText.StringResource(R.string.error_favorite_backup_read_failed)
            }

            FavoriteTransferError.WriteFailed -> {
                UiText.StringResource(R.string.error_favorite_backup_write_failed)
            }

            FavoriteTransferError.InvalidFileFormat -> {
                UiText.StringResource(R.string.error_favorite_backup_invalid_format)
            }

            FavoriteTransferError.UnsupportedSchemaVersion -> {
                UiText.StringResource(R.string.error_favorite_backup_unsupported_version)
            }

            FavoriteTransferError.FileTooLarge -> {
                UiText.StringResource(R.string.error_favorite_backup_file_too_large)
            }

            FavoriteTransferError.StorageIoFailure -> {
                UiText.StringResource(R.string.error_storage_io_failure)
            }
        }

    private fun toSummaryMessage(summary: FavoriteImportSummary): UiText =
        when {
            summary.addedCount > 0 && summary.skippedCount == 0 -> {
                val message =
                    if (summary.hasDisabledImportedSchedule) {
                        R.string.favorite_import_success_with_disabled_schedule
                    } else {
                        R.string.favorite_import_success
                    }
                UiText.StringResource(message, summary.addedCount)
            }

            summary.addedCount > 0 -> {
                val message =
                    if (summary.hasDisabledImportedSchedule) {
                        R.string.favorite_import_partial_success_with_disabled_schedule
                    } else {
                        R.string.favorite_import_partial_success
                    }
                UiText.StringResource(
                    message,
                    summary.addedCount,
                    summary.skippedCount,
                )
            }

            else -> {
                toNoAddedSummaryMessage(summary)
            }
        }

    private fun toNoAddedSummaryMessage(summary: FavoriteImportSummary): UiText =
        when {
            summary.totalEntryCount == 0 -> {
                UiText.StringResource(R.string.favorite_import_empty_file)
            }

            summary.limitSkippedCount == summary.skippedCount -> {
                UiText.StringResource(R.string.favorite_import_limit_reached, AppSnapshot.MAX_FAVORITES)
            }

            summary.duplicateCount == summary.skippedCount -> {
                UiText.StringResource(R.string.favorite_import_all_duplicates)
            }

            summary.invalidCount == summary.skippedCount -> {
                UiText.StringResource(R.string.favorite_import_no_valid_entries)
            }

            else -> {
                UiText.StringResource(R.string.favorite_import_none_added, summary.skippedCount)
            }
        }
}
