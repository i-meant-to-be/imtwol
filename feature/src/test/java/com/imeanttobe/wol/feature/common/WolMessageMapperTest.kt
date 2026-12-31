package com.imeanttobe.wol.feature.common

import com.imeanttobe.wol.domain.model.AppLanguage
import com.imeanttobe.wol.domain.model.AppSnapshot
import com.imeanttobe.wol.domain.model.FavoriteExportResult
import com.imeanttobe.wol.domain.model.FavoriteImportResult
import com.imeanttobe.wol.domain.model.FavoriteImportSummary
import com.imeanttobe.wol.domain.model.FavoriteSortOrder
import com.imeanttobe.wol.domain.model.FavoriteTransferError
import com.imeanttobe.wol.domain.model.HostValidationError
import com.imeanttobe.wol.domain.model.MacValidationError
import com.imeanttobe.wol.domain.model.PortValidationError
import com.imeanttobe.wol.domain.model.ScheduleValidationError
import com.imeanttobe.wol.domain.model.StorageWriteError
import com.imeanttobe.wol.domain.model.TemporaryFallbackReason
import com.imeanttobe.wol.domain.model.ThemeMode
import com.imeanttobe.wol.domain.model.WolSendFailureReason
import com.imeanttobe.wol.domain.model.WolSendResult
import com.imeanttobe.wol.feature.R
import org.junit.Assert.assertEquals
import org.junit.Test

class WolMessageMapperTest {
    @Test
    fun validationErrorsMapToExpectedStringResources() {
        assertEquals(
            UiText.StringResource(R.string.error_mac_blank),
            WolMessageMapper.toMessage(MacValidationError.BLANK),
        )
        assertEquals(
            UiText.StringResource(R.string.error_mac_invalid_format),
            WolMessageMapper.toMessage(MacValidationError.INVALID_FORMAT),
        )
        assertEquals(
            UiText.StringResource(R.string.error_host_invalid_format),
            WolMessageMapper.toMessage(HostValidationError.INVALID_FORMAT),
        )
        assertEquals(
            UiText.StringResource(R.string.error_port_not_a_number),
            WolMessageMapper.toMessage(PortValidationError.NOT_A_NUMBER),
        )
        assertEquals(
            UiText.StringResource(R.string.error_port_out_of_range),
            WolMessageMapper.toMessage(PortValidationError.OUT_OF_RANGE),
        )
        assertEquals(
            UiText.StringResource(R.string.error_schedule_empty_days),
            WolMessageMapper.toMessage(ScheduleValidationError.EMPTY_DAYS_OF_WEEK),
        )
        assertEquals(
            UiText.StringResource(R.string.error_schedule_invalid_time),
            WolMessageMapper.toMessage(ScheduleValidationError.INVALID_HOUR),
        )
        assertEquals(
            UiText.StringResource(R.string.error_schedule_invalid_time),
            WolMessageMapper.toMessage(ScheduleValidationError.INVALID_MINUTE),
        )
    }

    @Test
    fun sendResultsMapToExpectedStringResources() {
        assertEquals(
            UiText.StringResource(R.string.wol_send_success),
            WolMessageMapper.toMessage(WolSendResult.Success),
        )
        assertEquals(
            UiText.StringResource(R.string.error_send_no_network),
            WolMessageMapper.toMessage(WolSendResult.Failure(WolSendFailureReason.NoNetwork)),
        )
        assertEquals(
            UiText.StringResource(R.string.error_send_local_network_unavailable),
            WolMessageMapper.toMessage(WolSendResult.Failure(WolSendFailureReason.LocalNetworkUnavailable)),
        )
        assertEquals(
            UiText.StringResource(R.string.error_send_local_network_permission_required),
            WolMessageMapper.toMessage(WolSendResult.Failure(WolSendFailureReason.LocalNetworkPermissionRequired)),
        )
        assertEquals(
            UiText.StringResource(R.string.error_send_broadcast_permission_denied),
            WolMessageMapper.toMessage(WolSendResult.Failure(WolSendFailureReason.BroadcastPermissionDenied)),
        )
        assertEquals(
            UiText.StringResource(R.string.error_send_invalid_address),
            WolMessageMapper.toMessage(WolSendResult.Failure(WolSendFailureReason.InvalidAddress)),
        )
        assertEquals(
            UiText.StringResource(R.string.error_send_unknown_host),
            WolMessageMapper.toMessage(WolSendResult.Failure(WolSendFailureReason.UnknownHost)),
        )
        assertEquals(
            UiText.StringResource(R.string.error_send_failed),
            WolMessageMapper.toMessage(WolSendResult.Failure(WolSendFailureReason.SendFailed(null))),
        )
        assertEquals(
            UiText.StringResource(R.string.error_send_failed),
            WolMessageMapper.toMessage(WolSendResult.Failure(WolSendFailureReason.SendFailed("   "))),
        )
        assertEquals(
            UiText.StringResource(R.string.error_send_failed_with_detail, "Network is unreachable"),
            WolMessageMapper.toMessage(
                WolSendResult.Failure(WolSendFailureReason.SendFailed("  Network is unreachable  ")),
            ),
        )
    }

    @Test
    fun storageWriteErrorsMapToExpectedStringResources() {
        assertEquals(
            UiText.StringResource(R.string.error_favorite_limit_exceeded, AppSnapshot.MAX_FAVORITES),
            WolMessageMapper.toMessage(StorageWriteError.FavoriteLimitExceeded),
        )
        assertEquals(
            UiText.StringResource(R.string.error_duplicate_favorite_target),
            WolMessageMapper.toMessage(StorageWriteError.DuplicateFavoriteTarget),
        )
        assertEquals(
            UiText.StringResource(R.string.error_favorite_not_found),
            WolMessageMapper.toMessage(StorageWriteError.FavoriteNotFound),
        )
        assertEquals(
            UiText.StringResource(R.string.error_blocked_in_temporary_mode),
            WolMessageMapper.toMessage(StorageWriteError.BlockedInTemporaryMode),
        )
        assertEquals(
            UiText.StringResource(R.string.error_storage_io_failure),
            WolMessageMapper.toMessage(StorageWriteError.StorageIoFailure("disk full")),
        )
    }

    @Test
    fun temporaryFallbackReasonsMapToExpectedStringResources() {
        assertEquals(
            UiText.StringResource(R.string.fallback_temporary_mode_timeout),
            WolMessageMapper.toMessage(TemporaryFallbackReason.TIMEOUT),
        )
        assertEquals(
            UiText.StringResource(R.string.fallback_temporary_mode_read_failed),
            WolMessageMapper.toMessage(TemporaryFallbackReason.READ_FAILED),
        )
    }

    @Test
    fun themeModesMapToExpectedLabelResources() {
        assertEquals(
            UiText.StringResource(R.string.theme_option_system),
            WolMessageMapper.toLabel(ThemeMode.SYSTEM),
        )
        assertEquals(
            UiText.StringResource(R.string.theme_option_light),
            WolMessageMapper.toLabel(ThemeMode.LIGHT),
        )
        assertEquals(
            UiText.StringResource(R.string.theme_option_dark),
            WolMessageMapper.toLabel(ThemeMode.DARK),
        )
    }

    @Test
    fun appLanguagesMapToExpectedLabelResources() {
        assertEquals(
            UiText.StringResource(R.string.language_option_system),
            WolMessageMapper.toLabel(AppLanguage.SYSTEM),
        )
        assertEquals(
            UiText.StringResource(R.string.language_option_korean),
            WolMessageMapper.toLabel(AppLanguage.KOREAN),
        )
        assertEquals(
            UiText.StringResource(R.string.language_option_english),
            WolMessageMapper.toLabel(AppLanguage.ENGLISH),
        )
    }

    @Test
    fun favoriteSortOrdersMapToExpectedLabelResources() {
        assertEquals(
            UiText.StringResource(R.string.favorite_sort_recently_used),
            WolMessageMapper.toLabel(FavoriteSortOrder.RECENTLY_USED),
        )
        assertEquals(
            UiText.StringResource(R.string.favorite_sort_registered),
            WolMessageMapper.toLabel(FavoriteSortOrder.REGISTERED),
        )
        assertEquals(
            UiText.StringResource(R.string.favorite_sort_alias),
            WolMessageMapper.toLabel(FavoriteSortOrder.ALIAS),
        )
    }

    @Test
    fun favoriteBackupResultsAndErrorsMapToExpectedStringResources() {
        assertEquals(
            UiText.StringResource(R.string.favorite_export_success, 3),
            FavoriteBackupMessageMapper.toMessage(FavoriteExportResult.Success(3)),
        )
        assertEquals(
            UiText.StringResource(R.string.error_favorite_backup_no_favorites),
            FavoriteBackupMessageMapper.toMessage(
                FavoriteExportResult.Failure(FavoriteTransferError.NoFavoritesToExport),
            ),
        )
        assertEquals(
            UiText.StringResource(R.string.error_blocked_in_temporary_mode),
            FavoriteBackupMessageMapper.toMessage(FavoriteTransferError.BlockedInTemporaryMode),
        )
        assertEquals(
            UiText.StringResource(R.string.error_favorite_backup_read_failed),
            FavoriteBackupMessageMapper.toMessage(FavoriteTransferError.ReadFailed),
        )
        assertEquals(
            UiText.StringResource(R.string.error_favorite_backup_write_failed),
            FavoriteBackupMessageMapper.toMessage(FavoriteTransferError.WriteFailed),
        )
        assertEquals(
            UiText.StringResource(R.string.error_favorite_backup_invalid_format),
            FavoriteBackupMessageMapper.toMessage(FavoriteTransferError.InvalidFileFormat),
        )
        assertEquals(
            UiText.StringResource(R.string.error_favorite_backup_unsupported_version),
            FavoriteBackupMessageMapper.toMessage(FavoriteTransferError.UnsupportedSchemaVersion),
        )
        assertEquals(
            UiText.StringResource(R.string.error_favorite_backup_file_too_large),
            FavoriteBackupMessageMapper.toMessage(FavoriteTransferError.FileTooLarge),
        )
        assertEquals(
            UiText.StringResource(R.string.error_storage_io_failure),
            FavoriteBackupMessageMapper.toMessage(FavoriteTransferError.StorageIoFailure),
        )

        assertEquals(
            UiText.StringResource(R.string.favorite_import_success, 4),
            FavoriteBackupMessageMapper.toMessage(
                FavoriteImportResult.Success(
                    FavoriteImportSummary(
                        totalEntryCount = 4,
                        addedCount = 4,
                        duplicateCount = 0,
                        invalidCount = 0,
                        limitSkippedCount = 0,
                    ),
                ),
            ),
        )
        assertEquals(
            UiText.StringResource(R.string.favorite_import_partial_success, 2, 3),
            FavoriteBackupMessageMapper.toMessage(
                FavoriteImportResult.Success(
                    FavoriteImportSummary(
                        totalEntryCount = 5,
                        addedCount = 2,
                        duplicateCount = 1,
                        invalidCount = 1,
                        limitSkippedCount = 1,
                    ),
                ),
            ),
        )
        assertEquals(
            UiText.StringResource(R.string.favorite_import_empty_file),
            FavoriteBackupMessageMapper.toMessage(
                FavoriteImportResult.Success(FavoriteImportSummary(0, 0, 0, 0, 0)),
            ),
        )
        assertEquals(
            UiText.StringResource(R.string.favorite_import_limit_reached, AppSnapshot.MAX_FAVORITES),
            FavoriteBackupMessageMapper.toMessage(
                FavoriteImportResult.Success(FavoriteImportSummary(2, 0, 0, 0, 2)),
            ),
        )
        assertEquals(
            UiText.StringResource(R.string.favorite_import_all_duplicates),
            FavoriteBackupMessageMapper.toMessage(
                FavoriteImportResult.Success(FavoriteImportSummary(2, 0, 2, 0, 0)),
            ),
        )
        assertEquals(
            UiText.StringResource(R.string.favorite_import_no_valid_entries),
            FavoriteBackupMessageMapper.toMessage(
                FavoriteImportResult.Success(FavoriteImportSummary(2, 0, 0, 2, 0)),
            ),
        )
        assertEquals(
            UiText.StringResource(R.string.favorite_import_none_added, 3),
            FavoriteBackupMessageMapper.toMessage(
                FavoriteImportResult.Success(FavoriteImportSummary(3, 0, 1, 1, 1)),
            ),
        )
    }

    @Test
    fun favoriteBackupMessageIncludesDisabledScheduleNoticeWithImportCounts() {
        val summary = FavoriteImportSummary(2, 2, 0, 0, 0, hasDisabledImportedSchedule = true)
        assertEquals(
            UiText.StringResource(R.string.favorite_import_success_with_disabled_schedule, 2),
            FavoriteBackupMessageMapper.toMessage(FavoriteImportResult.Success(summary)),
        )
        assertEquals(
            UiText.StringResource(R.string.favorite_import_partial_success_with_disabled_schedule, 2, 1),
            FavoriteBackupMessageMapper.toMessage(
                FavoriteImportResult.Success(summary.copy(totalEntryCount = 3, duplicateCount = 1)),
            ),
        )
    }
}
