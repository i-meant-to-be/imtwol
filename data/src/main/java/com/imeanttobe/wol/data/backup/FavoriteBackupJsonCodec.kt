package com.imeanttobe.wol.data.backup

import com.imeanttobe.wol.domain.model.BackupFavoriteEntry
import com.imeanttobe.wol.domain.model.Favorite
import com.imeanttobe.wol.domain.model.FavoriteBackupReadResult
import com.imeanttobe.wol.domain.model.FavoriteSchedule
import com.imeanttobe.wol.domain.model.FavoriteScheduleInput
import com.imeanttobe.wol.domain.model.FavoriteScheduleValidationResult
import com.imeanttobe.wol.domain.model.FavoriteTransferError
import com.imeanttobe.wol.domain.model.TargetHost
import com.imeanttobe.wol.domain.model.WolTargetInput
import com.imeanttobe.wol.domain.validator.FavoriteScheduleValidator
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import java.time.DayOfWeek
import javax.inject.Inject
import javax.inject.Singleton

@Serializable
internal data class FavoriteBackupDocument(
    val format: String = FavoriteBackupJsonCodec.FORMAT_IDENTIFIER,
    val schemaVersion: Int = FavoriteBackupJsonCodec.CURRENT_SCHEMA_VERSION,
    val exportedAtEpochMillis: Long,
    val favorites: List<FavoriteBackupItem>,
)

@Serializable
internal data class FavoriteBackupItem(
    val macAddress: String,
    val host: String,
    val port: Int,
    val alias: String,
    val schedule: FavoriteBackupSchedule? = null,
)

@Serializable
internal data class FavoriteBackupSchedule(
    val enabled: Boolean,
    val hour: Int,
    val minute: Int,
    val daysOfWeek: List<String>,
)

@Singleton
class FavoriteBackupJsonCodec
    @Inject
    constructor(
        private val scheduleValidator: FavoriteScheduleValidator,
    ) {
        private val json =
            Json {
                prettyPrint = true
                encodeDefaults = true
                ignoreUnknownKeys = true
            }

        fun encode(
            favorites: List<Favorite>,
            exportedAtEpochMillis: Long,
        ): ByteArray {
            val document =
                FavoriteBackupDocument(
                    format = FORMAT_IDENTIFIER,
                    schemaVersion = CURRENT_SCHEMA_VERSION,
                    exportedAtEpochMillis = exportedAtEpochMillis,
                    favorites = favorites.map { it.toBackupItem() },
                )
            return json
                .encodeToString(FavoriteBackupDocument.serializer(), document)
                .encodeToByteArray()
        }

        fun decode(rawBytes: ByteArray): FavoriteBackupReadResult {
            val rawText =
                try {
                    rawBytes.decodeToString(throwOnInvalidSequence = true).removePrefix(UTF8_BOM)
                } catch (_: CharacterCodingException) {
                    return FavoriteBackupReadResult.Failure(FavoriteTransferError.InvalidFileFormat)
                }
            if (rawText.isBlank() || hasExcessiveNesting(rawText, MAX_JSON_NESTING_DEPTH)) {
                return FavoriteBackupReadResult.Failure(FavoriteTransferError.InvalidFileFormat)
            }

            val rootObject =
                try {
                    val element = json.parseToJsonElement(rawText)
                    if (element !is JsonObject) {
                        return FavoriteBackupReadResult.Failure(FavoriteTransferError.InvalidFileFormat)
                    }
                    element.jsonObject
                } catch (_: SerializationException) {
                    return FavoriteBackupReadResult.Failure(FavoriteTransferError.InvalidFileFormat)
                } catch (_: IllegalArgumentException) {
                    return FavoriteBackupReadResult.Failure(FavoriteTransferError.InvalidFileFormat)
                }

            val version = rootObject[KEY_SCHEMA_VERSION].asUnquotedPrimitive()?.intOrNull
            val headerError = validateHeader(rootObject, version)
            if (headerError != null) {
                return FavoriteBackupReadResult.Failure(headerError)
            }

            val favoritesArray =
                rootObject[KEY_FAVORITES] as? JsonArray
                    ?: return FavoriteBackupReadResult.Failure(FavoriteTransferError.InvalidFileFormat)

            val readsSchedule = version != null && version >= SCHEDULE_SCHEMA_VERSION
            val entries = favoritesArray.map { parseEntry(it, readsSchedule) }
            return FavoriteBackupReadResult.Success(entries)
        }

        private fun validateHeader(
            rootObject: JsonObject,
            version: Int?,
        ): FavoriteTransferError? {
            val formatPrimitive = rootObject[KEY_FORMAT] as? JsonPrimitive
            if (formatPrimitive == null || !formatPrimitive.isString || formatPrimitive.content != FORMAT_IDENTIFIER) {
                return FavoriteTransferError.InvalidFileFormat
            }

            return when {
                version == null || version < MIN_SUPPORTED_SCHEMA_VERSION -> {
                    FavoriteTransferError.InvalidFileFormat
                }

                version > CURRENT_SCHEMA_VERSION -> {
                    FavoriteTransferError.UnsupportedSchemaVersion
                }

                else -> {
                    null
                }
            }
        }

        private fun parseEntry(
            element: JsonElement,
            readsSchedule: Boolean,
        ): BackupFavoriteEntry {
            val itemObject = element as? JsonObject ?: return BackupFavoriteEntry.Malformed
            val macAddress = itemObject[KEY_MAC_ADDRESS].asRequiredString() ?: return BackupFavoriteEntry.Malformed
            val host = itemObject[KEY_HOST].asOptionalString() ?: return BackupFavoriteEntry.Malformed
            val port = itemObject[KEY_PORT].asOptionalPortString() ?: return BackupFavoriteEntry.Malformed
            val alias = itemObject[KEY_ALIAS].asOptionalString() ?: return BackupFavoriteEntry.Malformed
            val rawSchedule = if (readsSchedule) itemObject[KEY_SCHEDULE] else null
            val schedule =
                if (rawSchedule == null || rawSchedule is JsonNull) {
                    null
                } else {
                    parseSchedule(rawSchedule) ?: return BackupFavoriteEntry.Malformed
                }

            return BackupFavoriteEntry.Parsed(
                WolTargetInput(
                    macAddress = macAddress,
                    host = host,
                    port = port,
                    alias = alias,
                ),
                schedule = schedule,
            )
        }

        private fun parseSchedule(element: JsonElement): FavoriteSchedule? {
            val schedule = element as? JsonObject ?: return null
            val enabled = schedule[KEY_ENABLED].asUnquotedPrimitive()?.booleanOrNull ?: return null
            val hour = schedule[KEY_HOUR].asUnquotedPrimitive()?.intOrNull ?: return null
            val minute = schedule[KEY_MINUTE].asUnquotedPrimitive()?.intOrNull ?: return null
            val days = schedule[KEY_DAYS_OF_WEEK] as? JsonArray ?: return null
            val daysOfWeek = parseDaysOfWeek(days) ?: return null

            val result = scheduleValidator.validate(FavoriteScheduleInput(enabled, hour, minute, daysOfWeek))
            return (result as? FavoriteScheduleValidationResult.Valid)?.schedule
        }

        private fun parseDaysOfWeek(days: JsonArray): Set<DayOfWeek>? {
            return days
                .map { element ->
                    val name = element.asRequiredString() ?: return null
                    DayOfWeek.entries.firstOrNull { it.name == name } ?: return null
                }.toSet()
        }

        private fun JsonElement?.asUnquotedPrimitive(): JsonPrimitive? =
            (this as? JsonPrimitive)?.takeUnless { it.isString }

        private fun JsonElement?.asRequiredString(): String? {
            val primitive = this as? JsonPrimitive ?: return null
            return if (primitive.isString) primitive.content else null
        }

        private fun JsonElement?.asOptionalString(): String? =
            when (this) {
                null, is JsonNull -> ""
                is JsonPrimitive -> if (isString) content else null
                else -> null
            }

        private fun JsonElement?.asOptionalPortString(): String? =
            when (this) {
                null, is JsonNull -> {
                    ""
                }

                is JsonPrimitive -> {
                    when {
                        isString -> content
                        intOrNull != null -> content
                        else -> null
                    }
                }

                else -> {
                    null
                }
            }

        private fun hasExcessiveNesting(
            rawText: String,
            maxDepth: Int,
        ): Boolean {
            var depth = 0
            var inString = false
            var escaped = false
            rawText.forEach { ch ->
                when {
                    escaped -> {
                        escaped = false
                    }

                    inString && ch == '\\' -> {
                        escaped = true
                    }

                    ch == '"' -> {
                        inString = !inString
                    }

                    !inString && (ch == '{' || ch == '[') -> {
                        depth += 1
                        if (depth > maxDepth) return true
                    }

                    !inString && (ch == '}' || ch == ']') && depth > 0 -> {
                        depth -= 1
                    }
                }
            }
            return false
        }

        private fun Favorite.toBackupItem(): FavoriteBackupItem =
            FavoriteBackupItem(
                macAddress = target.macAddress,
                host =
                    when (val host = target.host) {
                        TargetHost.Broadcast -> ""
                        is TargetHost.Ipv4 -> host.address
                        is TargetHost.Domain -> host.hostname
                    },
                port = target.port,
                alias = alias,
                schedule =
                    schedule?.let {
                        FavoriteBackupSchedule(
                            enabled = it.enabled,
                            hour = it.hour,
                            minute = it.minute,
                            daysOfWeek = it.daysOfWeek.sorted().map(DayOfWeek::name),
                        )
                    },
            )

        companion object {
            const val FORMAT_IDENTIFIER = "imtwol-favorites"
            const val MIN_SUPPORTED_SCHEMA_VERSION = 1
            const val CURRENT_SCHEMA_VERSION = 2

            private const val SCHEDULE_SCHEMA_VERSION = 2
            private const val UTF8_BOM = "\uFEFF"
            private const val MAX_JSON_NESTING_DEPTH = 32
            private const val KEY_FORMAT = "format"
            private const val KEY_SCHEMA_VERSION = "schemaVersion"
            private const val KEY_FAVORITES = "favorites"
            private const val KEY_MAC_ADDRESS = "macAddress"
            private const val KEY_HOST = "host"
            private const val KEY_PORT = "port"
            private const val KEY_ALIAS = "alias"
            private const val KEY_SCHEDULE = "schedule"
            private const val KEY_ENABLED = "enabled"
            private const val KEY_HOUR = "hour"
            private const val KEY_MINUTE = "minute"
            private const val KEY_DAYS_OF_WEEK = "daysOfWeek"
        }
    }
