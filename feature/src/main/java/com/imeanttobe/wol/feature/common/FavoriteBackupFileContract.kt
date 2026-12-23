package com.imeanttobe.wol.feature.common

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

object FavoriteBackupFileContract {
    const val EXPORT_MIME_TYPE = "application/json"

    val IMPORT_MIME_TYPES: Array<String> =
        arrayOf(
            "application/json",
            "text/plain",
            "application/octet-stream",
        )

    private val fileDateFormatter =
        DateTimeFormatter.ofPattern("yyyyMMdd", Locale.US)

    fun defaultExportFileName(
        nowEpochMillis: Long = System.currentTimeMillis(),
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): String {
        val dateStamp =
            Instant
                .ofEpochMilli(nowEpochMillis)
                .atZone(zoneId)
                .format(fileDateFormatter)
        return "imtwol-favorites-$dateStamp.json"
    }
}
