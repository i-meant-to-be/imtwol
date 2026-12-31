package com.imeanttobe.wol.domain.usecase

import com.imeanttobe.wol.domain.fake.FakeFavoriteBackupRepository
import com.imeanttobe.wol.domain.fake.FakeWolStorageRepository
import com.imeanttobe.wol.domain.model.AppSnapshot
import com.imeanttobe.wol.domain.model.BackupFavoriteEntry
import com.imeanttobe.wol.domain.model.Favorite
import com.imeanttobe.wol.domain.model.FavoriteBackupReadResult
import com.imeanttobe.wol.domain.model.FavoriteBackupWriteResult
import com.imeanttobe.wol.domain.model.FavoriteExportResult
import com.imeanttobe.wol.domain.model.FavoriteImportResult
import com.imeanttobe.wol.domain.model.FavoriteImportSummary
import com.imeanttobe.wol.domain.model.FavoriteSchedule
import com.imeanttobe.wol.domain.model.FavoriteSortOrder
import com.imeanttobe.wol.domain.model.FavoriteTransferError
import com.imeanttobe.wol.domain.model.StorageMode
import com.imeanttobe.wol.domain.model.StorageReadResult
import com.imeanttobe.wol.domain.model.StorageWriteError
import com.imeanttobe.wol.domain.model.TargetHost
import com.imeanttobe.wol.domain.model.WolTarget
import com.imeanttobe.wol.domain.model.WolTargetInput
import com.imeanttobe.wol.domain.validator.WolTargetValidator
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.DayOfWeek

class FavoriteBackupUseCasesTest {
    private val validator = WolTargetValidator()

    @Test
    fun exportFavoritesWritesSortedFavoritesWithTimestamp() =
        runTest {
            val favoriteB =
                Favorite(
                    id = "fav-b",
                    target = WolTarget("AA:BB:CC:DD:EE:02", TargetHost.Broadcast, 9),
                    alias = "Beta",
                    createdAtEpochMillis = 100L,
                    schedule = FavoriteSchedule(true, 7, 30, setOf(DayOfWeek.MONDAY)),
                )
            val favoriteA =
                Favorite(
                    id = "fav-a",
                    target = WolTarget("AA:BB:CC:DD:EE:01", TargetHost.Ipv4("192.168.0.10"), 7),
                    alias = "Alpha",
                    createdAtEpochMillis = 200L,
                )
            val storage =
                FakeWolStorageRepository(
                    initialSnapshot =
                        AppSnapshot(
                            favorites = listOf(favoriteB, favoriteA),
                            favoriteSortOrder = FavoriteSortOrder.ALIAS,
                        ),
                )
            val backup = FakeFavoriteBackupRepository()
            val useCase = ExportFavoritesUseCase(storage, backup, nowEpochMillis = { 9_000L })

            val result = useCase("content://backup/favorites.json")

            assertEquals(FavoriteExportResult.Success(2), result)
            assertEquals("content://backup/favorites.json", backup.lastWriteUri)
            assertEquals(listOf(favoriteA, favoriteB), backup.lastWrittenFavorites)
            assertEquals(9_000L, backup.lastExportedAtEpochMillis)
        }

    @Test
    fun exportFavoritesFailsWhenNoFavoritesOrTemporaryModeOrIoFailure() =
        runTest {
            val emptyStorage = FakeWolStorageRepository()
            val backup = FakeFavoriteBackupRepository()
            val exportEmpty = ExportFavoritesUseCase(emptyStorage, backup, nowEpochMillis = { 1L })
            assertEquals(
                FavoriteExportResult.Failure(FavoriteTransferError.NoFavoritesToExport),
                exportEmpty("content://empty.json"),
            )
            assertEquals(0, backup.writeCallCount)

            val tempStorage = FakeWolStorageRepository(initialMode = StorageMode.TEMPORARY)
            val exportTemp = ExportFavoritesUseCase(tempStorage, backup, nowEpochMillis = { 1L })
            assertEquals(
                FavoriteExportResult.Failure(FavoriteTransferError.BlockedInTemporaryMode),
                exportTemp("content://temp.json"),
            )

            val readFailStorage =
                FakeWolStorageRepository().apply {
                    readHandler = { StorageReadResult.IoFailure("disk error") }
                }
            val exportReadFail = ExportFavoritesUseCase(readFailStorage, backup, nowEpochMillis = { 1L })
            assertEquals(
                FavoriteExportResult.Failure(FavoriteTransferError.StorageIoFailure),
                exportReadFail("content://readfail.json"),
            )

            val validStorage =
                FakeWolStorageRepository(
                    initialSnapshot =
                        AppSnapshot(
                            favorites =
                                listOf(
                                    Favorite(
                                        id = "fav-1",
                                        target = WolTarget("AA:BB:CC:DD:EE:01"),
                                        createdAtEpochMillis = 1L,
                                    ),
                                ),
                        ),
                )
            backup.writeResult = FavoriteBackupWriteResult.Failure(FavoriteTransferError.WriteFailed)
            val exportWriteFail = ExportFavoritesUseCase(validStorage, backup, nowEpochMillis = { 1L })
            assertEquals(
                FavoriteExportResult.Failure(FavoriteTransferError.WriteFailed),
                exportWriteFail("content://writefail.json"),
            )
        }

    @Test
    fun importFavoritesMergesLenientlyPreservesDuplicatesAndEnforcesLimit() =
        runTest {
            val existing =
                (1..28).map { index ->
                    Favorite(
                        id = "existing-$index",
                        target = WolTarget(macFor(index), TargetHost.Broadcast, 9),
                        alias = "Existing $index",
                        createdAtEpochMillis = index.toLong(),
                    )
                }
            val storage =
                FakeWolStorageRepository(
                    initialSnapshot =
                        AppSnapshot(
                            favorites = existing,
                            selectedFavoriteId = "existing-5",
                        ),
                )
            val backup = FakeFavoriteBackupRepository()
            val longAlias = "  ${"가".repeat(35)}  "
            backup.readResult =
                FavoriteBackupReadResult.Success(
                    listOf(
                        // Duplicate of existing-1 (different format, should preserve existing alias)
                        BackupFavoriteEntry.Parsed(
                            WolTargetInput(
                                macAddress = macFor(1).lowercase().replace(':', '-'),
                                host = "",
                                port = "9",
                                alias = "New Alias Should Not Overwrite",
                            ),
                        ),
                        // Malformed raw JSON entry
                        BackupFavoriteEntry.Malformed,
                        // Invalid MAC
                        BackupFavoriteEntry.Parsed(
                            WolTargetInput(macAddress = "ZZ:ZZ:ZZ:ZZ:ZZ:ZZ", host = "", port = "9", alias = "Bad"),
                        ),
                        // Valid new entry #1 (slot 29) with >30 codepoint alias
                        BackupFavoriteEntry.Parsed(
                            WolTargetInput(
                                macAddress = macFor(29).replace(':', '-'),
                                host = "192.168.0.29",
                                port = "7",
                                alias = longAlias,
                            ),
                        ),
                        // Duplicate of entry #1 within same file
                        BackupFavoriteEntry.Parsed(
                            WolTargetInput(
                                macAddress = macFor(29),
                                host = "192.168.0.29",
                                port = "7",
                                alias = "Dup In File",
                            ),
                        ),
                        // Valid new entry #2 (slot 30 - reaches MAX_FAVORITES)
                        BackupFavoriteEntry.Parsed(
                            WolTargetInput(
                                macAddress = macFor(30),
                                host = "nas.example.com",
                                port = "",
                                alias = "NAS",
                            ),
                        ),
                        // Valid new entry #3 (exceeds 30 limit -> limitSkipped)
                        BackupFavoriteEntry.Parsed(
                            WolTargetInput(
                                macAddress = macFor(31),
                                host = "",
                                port = "9",
                                alias = "Overflow",
                            ),
                        ),
                    ),
                )

            var nextId = 1
            val useCase =
                ImportFavoritesUseCase(
                    storageRepository = storage,
                    backupRepository = backup,
                    validator = validator,
                    nowEpochMillis = { 5_000L },
                    generateId = { "imported-${nextId++}" },
                )

            val result = useCase("content://backup/import.json")

            assertEquals(
                FavoriteImportResult.Success(
                    FavoriteImportSummary(
                        totalEntryCount = 7,
                        addedCount = 2,
                        duplicateCount = 2,
                        invalidCount = 2,
                        limitSkippedCount = 1,
                    ),
                ),
                result,
            )

            val snapshot = storage.currentPersistentSnapshot
            assertEquals(AppSnapshot.MAX_FAVORITES, snapshot.favorites.size)
            assertEquals("existing-5", snapshot.selectedFavoriteId)
            assertEquals("Existing 1", snapshot.favorites.first { it.id == "existing-1" }.alias)

            val importedOne = snapshot.favorites.first { it.id == "imported-1" }
            assertEquals(macFor(29), importedOne.target.macAddress)
            assertEquals(TargetHost.Ipv4("192.168.0.29"), importedOne.target.host)
            assertEquals(7, importedOne.target.port)
            assertEquals("가".repeat(WolTarget.MAX_ALIAS_LENGTH), importedOne.alias)
            assertNull(importedOne.lastUsedAtEpochMillis)

            val importedTwo = snapshot.favorites.first { it.id == "imported-2" }
            assertEquals(TargetHost.Domain("nas.example.com"), importedTwo.target.host)
            assertEquals(WolTarget.DEFAULT_PORT, importedTwo.target.port)
            assertEquals("NAS", importedTwo.alias)
        }

    @Test
    fun importFavoritesSelectsFirstImportedWhenStartingEmpty() =
        runTest {
            val storage = FakeWolStorageRepository()
            val backup =
                FakeFavoriteBackupRepository().apply {
                    readResult =
                        FavoriteBackupReadResult.Success(
                            listOf(
                                BackupFavoriteEntry.Parsed(
                                    WolTargetInput(
                                        macAddress = "AA:BB:CC:DD:EE:01",
                                        host = "",
                                        port = "9",
                                        alias = "PC 1",
                                    ),
                                ),
                                BackupFavoriteEntry.Parsed(
                                    WolTargetInput(
                                        macAddress = "AA:BB:CC:DD:EE:02",
                                        host = "",
                                        port = "9",
                                        alias = "PC 2",
                                    ),
                                ),
                            ),
                        )
                }
            var nextId = 1
            val useCase =
                ImportFavoritesUseCase(
                    storageRepository = storage,
                    backupRepository = backup,
                    validator = validator,
                    nowEpochMillis = { 2_000L },
                    generateId = { "imp-${nextId++}" },
                )

            val result = useCase("content://empty-start.json")

            assertEquals(
                FavoriteImportResult.Success(
                    FavoriteImportSummary(
                        totalEntryCount = 2,
                        addedCount = 2,
                        duplicateCount = 0,
                        invalidCount = 0,
                        limitSkippedCount = 0,
                    ),
                ),
                result,
            )
            assertEquals("imp-1", storage.currentPersistentSnapshot.selectedFavoriteId)
        }

    @Test
    fun importDisablesNewSchedulesAndPreservesExistingActiveSchedules() =
        runTest {
            val enabled = FavoriteSchedule(true, 7, 30, setOf(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY))
            val disabled = FavoriteSchedule(false, 19, 45, setOf(DayOfWeek.FRIDAY))
            val existing =
                Favorite(
                    "existing",
                    WolTarget(macFor(1), TargetHost.Broadcast, 9),
                    createdAtEpochMillis = 1L,
                    schedule = enabled,
                )
            val storage = FakeWolStorageRepository(initialSnapshot = AppSnapshot(favorites = listOf(existing)))
            val backup =
                FakeFavoriteBackupRepository().apply {
                    readResult =
                        FavoriteBackupReadResult.Success(
                            listOf(
                                BackupFavoriteEntry.Parsed(WolTargetInput(macFor(1)), disabled),
                                BackupFavoriteEntry.Parsed(WolTargetInput(macFor(2)), enabled),
                                BackupFavoriteEntry.Parsed(WolTargetInput(macFor(2)), disabled),
                                BackupFavoriteEntry.Parsed(WolTargetInput(macFor(3)), disabled),
                                BackupFavoriteEntry.Parsed(WolTargetInput(macFor(4))),
                                BackupFavoriteEntry.Malformed,
                            ),
                        )
                }
            val useCase = ImportFavoritesUseCase(storage, backup, validator)

            assertEquals(
                FavoriteImportResult.Success(
                    FavoriteImportSummary(6, 3, 2, 1, 0, hasDisabledImportedSchedule = true),
                ),
                useCase("content://scheduled.json"),
            )
            val favorites = storage.currentPersistentSnapshot.favorites
            assertEquals(existing, favorites.first())
            assertEquals(listOf(enabled, enabled.copy(enabled = false), disabled, null), favorites.map { it.schedule })
        }

    @Test
    fun importReportsOnlySchedulesAddedByTheCommittedMerge() =
        runTest {
            val enabled = FavoriteSchedule(true, 7, 30, setOf(DayOfWeek.MONDAY))
            val existing =
                Favorite(
                    "existing",
                    WolTarget(macFor(1), TargetHost.Broadcast, 9),
                    createdAtEpochMillis = 1L,
                    schedule = enabled,
                )
            val storage =
                FakeWolStorageRepository(initialSnapshot = AppSnapshot(favorites = listOf(existing))).apply {
                    // 사전 검사 결과와 실제 저장 시점의 스냅샷이 다른 상황을 재현함.
                    readHandler = { StorageReadResult.Success(AppSnapshot()) }
                }
            val backup =
                FakeFavoriteBackupRepository().apply {
                    readResult =
                        FavoriteBackupReadResult.Success(
                            listOf(
                                BackupFavoriteEntry.Parsed(WolTargetInput(macFor(1)), enabled),
                                BackupFavoriteEntry.Parsed(WolTargetInput(macFor(2)), enabled.copy(enabled = false)),
                            ),
                        )
                }
            val useCase = ImportFavoritesUseCase(storage, backup, validator)

            assertEquals(
                FavoriteImportResult.Success(FavoriteImportSummary(2, 1, 1, 0, 0)),
                useCase("content://concurrent.json"),
            )
            assertEquals(existing, storage.currentPersistentSnapshot.favorites.first())
            assertEquals(1, storage.updateCount)
        }

    @Test
    fun importFavoritesHandlesFileErrorsTemporaryModeAndStorageWriteFailure() =
        runTest {
            val tempStorage = FakeWolStorageRepository(initialMode = StorageMode.TEMPORARY)
            val backup = FakeFavoriteBackupRepository()
            val importTemp = ImportFavoritesUseCase(tempStorage, backup, validator, { 1L }, { "id" })
            assertEquals(
                FavoriteImportResult.Failure(FavoriteTransferError.BlockedInTemporaryMode),
                importTemp("content://temp.json"),
            )
            assertEquals(0, backup.readCallCount)

            val normalStorage = FakeWolStorageRepository()
            backup.readResult = FavoriteBackupReadResult.Failure(FavoriteTransferError.UnsupportedSchemaVersion)
            val importUnsupported = ImportFavoritesUseCase(normalStorage, backup, validator, { 1L }, { "id" })
            assertEquals(
                FavoriteImportResult.Failure(FavoriteTransferError.UnsupportedSchemaVersion),
                importUnsupported("content://future.json"),
            )
            assertEquals(0, normalStorage.updateCount)

            backup.readResult =
                FavoriteBackupReadResult.Success(
                    listOf(
                        BackupFavoriteEntry.Parsed(
                            WolTargetInput(macAddress = "AA:BB:CC:DD:EE:01", host = "", port = "9", alias = "PC"),
                            schedule = FavoriteSchedule(true, 7, 30, setOf(DayOfWeek.MONDAY)),
                        ),
                    ),
                )
            normalStorage.nextWriteFailure = StorageWriteError.StorageIoFailure("io")
            assertEquals(
                FavoriteImportResult.Failure(FavoriteTransferError.StorageIoFailure),
                importUnsupported("content://write-fail.json"),
            )
            assertEquals(emptyList<Favorite>(), normalStorage.currentPersistentSnapshot.favorites)
        }

    @Test
    fun importFavoritesSkipsUpdateSnapshotWhenNothingAddedAndCountsOverLimitDuplicatesAsLimitSkipped() =
        runTest {
            val fullExisting =
                (1..AppSnapshot.MAX_FAVORITES).map { index ->
                    Favorite(
                        id = "existing-$index",
                        target = WolTarget(macFor(index), TargetHost.Broadcast, 9),
                        createdAtEpochMillis = index.toLong(),
                    )
                }
            val storage = FakeWolStorageRepository(initialSnapshot = AppSnapshot(favorites = fullExisting))
            val backup =
                FakeFavoriteBackupRepository().apply {
                    readResult =
                        FavoriteBackupReadResult.Success(
                            listOf(
                                BackupFavoriteEntry.Parsed(
                                    WolTargetInput(macFor(31), "", "9", "Over 1"),
                                    schedule = FavoriteSchedule(true, 7, 30, setOf(DayOfWeek.MONDAY)),
                                ),
                                BackupFavoriteEntry.Parsed(WolTargetInput(macFor(31), "", "9", "Over 1 repeat")),
                            ),
                        )
                }
            val useCase = ImportFavoritesUseCase(storage, backup, validator, { 1L }, { "id" })

            val result = useCase("content://full.json")

            assertEquals(
                FavoriteImportResult.Success(
                    FavoriteImportSummary(
                        totalEntryCount = 2,
                        addedCount = 0,
                        duplicateCount = 0,
                        invalidCount = 0,
                        limitSkippedCount = 2,
                    ),
                ),
                result,
            )
            assertEquals(0, storage.updateCount)
        }

    private fun macFor(index: Int): String = "AA:BB:CC:DD:EE:%02X".format(index)
}
