package com.imeanttobe.wol.feature.common

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.ZoneOffset

class FavoriteBackupFileContractTest {
    @Test
    fun formatsDefaultExportFileNameWithAsciiDateAndJsonExtension() {
        val instant = Instant.parse("2026-12-23T05:10:00Z")
        val fileName =
            FavoriteBackupFileContract.defaultExportFileName(
                nowEpochMillis = instant.toEpochMilli(),
                zoneId = ZoneOffset.UTC,
            )

        assertEquals("imtwol-favorites-20261223.json", fileName)
        assertEquals("application/json", FavoriteBackupFileContract.EXPORT_MIME_TYPE)
        assertTrue("application/json" in FavoriteBackupFileContract.IMPORT_MIME_TYPES)
    }
}
