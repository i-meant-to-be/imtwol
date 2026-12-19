package com.imeanttobe.wol.data.local

import androidx.datastore.core.CorruptionException
import androidx.datastore.core.Serializer
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import java.io.InputStream
import java.io.OutputStream

object WolSnapshotSerializer : Serializer<LocalWolSnapshot> {
    private val json =
        Json {
            ignoreUnknownKeys = true
            encodeDefaults = true
        }

    override val defaultValue: LocalWolSnapshot = LocalWolSnapshot()

    override suspend fun readFrom(input: InputStream): LocalWolSnapshot {
        val rawContent = decodeUtf8Content(input)
        return try {
            json.decodeFromString(LocalWolSnapshot.serializer(), rawContent)
        } catch (exception: SerializationException) {
            throw CorruptionException("Cannot read WOL snapshot JSON.", exception)
        } catch (exception: IllegalArgumentException) {
            throw CorruptionException("Invalid WOL snapshot JSON payload.", exception)
        }
    }

    private fun decodeUtf8Content(input: InputStream): String {
        val rawContent =
            try {
                input.readBytes().decodeToString(throwOnInvalidSequence = true)
            } catch (exception: CharacterCodingException) {
                throw CorruptionException("Invalid UTF-8 encoding in WOL snapshot.", exception)
            }
        if (rawContent.isBlank()) {
            throw CorruptionException("WOL snapshot file is empty.")
        }
        return rawContent
    }

    override suspend fun writeTo(
        t: LocalWolSnapshot,
        output: OutputStream,
    ) {
        val encoded = json.encodeToString(LocalWolSnapshot.serializer(), t)
        output.write(encoded.encodeToByteArray())
    }
}
