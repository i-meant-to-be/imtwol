package com.imeanttobe.wol.data.repository

import com.imeanttobe.wol.data.backup.DocumentReadBytesResult
import com.imeanttobe.wol.data.backup.DocumentStreamGateway
import com.imeanttobe.wol.data.backup.DocumentWriteBytesResult
import com.imeanttobe.wol.data.backup.FavoriteBackupJsonCodec
import com.imeanttobe.wol.domain.model.BackupFavoriteEntry
import com.imeanttobe.wol.domain.model.Favorite
import com.imeanttobe.wol.domain.model.FavoriteBackupReadResult
import com.imeanttobe.wol.domain.model.FavoriteBackupWriteResult
import com.imeanttobe.wol.domain.model.FavoriteSchedule
import com.imeanttobe.wol.domain.model.FavoriteTransferError
import com.imeanttobe.wol.domain.model.TargetHost
import com.imeanttobe.wol.domain.model.WolTarget
import com.imeanttobe.wol.domain.model.WolTargetInput
import com.imeanttobe.wol.domain.validator.FavoriteScheduleValidator
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.DayOfWeek

class FavoriteBackupRepositoryImplTest {
    private val codec = FavoriteBackupJsonCodec(FavoriteScheduleValidator())

    @Test
    fun writeAndReadFavoritesRoundTripThroughGateway() =
        runTest {
            val gateway = FakeDocumentStreamGateway()
            val repository = FavoriteBackupRepositoryImpl(gateway, codec)
            val schedule = FavoriteSchedule(true, 7, 30, setOf(DayOfWeek.MONDAY))
            val favorites =
                listOf(
                    Favorite(
                        id = "fav-1",
                        target = WolTarget("AA:BB:CC:DD:EE:01", TargetHost.Ipv4("192.168.0.2"), 9),
                        alias = "Desktop",
                        createdAtEpochMillis = 10L,
                        schedule = schedule,
                    ),
                )

            val writeResult =
                repository.writeFavorites(
                    documentUri = "content://doc/1",
                    favorites = favorites,
                    exportedAtEpochMillis = 999L,
                )
            assertEquals(FavoriteBackupWriteResult.Success, writeResult)

            val readResult = repository.readFavorites("content://doc/1")
            assertEquals(
                FavoriteBackupReadResult.Success(
                    listOf(
                        BackupFavoriteEntry.Parsed(
                            WolTargetInput("AA:BB:CC:DD:EE:01", "192.168.0.2", "9", "Desktop"),
                            schedule = schedule,
                        ),
                    ),
                ),
                readResult,
            )
            assertEquals(FavoriteBackupRepositoryImpl.MAX_BACKUP_FILE_BYTES, gateway.lastMaxBytes)
        }

    @Test
    fun mapsGatewayFailuresToDomainTransferErrors() =
        runTest {
            val gateway = FakeDocumentStreamGateway()
            val repository = FavoriteBackupRepositoryImpl(gateway, codec)

            gateway.nextWriteResult = DocumentWriteBytesResult.Failed
            assertEquals(
                FavoriteBackupWriteResult.Failure(FavoriteTransferError.WriteFailed),
                repository.writeFavorites("content://doc/fail", emptyList(), 1L),
            )

            gateway.nextReadResult = DocumentReadBytesResult.TooLarge
            assertEquals(
                FavoriteBackupReadResult.Failure(FavoriteTransferError.FileTooLarge),
                repository.readFavorites("content://doc/large"),
            )

            gateway.nextReadResult = DocumentReadBytesResult.Failed
            assertEquals(
                FavoriteBackupReadResult.Failure(FavoriteTransferError.ReadFailed),
                repository.readFavorites("content://doc/missing"),
            )
        }

    private class FakeDocumentStreamGateway : DocumentStreamGateway {
        private val storedBytes = mutableMapOf<String, ByteArray>()

        var nextWriteResult: DocumentWriteBytesResult? = null
        var nextReadResult: DocumentReadBytesResult? = null
        var lastMaxBytes: Int? = null
            private set

        override suspend fun writeBytes(
            documentUri: String,
            bytes: ByteArray,
        ): DocumentWriteBytesResult {
            nextWriteResult?.let { return it }
            storedBytes[documentUri] = bytes
            return DocumentWriteBytesResult.Success
        }

        override suspend fun readBytes(
            documentUri: String,
            maxBytes: Int,
        ): DocumentReadBytesResult {
            lastMaxBytes = maxBytes
            nextReadResult?.let { return it }
            val bytes = storedBytes[documentUri] ?: return DocumentReadBytesResult.Failed
            return if (bytes.size > maxBytes) {
                DocumentReadBytesResult.TooLarge
            } else {
                DocumentReadBytesResult.Success(bytes)
            }
        }
    }
}
