package com.imeanttobe.wol.feature.common

import com.imeanttobe.wol.domain.model.AppLanguage
import com.imeanttobe.wol.domain.model.AppSnapshot
import com.imeanttobe.wol.domain.model.FavoriteSortOrder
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

object WolMessageMapper {
    fun toMessage(error: MacValidationError): UiText =
        when (error) {
            MacValidationError.BLANK -> UiText.StringResource(R.string.error_mac_blank)
            MacValidationError.INVALID_FORMAT -> UiText.StringResource(R.string.error_mac_invalid_format)
        }

    fun toMessage(error: HostValidationError): UiText =
        when (error) {
            HostValidationError.INVALID_FORMAT -> UiText.StringResource(R.string.error_host_invalid_format)
        }

    fun toMessage(error: PortValidationError): UiText =
        when (error) {
            PortValidationError.NOT_A_NUMBER -> UiText.StringResource(R.string.error_port_not_a_number)
            PortValidationError.OUT_OF_RANGE -> UiText.StringResource(R.string.error_port_out_of_range)
        }

    fun toMessage(error: ScheduleValidationError): UiText =
        when (error) {
            ScheduleValidationError.EMPTY_DAYS_OF_WEEK -> {
                UiText.StringResource(R.string.error_schedule_empty_days)
            }

            ScheduleValidationError.INVALID_HOUR,
            ScheduleValidationError.INVALID_MINUTE,
            -> {
                UiText.StringResource(R.string.error_schedule_invalid_time)
            }
        }

    fun toMessage(result: WolSendResult): UiText =
        when (result) {
            WolSendResult.Success -> UiText.StringResource(R.string.wol_send_success)
            is WolSendResult.Failure -> toMessage(result.reason)
        }

    fun toMessage(reason: WolSendFailureReason): UiText =
        when (reason) {
            WolSendFailureReason.NoNetwork -> {
                UiText.StringResource(R.string.error_send_no_network)
            }

            WolSendFailureReason.LocalNetworkUnavailable -> {
                UiText.StringResource(R.string.error_send_local_network_unavailable)
            }

            WolSendFailureReason.LocalNetworkPermissionRequired -> {
                UiText.StringResource(R.string.error_send_local_network_permission_required)
            }

            WolSendFailureReason.BroadcastPermissionDenied -> {
                UiText.StringResource(R.string.error_send_broadcast_permission_denied)
            }

            WolSendFailureReason.InvalidAddress -> {
                UiText.StringResource(R.string.error_send_invalid_address)
            }

            WolSendFailureReason.UnknownHost -> {
                UiText.StringResource(R.string.error_send_unknown_host)
            }

            is WolSendFailureReason.SendFailed -> {
                val detail = reason.message?.trim().orEmpty()
                if (detail.isEmpty()) {
                    UiText.StringResource(R.string.error_send_failed)
                } else {
                    UiText.StringResource(R.string.error_send_failed_with_detail, detail)
                }
            }
        }

    fun toMessage(error: StorageWriteError): UiText =
        when (error) {
            StorageWriteError.FavoriteLimitExceeded -> {
                UiText.StringResource(R.string.error_favorite_limit_exceeded, AppSnapshot.MAX_FAVORITES)
            }

            StorageWriteError.DuplicateFavoriteTarget -> {
                UiText.StringResource(R.string.error_duplicate_favorite_target)
            }

            StorageWriteError.FavoriteNotFound -> {
                UiText.StringResource(R.string.error_favorite_not_found)
            }

            StorageWriteError.BlockedInTemporaryMode -> {
                UiText.StringResource(R.string.error_blocked_in_temporary_mode)
            }

            is StorageWriteError.StorageIoFailure -> {
                UiText.StringResource(R.string.error_storage_io_failure)
            }
        }

    fun toMessage(reason: TemporaryFallbackReason): UiText =
        when (reason) {
            TemporaryFallbackReason.TIMEOUT -> {
                UiText.StringResource(R.string.fallback_temporary_mode_timeout)
            }

            TemporaryFallbackReason.READ_FAILED -> {
                UiText.StringResource(R.string.fallback_temporary_mode_read_failed)
            }
        }

    fun toLabel(themeMode: ThemeMode): UiText =
        when (themeMode) {
            ThemeMode.SYSTEM -> UiText.StringResource(R.string.theme_option_system)
            ThemeMode.LIGHT -> UiText.StringResource(R.string.theme_option_light)
            ThemeMode.DARK -> UiText.StringResource(R.string.theme_option_dark)
        }

    fun toLabel(language: AppLanguage): UiText =
        when (language) {
            AppLanguage.SYSTEM -> UiText.StringResource(R.string.language_option_system)
            AppLanguage.KOREAN -> UiText.StringResource(R.string.language_option_korean)
            AppLanguage.ENGLISH -> UiText.StringResource(R.string.language_option_english)
        }

    fun toLabel(sortOrder: FavoriteSortOrder): UiText =
        when (sortOrder) {
            FavoriteSortOrder.RECENTLY_USED -> UiText.StringResource(R.string.favorite_sort_recently_used)
            FavoriteSortOrder.REGISTERED -> UiText.StringResource(R.string.favorite_sort_registered)
            FavoriteSortOrder.ALIAS -> UiText.StringResource(R.string.favorite_sort_alias)
        }
}
