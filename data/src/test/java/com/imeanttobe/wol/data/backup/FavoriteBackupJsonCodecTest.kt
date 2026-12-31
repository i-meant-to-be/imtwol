package com.imeanttobe.wol.data.backup

import com.imeanttobe.wol.domain.model.BackupFavoriteEntry
import com.imeanttobe.wol.domain.model.Favorite
import com.imeanttobe.wol.domain.model.FavoriteBackupReadResult
import com.imeanttobe.wol.domain.model.FavoriteSchedule
import com.imeanttobe.wol.domain.model.FavoriteTransferError
import com.imeanttobe.wol.domain.model.TargetHost
import com.imeanttobe.wol.domain.model.WolTarget
import com.imeanttobe.wol.domain.model.WolTargetInput
import com.imeanttobe.wol.domain.validator.FavoriteScheduleValidator
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek

class FavoriteBackupJsonCodecTest {
    private val codec = FavoriteBackupJsonCodec(FavoriteScheduleValidator())

    @Test
    fun encodeAndDecodeRoundTripsAllTargetHostTypes() {
        val enabledSchedule = FavoriteSchedule(true, 23, 59, setOf(DayOfWeek.WEDNESDAY, DayOfWeek.MONDAY))
        val disabledSchedule = FavoriteSchedule(false, 0, 0, emptySet())
        val favorites =
            listOf(
                Favorite(
                    id = "fav-1",
                    target = WolTarget("AA:BB:CC:DD:EE:01", TargetHost.Broadcast, 9),
                    alias = "Desktop",
                    createdAtEpochMillis = 100L,
                    schedule = enabledSchedule,
                ),
                Favorite(
                    id = "fav-2",
                    target = WolTarget("AA:BB:CC:DD:EE:02", TargetHost.Ipv4("192.168.0.10"), 7),
                    alias = "Server",
                    createdAtEpochMillis = 200L,
                    schedule = disabledSchedule,
                ),
                Favorite(
                    id = "fav-3",
                    target = WolTarget("AA:BB:CC:DD:EE:03", TargetHost.Domain("nas.example.com"), 9999),
                    alias = "",
                    createdAtEpochMillis = 300L,
                ),
            )

        val encoded = codec.encode(favorites, exportedAtEpochMillis = 123_456L)
        val encodedText = encoded.decodeToString()
        assertTrue(encodedText.contains("\"format\": \"imtwol-favorites\""))
        assertTrue(encodedText.contains("\"schemaVersion\": 2"))
        assertTrue(encodedText.contains("\"exportedAtEpochMillis\": 123456"))
        val items =
            Json
                .parseToJsonElement(encodedText)
                .jsonObject
                .getValue("favorites")
                .jsonArray
        val schedule =
            items
                .first()
                .jsonObject
                .getValue("schedule")
                .jsonObject
        assertEquals(
            Json.parseToJsonElement("""{"enabled":true,"hour":23,"minute":59,"daysOfWeek":["MONDAY","WEDNESDAY"]}"""),
            schedule,
        )
        assertEquals(JsonNull, items[2].jsonObject.getValue("schedule"))

        val decoded = codec.decode(encoded)
        assertEquals(
            FavoriteBackupReadResult.Success(
                listOf(
                    BackupFavoriteEntry.Parsed(
                        WolTargetInput("AA:BB:CC:DD:EE:01", "", "9", "Desktop"),
                        schedule = enabledSchedule,
                    ),
                    BackupFavoriteEntry.Parsed(
                        WolTargetInput("AA:BB:CC:DD:EE:02", "192.168.0.10", "7", "Server"),
                        schedule = disabledSchedule,
                    ),
                    BackupFavoriteEntry.Parsed(
                        WolTargetInput("AA:BB:CC:DD:EE:03", "nas.example.com", "9999", ""),
                    ),
                ),
            ),
            decoded,
        )
    }

    @Test
    fun decodeParsesLenientlyPerEntryAndAcceptsOptionalFieldsAndStringPort() {
        val rawJson =
            """
            {
              "format": "imtwol-favorites",
              "schemaVersion": 1,
              "unknownTopLevel": true,
              "favorites": [
                {
                  "macAddress": "aa-bb-cc-dd-ee-ff",
                  "host": null,
                  "port": "9",
                  "alias": "Home",
                  "extraField": 123,
                  "schedule": {"ignoredByV1": true}
                },
                "not-an-object",
                {
                  "macAddress": 12345,
                  "host": "",
                  "port": 9
                },
                {
                  "macAddress": "11:22:33:44:55:66"
                },
                {
                  "macAddress": "22:33:44:55:66:77",
                  "port": true
                }
              ]
            }
            """.trimIndent().encodeToByteArray()

        val decoded = codec.decode(rawJson)
        assertEquals(
            FavoriteBackupReadResult.Success(
                listOf(
                    BackupFavoriteEntry.Parsed(
                        WolTargetInput("aa-bb-cc-dd-ee-ff", "", "9", "Home"),
                    ),
                    BackupFavoriteEntry.Malformed,
                    BackupFavoriteEntry.Malformed,
                    BackupFavoriteEntry.Parsed(
                        WolTargetInput("11:22:33:44:55:66", "", "", ""),
                    ),
                    BackupFavoriteEntry.Malformed,
                ),
            ),
            decoded,
        )
    }

    @Test
    fun decodeSkipsOnlyEntriesWithMalformedV2Schedules() {
        val malformed =
            listOf(
                "[]",
                "true",
                "{}",
                """{"enabled":"true","hour":7,"minute":30,"daysOfWeek":["MONDAY"]}""",
                """{"enabled":true,"hour":"7","minute":30,"daysOfWeek":["MONDAY"]}""",
                """{"enabled":true,"hour":7,"minute":30.5,"daysOfWeek":["MONDAY"]}""",
                """{"enabled":true,"hour":7,"minute":30,"daysOfWeek":"MONDAY"}""",
                """{"enabled":true,"hour":7,"minute":30,"daysOfWeek":[1]}""",
                """{"enabled":true,"hour":7,"minute":30,"daysOfWeek":["Monday"]}""",
                """{"enabled":true,"hour":7,"minute":30,"daysOfWeek":[]}""",
                """{"enabled":false,"hour":24,"minute":30,"daysOfWeek":[]}""",
                """{"enabled":false,"hour":-1,"minute":30,"daysOfWeek":[]}""",
                """{"enabled":false,"hour":7,"minute":60,"daysOfWeek":[]}""",
                """{"enabled":false,"hour":7,"minute":-1,"daysOfWeek":[]}""",
                """{"enabled":null,"hour":7,"minute":30,"daysOfWeek":["MONDAY"]}""",
                """{"enabled":true,"hour":null,"minute":30,"daysOfWeek":["MONDAY"]}""",
                """{"enabled":true,"hour":7,"minute":null,"daysOfWeek":["MONDAY"]}""",
                """{"enabled":true,"hour":7,"minute":30,"daysOfWeek":null}""",
                """{"enabled":true,"hour":7,"minute":30,"daysOfWeek":[null]}""",
                """{"enabled":true,"hour":7,"daysOfWeek":["MONDAY"]}""",
            )
        val entries =
            buildList {
                add("""{"macAddress":"AA:BB:CC:DD:EE:01"}""")
                malformed.forEach { add("""{"macAddress":"AA:BB:CC:DD:EE:02","schedule":$it}""") }
                add("""{"macAddress":"AA:BB:CC:DD:EE:03","schedule":null}""")
                add(
                    """
                    {"macAddress":"AA:BB:CC:DD:EE:04",
                     "schedule":{"enabled":true,"hour":7,"minute":30,"daysOfWeek":["MONDAY"]}}
                    """.trimIndent(),
                )
                add(
                    """
                    {"macAddress":"AA:BB:CC:DD:EE:05",
                     "schedule":{"enabled":true,"hour":7,"minute":30,"daysOfWeek":["WEDNESDAY","MONDAY","MONDAY"]}}
                    """.trimIndent(),
                )
            }.joinToString(",")

        val decoded =
            codec.decode(
                """{"format":"imtwol-favorites","schemaVersion":2,"favorites":[$entries]}""".encodeToByteArray(),
            )

        assertEquals(
            FavoriteBackupReadResult.Success(
                listOf(BackupFavoriteEntry.Parsed(WolTargetInput(macAddress = "AA:BB:CC:DD:EE:01"))) +
                    List(malformed.size) { BackupFavoriteEntry.Malformed } +
                    listOf(
                        BackupFavoriteEntry.Parsed(WolTargetInput(macAddress = "AA:BB:CC:DD:EE:03")),
                        BackupFavoriteEntry.Parsed(
                            input = WolTargetInput(macAddress = "AA:BB:CC:DD:EE:04"),
                            schedule = FavoriteSchedule(true, 7, 30, setOf(DayOfWeek.MONDAY)),
                        ),
                        BackupFavoriteEntry.Parsed(
                            input = WolTargetInput(macAddress = "AA:BB:CC:DD:EE:05"),
                            schedule = FavoriteSchedule(true, 7, 30, setOf(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY)),
                        ),
                    ),
            ),
            decoded,
        )
    }

    @Test
    fun decodeRejectsInvalidUtf8SyntaxFormatVersionAndMissingFavorites() {
        val invalidUtf8 = byteArrayOf(0xFF.toByte(), 0xFE.toByte())
        assertEquals(
            FavoriteBackupReadResult.Failure(FavoriteTransferError.InvalidFileFormat),
            codec.decode(invalidUtf8),
        )

        assertEquals(
            FavoriteBackupReadResult.Failure(FavoriteTransferError.InvalidFileFormat),
            codec.decode("   ".encodeToByteArray()),
        )

        assertEquals(
            FavoriteBackupReadResult.Failure(FavoriteTransferError.InvalidFileFormat),
            codec.decode("{not json".encodeToByteArray()),
        )

        assertEquals(
            FavoriteBackupReadResult.Failure(FavoriteTransferError.InvalidFileFormat),
            codec.decode("""["array-root"]""".encodeToByteArray()),
        )

        assertEquals(
            FavoriteBackupReadResult.Failure(FavoriteTransferError.InvalidFileFormat),
            codec.decode("""{"format":"other-app","schemaVersion":1,"favorites":[]}""".encodeToByteArray()),
        )

        assertEquals(
            FavoriteBackupReadResult.Failure(FavoriteTransferError.UnsupportedSchemaVersion),
            codec.decode("""{"format":"imtwol-favorites","schemaVersion":3,"favorites":[]}""".encodeToByteArray()),
        )

        assertEquals(
            FavoriteBackupReadResult.Failure(FavoriteTransferError.InvalidFileFormat),
            codec.decode("""{"format":"imtwol-favorites","schemaVersion":0,"favorites":[]}""".encodeToByteArray()),
        )

        assertEquals(
            FavoriteBackupReadResult.Failure(FavoriteTransferError.InvalidFileFormat),
            codec.decode("""{"format":"imtwol-favorites","schemaVersion":"1","favorites":[]}""".encodeToByteArray()),
        )

        assertEquals(
            FavoriteBackupReadResult.Failure(FavoriteTransferError.InvalidFileFormat),
            codec.decode("""{"format":"imtwol-favorites","schemaVersion":1}""".encodeToByteArray()),
        )
    }

    @Test
    fun decodeAcceptsUtf8BomAndRejectsExcessiveNesting() {
        val withBom =
            "\uFEFF{\"format\":\"imtwol-favorites\",\"schemaVersion\":1,\"favorites\":[{\"macAddress\":\"AA:BB:CC:DD:EE:01\"}]}"
                .encodeToByteArray()
        assertEquals(
            FavoriteBackupReadResult.Success(
                listOf(
                    BackupFavoriteEntry.Parsed(
                        WolTargetInput("AA:BB:CC:DD:EE:01", "", "", ""),
                    ),
                ),
            ),
            codec.decode(withBom),
        )

        val deeplyNested = ("[".repeat(100) + "]".repeat(100)).encodeToByteArray()
        assertEquals(
            FavoriteBackupReadResult.Failure(FavoriteTransferError.InvalidFileFormat),
            codec.decode(deeplyNested),
        )
    }
}
