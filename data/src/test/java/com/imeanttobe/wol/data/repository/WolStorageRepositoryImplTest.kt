package com.imeanttobe.wol.data.repository

import com.imeanttobe.wol.data.local.WolSnapshotLocalDataSource
import com.imeanttobe.wol.domain.model.AppSnapshot
import com.imeanttobe.wol.domain.model.Favorite
import com.imeanttobe.wol.domain.model.FavoriteSchedule
import com.imeanttobe.wol.domain.model.FavoriteScheduleInput
import com.imeanttobe.wol.domain.model.FavoriteSortOrder
import com.imeanttobe.wol.domain.model.SnapshotMutation
import com.imeanttobe.wol.domain.model.StorageMode
import com.imeanttobe.wol.domain.model.StorageReadResult
import com.imeanttobe.wol.domain.model.StorageWriteError
import com.imeanttobe.wol.domain.model.StorageWriteResult
import com.imeanttobe.wol.domain.model.TargetHost
import com.imeanttobe.wol.domain.model.ThemeMode
import com.imeanttobe.wol.domain.model.WolSendResult
import com.imeanttobe.wol.domain.model.WolTarget
import com.imeanttobe.wol.domain.model.WolTargetInput
import com.imeanttobe.wol.domain.repository.FavoriteScheduleScheduler
import com.imeanttobe.wol.domain.repository.WolPacketRepository
import com.imeanttobe.wol.domain.usecase.AddFavoriteUseCase
import com.imeanttobe.wol.domain.usecase.DeleteFavoriteUseCase
import com.imeanttobe.wol.domain.usecase.RestoreFavoriteUseCase
import com.imeanttobe.wol.domain.usecase.SaveFavoriteResult
import com.imeanttobe.wol.domain.usecase.SendWakeOnLanResult
import com.imeanttobe.wol.domain.usecase.SendWakeOnLanUseCase
import com.imeanttobe.wol.domain.usecase.UpdateAdEnabledUseCase
import com.imeanttobe.wol.domain.usecase.UpdateFavoriteSortOrderUseCase
import com.imeanttobe.wol.domain.usecase.UpdateThemeModeUseCase
import com.imeanttobe.wol.domain.validator.FavoriteScheduleValidator
import com.imeanttobe.wol.domain.validator.WolTargetValidator
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.IOException
import java.time.DayOfWeek
import java.util.concurrent.atomic.AtomicInteger

class WolStorageRepositoryImplTest {
    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun atomicUpdatesPersistFavoritesHistoriesSortOrderAndThemeAcrossRestart() =
        runBlocking {
            val snapshotFile = File(tempFolder.newFolder("datastore-atomic"), "wol_snapshot.json")
            val firstJob = SupervisorJob()
            val firstRepo = createRepository(snapshotFile, CoroutineScope(firstJob + Dispatchers.IO))
            val validator = WolTargetValidator()
            val addFavorite =
                AddFavoriteUseCase(
                    storageRepository = firstRepo,
                    validator = validator,
                    scheduleValidator = FavoriteScheduleValidator(),
                    scheduleScheduler = AllowExactAlarmScheduler,
                )
            val updateTheme = UpdateThemeModeUseCase(firstRepo)
            val updateSortOrder = UpdateFavoriteSortOrderUseCase(firstRepo)
            val packetRepository =
                object : WolPacketRepository {
                    override suspend fun sendMagicPacket(target: WolTarget): WolSendResult = WolSendResult.Success
                }
            val sendWol =
                SendWakeOnLanUseCase(
                    packetRepository = packetRepository,
                    storageRepository = firstRepo,
                    validator = validator,
                )

            repeat(AppSnapshot.MAX_FAVORITES) { index ->
                val hex = index.toString(16).padStart(2, '0').uppercase()
                val saveResult =
                    addFavorite(
                        WolTargetInput(
                            macAddress = "AA:BB:CC:DD:EE:$hex",
                            host = "192.168.0.${index + 1}",
                            port = "9",
                            alias = "PC-$index",
                        ),
                        scheduleInput =
                            if (index == 0) {
                                FavoriteScheduleInput(
                                    enabled = true,
                                    hour = 8,
                                    minute = 30,
                                    daysOfWeek = setOf(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY),
                                )
                            } else {
                                null
                            },
                    )
                assertTrue(
                    "Expected Saved at index $index but got $saveResult",
                    saveResult is SaveFavoriteResult.Saved,
                )
            }

            val overLimitResult =
                addFavorite(
                    WolTargetInput(
                        macAddress = "FF:EE:DD:CC:BB:AA",
                        host = "",
                        port = "9",
                        alias = "Overflow",
                    ),
                )
            assertEquals(SaveFavoriteResult.Failed(StorageWriteError.FavoriteLimitExceeded), overLimitResult)

            repeat(AppSnapshot.MAX_HISTORIES + 5) { index ->
                val low = (index % 256).toString(16).padStart(2, '0').uppercase()
                val sendResult =
                    sendWol(
                        WolTarget(
                            macAddress = "00:11:22:33:44:$low",
                            host = TargetHost.Broadcast,
                            port = 9,
                        ),
                        alias = "History-$index",
                    )
                assertTrue(sendResult is SendWakeOnLanResult.Sent)
            }

            assertEquals(StorageWriteResult.Success(false), UpdateAdEnabledUseCase(firstRepo)(false))
            assertEquals(StorageWriteResult.Success(ThemeMode.DARK), updateTheme(ThemeMode.DARK))
            assertEquals(
                StorageWriteResult.Success(FavoriteSortOrder.ALIAS),
                updateSortOrder(FavoriteSortOrder.ALIAS),
            )

            val snapshotBeforeRestart = firstRepo.appSnapshot.first()
            assertEquals(AppSnapshot.MAX_FAVORITES, snapshotBeforeRestart.favorites.size)
            assertEquals(AppSnapshot.MAX_HISTORIES, snapshotBeforeRestart.histories.size)
            assertEquals(ThemeMode.DARK, snapshotBeforeRestart.themeMode)
            assertEquals(false, snapshotBeforeRestart.isAdEnabled)
            assertEquals(FavoriteSortOrder.ALIAS, snapshotBeforeRestart.favoriteSortOrder)
            firstJob.cancelAndJoin()

            val secondJob = SupervisorJob()
            try {
                val restartedRepo = createRepository(snapshotFile, CoroutineScope(secondJob + Dispatchers.IO))
                val readResult = restartedRepo.readSnapshot()
                assertEquals(StorageReadResult.Success(snapshotBeforeRestart), readResult)
            } finally {
                secondJob.cancelAndJoin()
            }
        }

    @Test
    fun deleteAndUndoRestorePreservesExactFavoriteMetadataAndSelectedId() =
        runBlocking {
            val snapshotFile = File(tempFolder.newFolder("datastore-undo"), "wol_snapshot.json")
            val job = SupervisorJob()
            try {
                val repo = createRepository(snapshotFile, CoroutineScope(job + Dispatchers.IO))
                val deleteFavorite = DeleteFavoriteUseCase(repo, AllowExactAlarmScheduler)
                val restoreFavorite = RestoreFavoriteUseCase(repo, AllowExactAlarmScheduler)

                val originalFavorite =
                    Favorite(
                        id = "fav-original-id",
                        target =
                            WolTarget(
                                macAddress = "AA:BB:CC:DD:EE:FF",
                                host = TargetHost.Domain("my-pc.ddns.net"),
                                port = 7,
                            ),
                        alias = "Home Desktop",
                        createdAtEpochMillis = 1_111L,
                        updatedAtEpochMillis = 2_222L,
                        lastUsedAtEpochMillis = 3_333L,
                        schedule = FavoriteSchedule.defaultEnabled(),
                    )
                val secondFavorite =
                    Favorite(
                        id = "fav-second-id",
                        target =
                            WolTarget(
                                macAddress = "11:22:33:44:55:66",
                                host = TargetHost.Broadcast,
                                port = 9,
                            ),
                        alias = "Lab PC",
                        createdAtEpochMillis = 4_444L,
                        updatedAtEpochMillis = 5_555L,
                        lastUsedAtEpochMillis = null,
                    )

                val seedResult =
                    repo.updateSnapshot {
                        SnapshotMutation.Commit(
                            newSnapshot =
                                AppSnapshot(
                                    favorites = listOf(originalFavorite, secondFavorite),
                                    selectedFavoriteId = originalFavorite.id,
                                ),
                            result = Unit,
                        )
                    }
                assertEquals(StorageWriteResult.Success(Unit), seedResult)

                val deleteResult = deleteFavorite(originalFavorite.id)
                assertTrue("Expected Success but got $deleteResult", deleteResult is StorageWriteResult.Success)
                val deleted = (deleteResult as StorageWriteResult.Success).value
                assertEquals(secondFavorite.id, repo.appSnapshot.first().selectedFavoriteId)

                val restoreResult = restoreFavorite(deleted)
                assertEquals(StorageWriteResult.Success(originalFavorite), restoreResult)

                val restoredSnapshot = repo.appSnapshot.first()
                assertEquals(originalFavorite.id, restoredSnapshot.selectedFavoriteId)
                assertEquals(originalFavorite, restoredSnapshot.favorites.first { it.id == originalFavorite.id })
            } finally {
                job.cancelAndJoin()
            }
        }

    @Test
    fun temporaryModeBlocksAllWritesAndLeavesCorruptedFileUntouchedOnDisk() =
        runBlocking {
            val snapshotFile = File(tempFolder.newFolder("datastore-temp"), "wol_snapshot.json")
            val corruptedBytes = "{corrupted-json-payload".encodeToByteArray()
            snapshotFile.writeBytes(corruptedBytes)

            val job = SupervisorJob()
            try {
                val repo = createRepository(snapshotFile, CoroutineScope(job + Dispatchers.IO))

                val readResult = repo.readSnapshot()
                assertTrue(readResult is StorageReadResult.Corrupted)

                val tempSnapshot = repo.enterTemporaryMode()
                assertEquals(AppSnapshot(), tempSnapshot)
                assertEquals(StorageMode.TEMPORARY, repo.storageMode.value)
                assertEquals(AppSnapshot(), repo.appSnapshot.first())

                val writeResult =
                    repo.updateSnapshot { current ->
                        SnapshotMutation.Commit(
                            newSnapshot = current.copy(themeMode = ThemeMode.DARK),
                            result = Unit,
                        )
                    }
                assertEquals(
                    StorageWriteResult.Failure(StorageWriteError.BlockedInTemporaryMode),
                    writeResult,
                )
                assertEquals(
                    StorageWriteResult.Failure(StorageWriteError.BlockedInTemporaryMode),
                    UpdateAdEnabledUseCase(repo)(false),
                )
                assertArrayEquals(corruptedBytes, snapshotFile.readBytes())
            } finally {
                job.cancelAndJoin()
            }
        }

    @Test
    fun resetStorageRecoversFromCorruptedFileAndRestoresPersistentUpdates() =
        runBlocking {
            val snapshotFile = File(tempFolder.newFolder("datastore-reset"), "wol_snapshot.json")
            snapshotFile.writeText("{corrupted-json")

            val job = SupervisorJob()
            try {
                val repo = createRepository(snapshotFile, CoroutineScope(job + Dispatchers.IO))

                assertTrue(repo.readSnapshot() is StorageReadResult.Corrupted)
                assertEquals(AppSnapshot(isAdEnabled = false), repo.appSnapshot.first())
                assertEquals("{corrupted-json", snapshotFile.readText())

                val resetResult = repo.resetStorage()
                assertEquals(StorageWriteResult.Success(AppSnapshot()), resetResult)
                assertEquals(StorageMode.PERSISTENT, repo.storageMode.value)
                assertEquals(StorageReadResult.Success(AppSnapshot()), repo.readSnapshot())

                val updateResult =
                    repo.updateSnapshot { current ->
                        SnapshotMutation.Commit(
                            newSnapshot = current.copy(themeMode = ThemeMode.LIGHT),
                            result = ThemeMode.LIGHT,
                        )
                    }
                assertEquals(StorageWriteResult.Success(ThemeMode.LIGHT), updateResult)
                assertEquals(ThemeMode.LIGHT, repo.appSnapshot.first().themeMode)
            } finally {
                job.cancelAndJoin()
            }
        }

    @Test
    fun abortMutationReturnsErrorWithoutModifyingPersistedSnapshot() =
        runBlocking {
            val snapshotFile = File(tempFolder.newFolder("datastore-abort"), "wol_snapshot.json")
            val job = SupervisorJob()
            try {
                val repo = createRepository(snapshotFile, CoroutineScope(job + Dispatchers.IO))
                repo.updateSnapshot { current ->
                    SnapshotMutation.Commit(
                        newSnapshot = current.copy(themeMode = ThemeMode.DARK),
                        result = Unit,
                    )
                }
                val bytesBeforeAbort = snapshotFile.readBytes()

                val abortResult =
                    repo.updateSnapshot<Unit> {
                        SnapshotMutation.Abort(StorageWriteError.DuplicateFavoriteTarget)
                    }

                assertEquals(
                    StorageWriteResult.Failure(StorageWriteError.DuplicateFavoriteTarget),
                    abortResult,
                )
                assertEquals(ThemeMode.DARK, repo.appSnapshot.first().themeMode)
                assertArrayEquals(bytesBeforeAbort, snapshotFile.readBytes())
            } finally {
                job.cancelAndJoin()
            }
        }

    @Test
    fun readAndResetReturnIoFailuresWhenSnapshotPathIsNonEmptyDirectory() =
        runBlocking {
            val snapshotDirectory = tempFolder.newFolder("datastore-io-failure")
            File(snapshotDirectory, "child.txt").writeText("keep-directory-non-empty")

            val job = SupervisorJob()
            try {
                val repo = createRepository(snapshotDirectory, CoroutineScope(job + Dispatchers.IO))

                val readResult = repo.readSnapshot()
                assertTrue("Expected IoFailure but got $readResult", readResult is StorageReadResult.IoFailure)
                assertEquals(AppSnapshot(isAdEnabled = false), repo.appSnapshot.first())
                assertEquals("keep-directory-non-empty", File(snapshotDirectory, "child.txt").readText())

                val resetResult = repo.resetStorage()
                assertTrue(
                    "Expected StorageIoFailure but got $resetResult",
                    resetResult is StorageWriteResult.Failure &&
                        resetResult.error is StorageWriteError.StorageIoFailure,
                )
            } finally {
                job.cancelAndJoin()
            }
        }

    @Test
    fun activeCollectorPreservesSnapshotWithAdsOffOnIoExceptionAndRecoversOnNextNormalRead() =
        runBlocking {
            val snapshotFile = File(tempFolder.newFolder("datastore-transient-io"), "wol_snapshot.json")
            val job = SupervisorJob()
            try {
                val favorite =
                    Favorite(
                        id = "fav-1",
                        target =
                            WolTarget(
                                macAddress = "AA:BB:CC:DD:EE:FF",
                                host = TargetHost.Broadcast,
                                port = 9,
                            ),
                        alias = "Desktop",
                        createdAtEpochMillis = 1_000L,
                    )
                val initialSnapshot =
                    AppSnapshot(
                        favorites = listOf(favorite),
                        selectedFavoriteId = favorite.id,
                        themeMode = ThemeMode.DARK,
                        isAdEnabled = true,
                    )
                val dataSource =
                    WolSnapshotLocalDataSource.create(
                        snapshotFile = snapshotFile,
                        scope = CoroutineScope(job + Dispatchers.IO),
                        ioDispatcher = Dispatchers.IO,
                    )
                dataSource.update { initialSnapshot.toLocal() }

                val subscriptionCount = AtomicInteger(0)
                val repo =
                    WolStorageRepositoryImpl(
                        localDataSource = dataSource,
                        snapshotDataProvider = {
                            flow {
                                val attempt = subscriptionCount.incrementAndGet()
                                if (attempt == 1) {
                                    emit(initialSnapshot.toLocal())
                                    throw IOException("transient read failure")
                                } else {
                                    emit(dataSource.read())
                                }
                            }
                        },
                    )

                val received = mutableListOf<AppSnapshot>()
                val fallbackDone = CompletableDeferred<Unit>()
                val recoveryDone = CompletableDeferred<Unit>()
                val collectorJob =
                    launch(Dispatchers.IO) {
                        repo.appSnapshot.collect { snapshot ->
                            received += snapshot
                            when (received.size) {
                                2 -> fallbackDone.complete(Unit)
                                3 -> recoveryDone.complete(Unit)
                            }
                        }
                    }

                withTimeout(5_000L) { fallbackDone.await() }
                assertEquals(initialSnapshot, received[0])
                assertEquals(initialSnapshot.copy(isAdEnabled = false), received[1])

                assertEquals(StorageReadResult.Success(initialSnapshot), repo.readSnapshot())
                withTimeout(5_000L) { recoveryDone.await() }
                assertEquals(initialSnapshot, received[2])

                collectorJob.cancelAndJoin()
            } finally {
                job.cancelAndJoin()
            }
        }

    private object AllowExactAlarmScheduler : FavoriteScheduleScheduler {
        override fun canScheduleExactAlarms(): Boolean = true

        override suspend fun schedule(favorite: Favorite) = Unit

        override suspend fun cancel(favoriteId: String) = Unit

        override suspend fun syncAll(favorites: List<Favorite>) = Unit

        override suspend fun cancelAll() = Unit
    }

    private fun createRepository(
        snapshotFile: File,
        scope: CoroutineScope,
    ): WolStorageRepositoryImpl =
        WolStorageRepositoryImpl(
            localDataSource =
                WolSnapshotLocalDataSource.create(
                    snapshotFile = snapshotFile,
                    scope = scope,
                    ioDispatcher = Dispatchers.IO,
                ),
        )
}
