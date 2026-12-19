package com.imeanttobe.wol.feature.common

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.platform.LocalLocale
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

object HistoryTimestampFormatter {
    fun format(
        epochMillis: Long,
        locale: Locale,
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): String {
        val formatter =
            DateTimeFormatter
                .ofLocalizedDateTime(FormatStyle.SHORT)
                .withLocale(locale)
        return Instant
            .ofEpochMilli(epochMillis)
            .atZone(zoneId)
            .format(formatter)
    }

    @Composable
    @ReadOnlyComposable
    fun format(epochMillis: Long): String =
        format(
            epochMillis = epochMillis,
            locale = LocalLocale.current.platformLocale,
        )
}
