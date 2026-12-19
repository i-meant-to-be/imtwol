package com.imeanttobe.wol.feature.common

import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Test
import java.time.Instant
import java.time.ZoneId
import java.util.Locale

class HistoryTimestampFormatterTest {
    @Test
    fun formatUsesRequestedLocaleAndZone() {
        val epochMillis = Instant.parse("2026-12-14T07:30:00Z").toEpochMilli()

        val englishUtc =
            HistoryTimestampFormatter.format(
                epochMillis = epochMillis,
                locale = Locale.US,
                zoneId = ZoneId.of("UTC"),
            )
        val koreanSeoul =
            HistoryTimestampFormatter.format(
                epochMillis = epochMillis,
                locale = Locale.KOREA,
                zoneId = ZoneId.of("Asia/Seoul"),
            )

        assertFalse(englishUtc.isBlank())
        assertFalse(koreanSeoul.isBlank())
        assertNotEquals(englishUtc, koreanSeoul)
    }

    @Test
    fun formatReflectsTimezoneDifferenceForSameLocale() {
        val epochMillis = Instant.parse("2026-12-14T22:15:00Z").toEpochMilli()

        val utcFormatted =
            HistoryTimestampFormatter.format(
                epochMillis = epochMillis,
                locale = Locale.US,
                zoneId = ZoneId.of("UTC"),
            )
        val seoulFormatted =
            HistoryTimestampFormatter.format(
                epochMillis = epochMillis,
                locale = Locale.US,
                zoneId = ZoneId.of("Asia/Seoul"),
            )

        assertNotEquals(utcFormatted, seoulFormatted)
    }
}
