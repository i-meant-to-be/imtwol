package com.imeanttobe.wol.data.local

import androidx.datastore.core.CorruptionException
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream

class WolSnapshotSerializerTest {
    @Test
    fun roundTripPreservesAllSnapshotFieldsAndEncodesDefaults() =
        runTest {
            val snapshot =
                LocalWolSnapshot(
                    favorites =
                        listOf(
                            LocalFavorite(
                                id = "fav-1",
                                target =
                                    LocalWolTarget(
                                        macAddress = "AA:BB:CC:DD:EE:FF",
                                        hostType = LocalHostType.DOMAIN,
                                        hostValue = "desktop.example.com",
                                        port = 7,
                                    ),
                                alias = "Main PC",
                                createdAtEpochMillis = 1_000L,
                                updatedAtEpochMillis = 2_000L,
                                lastUsedAtEpochMillis = 3_000L,
                                schedule =
                                    LocalFavoriteSchedule(
                                        enabled = true,
                                        hour = 8,
                                        minute = 30,
                                        daysOfWeek =
                                            listOf(
                                                LocalScheduleDayOfWeek.MONDAY,
                                                LocalScheduleDayOfWeek.FRIDAY,
                                            ),
                                    ),
                            ),
                            LocalFavorite(
                                id = "fav-2",
                                target =
                                    LocalWolTarget(
                                        macAddress = "AA:BB:CC:DD:EE:02",
                                        hostType = LocalHostType.BROADCAST,
                                        hostValue = "",
                                        port = 9,
                                    ),
                                alias = "Backup PC",
                                createdAtEpochMillis = 1_500L,
                                updatedAtEpochMillis = 2_500L,
                                schedule =
                                    LocalFavoriteSchedule(
                                        enabled = false,
                                        hour = 22,
                                        minute = 15,
                                        daysOfWeek = listOf(LocalScheduleDayOfWeek.SUNDAY),
                                    ),
                            ),
                        ),
                    histories =
                        listOf(
                            LocalSendHistory(
                                id = "hist-1",
                                target =
                                    LocalWolTarget(
                                        macAddress = "11:22:33:44:55:66",
                                        hostType = LocalHostType.IPV4,
                                        hostValue = "192.168.0.10",
                                        port = 9,
                                    ),
                                alias = "Office PC",
                                sentAtEpochMillis = 4_000L,
                            ),
                        ),
                    selectedFavoriteId = "fav-1",
                    favoriteSortOrder = LocalFavoriteSortOrder.ALIAS,
                    themeMode = LocalThemeMode.DARK,
                    isAdEnabled = false,
                )

            val output = ByteArrayOutputStream()
            WolSnapshotSerializer.writeTo(snapshot, output)
            val encodedJson = output.toByteArray().decodeToString()
            val decoded = WolSnapshotSerializer.readFrom(ByteArrayInputStream(output.toByteArray()))

            assertEquals(snapshot, decoded)
            assertTrue(encodedJson.contains("\"favoriteSortOrder\""))
            assertTrue(encodedJson.contains("\"themeMode\""))
        }

    @Test
    fun writeToEncodesDefaultFieldsOnEmptySnapshot() =
        runTest {
            val output = ByteArrayOutputStream()
            WolSnapshotSerializer.writeTo(LocalWolSnapshot(), output)
            val json = output.toByteArray().decodeToString()

            assertTrue(json.contains("\"favorites\":[]"))
            assertTrue(json.contains("\"histories\":[]"))
            assertTrue(json.contains("\"selectedFavoriteId\":null"))
            assertTrue(json.contains("\"favoriteSortOrder\":\"RECENTLY_USED\""))
            assertTrue(json.contains("\"themeMode\":\"SYSTEM\""))
        }

    @Test
    fun readFromIgnoresUnknownKeysAndAppliesDefaultsForMissingFields() =
        runTest {
            val jsonWithExtraKeys =
                """
                {
                  "futureField": "ignored-value",
                  "nestedExtra": { "a": 1 },
                  "themeMode": "LIGHT",
                  "favorites": [
                    {
                      "id": "fav-1",
                      "unknownFavKey": true,
                      "target": {
                        "macAddress": "AA:BB:CC:DD:EE:FF",
                        "unknownTargetKey": 99
                      }
                    }
                  ]
                }
                """.trimIndent()

            val decoded =
                WolSnapshotSerializer.readFrom(
                    ByteArrayInputStream(jsonWithExtraKeys.encodeToByteArray()),
                )

            assertEquals(LocalThemeMode.LIGHT, decoded.themeMode)
            assertTrue(decoded.isAdEnabled)
            assertEquals(LocalFavoriteSortOrder.RECENTLY_USED, decoded.favoriteSortOrder)
            assertEquals(1, decoded.favorites.size)
            assertEquals(
                "AA:BB:CC:DD:EE:FF",
                decoded.favorites
                    .first()
                    .target.macAddress,
            )
            assertEquals(
                LocalHostType.BROADCAST,
                decoded.favorites
                    .first()
                    .target.hostType,
            )
            assertEquals(
                9,
                decoded.favorites
                    .first()
                    .target.port,
            )
            assertEquals(null, decoded.favorites.first().schedule)
        }

    @Test
    fun readFromThrowsCorruptionExceptionForInvalidSchedulePayloads() =
        runTest {
            val invalidPayloads =
                listOf(
                    """{"favorites":[{"id":"f1","schedule":{"enabled":true,"hour":9,"minute":0,"daysOfWeek":["FUNDAY"]}}]}""",
                    """{"favorites":[{"id":"f1","schedule":{"enabled":true,"hour":24,"minute":0,"daysOfWeek":["MONDAY"]}}]}""",
                    """{"favorites":[{"id":"f1","schedule":{"enabled":true,"hour":-1,"minute":0,"daysOfWeek":["MONDAY"]}}]}""",
                    """{"favorites":[{"id":"f1","schedule":{"enabled":true,"hour":9,"minute":60,"daysOfWeek":["MONDAY"]}}]}""",
                    """{"favorites":[{"id":"f1","schedule":{"enabled":true,"hour":9,"minute":-1,"daysOfWeek":["MONDAY"]}}]}""",
                    """{"favorites":[{"id":"f1","schedule":{"enabled":true,"hour":9,"minute":0,"daysOfWeek":null}}]}""",
                    """{"favorites":[{"id":"f1","schedule":{"enabled":true,"hour":9,"minute":0,"daysOfWeek":[]}}]}""",
                )

            invalidPayloads.forEach { payload ->
                var threwCorruption = false
                try {
                    WolSnapshotSerializer.readFrom(ByteArrayInputStream(payload.encodeToByteArray()))
                } catch (_: CorruptionException) {
                    threwCorruption = true
                }
                assertTrue("Expected CorruptionException for payload: $payload", threwCorruption)
            }
        }

    @Test
    fun readFromThrowsCorruptionExceptionForCorruptedOrBlankPayload() =
        runTest {
            val corruptedInputs =
                listOf(
                    "",
                    "   ",
                    "{not-valid-json",
                    "[]",
                    """{"themeMode":"UNKNOWN_THEME"}""",
                )

            corruptedInputs.forEach { payload ->
                var threwCorruption = false
                try {
                    WolSnapshotSerializer.readFrom(ByteArrayInputStream(payload.encodeToByteArray()))
                } catch (_: CorruptionException) {
                    threwCorruption = true
                }
                assertTrue("Expected CorruptionException for payload: $payload", threwCorruption)
            }
        }

    @Test
    fun readFromThrowsCorruptionExceptionForInvalidUtf8Bytes() =
        runTest {
            val invalidUtf8Payload =
                byteArrayOf(
                    '{'.code.toByte(),
                    '"'.code.toByte(),
                    0xFF.toByte(),
                    0xFE.toByte(),
                    '"'.code.toByte(),
                    '}'.code.toByte(),
                )

            var threwCorruption = false
            try {
                WolSnapshotSerializer.readFrom(ByteArrayInputStream(invalidUtf8Payload))
            } catch (_: CorruptionException) {
                threwCorruption = true
            }
            assertTrue("Expected CorruptionException for invalid UTF-8 bytes", threwCorruption)
        }
}
