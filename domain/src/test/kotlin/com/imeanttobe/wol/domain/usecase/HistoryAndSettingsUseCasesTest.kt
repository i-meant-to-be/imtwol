package com.imeanttobe.wol.domain.usecase

import com.imeanttobe.wol.domain.fake.FakeWolStorageRepository
import com.imeanttobe.wol.domain.model.AppSnapshot
import com.imeanttobe.wol.domain.model.DeletedHistory
import com.imeanttobe.wol.domain.model.Favorite
import com.imeanttobe.wol.domain.model.FavoriteSchedule
import com.imeanttobe.wol.domain.model.FavoriteSortOrder
import com.imeanttobe.wol.domain.model.SendHistory
import com.imeanttobe.wol.domain.model.StorageMode
import com.imeanttobe.wol.domain.model.StorageReadResult
import com.imeanttobe.wol.domain.model.StorageWriteError
import com.imeanttobe.wol.domain.model.StorageWriteResult
import com.imeanttobe.wol.domain.model.TargetHost
import com.imeanttobe.wol.domain.model.ThemeMode
import com.imeanttobe.wol.domain.model.WolTarget
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HistoryAndSettingsUseCasesTest {
    @Test
    fun `promote history to favorite adds favorite and sets selectedFavoriteId when favorites were empty`() =
        runTest {
            val history =
                SendHistory(
                    id = "hist-1",
                    target = sampleTarget(1),
                    alias = "Workstation",
                    sentAtEpochMillis = 1_000L,
                )
            val repository =
                FakeWolStorageRepository(
                    initialSnapshot =
                        AppSnapshot(
                            histories = listOf(history),
                            selectedFavoriteId = null,
                        ),
                )
            val useCase =
                PromoteHistoryToFavoriteUseCase(
                    storageRepository = repository,
                    nowEpochMillis = { 5_000L },
                    generateId = { "fav-generated" },
                )

            val result = useCase(history)

            val expectedFavorite =
                Favorite(
                    id = "fav-generated",
                    target = history.target,
                    alias = "Workstation",
                    createdAtEpochMillis = 5_000L,
                    updatedAtEpochMillis = 5_000L,
                    lastUsedAtEpochMillis = null,
                )
            assertEquals(StorageWriteResult.Success(expectedFavorite), result)
            assertEquals(listOf(expectedFavorite), repository.currentPersistentSnapshot.favorites)
            assertEquals("fav-generated", repository.currentPersistentSnapshot.selectedFavoriteId)
            assertEquals(listOf(history), repository.currentPersistentSnapshot.histories)
        }

    @Test
    fun `promote history to favorite fails with FavoriteLimitExceeded when 30 distinct favorites exist`() =
        runTest {
            val existingFavorites = (1..AppSnapshot.MAX_FAVORITES).map { sampleFavorite(it) }
            val history =
                SendHistory(
                    id = "hist-31",
                    target = sampleTarget(31),
                    alias = "Extra PC",
                    sentAtEpochMillis = 9_000L,
                )
            val initialSnapshot =
                AppSnapshot(
                    favorites = existingFavorites,
                    histories = listOf(history),
                    selectedFavoriteId = existingFavorites.first().id,
                )
            val repository = FakeWolStorageRepository(initialSnapshot = initialSnapshot)
            val useCase =
                PromoteHistoryToFavoriteUseCase(
                    storageRepository = repository,
                    nowEpochMillis = { 10_000L },
                    generateId = { "fav-31" },
                )

            val result = useCase(history)

            assertEquals(StorageWriteResult.Failure(StorageWriteError.FavoriteLimitExceeded), result)
            assertEquals(initialSnapshot, repository.currentPersistentSnapshot)
        }

    @Test
    fun `promote history updates existing favorite at limit and keeps alias when history alias is blank`() =
        runTest {
            val existingFavorites =
                (1..AppSnapshot.MAX_FAVORITES).map { index ->
                    sampleFavorite(
                        index = index,
                        alias = "Saved PC $index",
                        createdAtEpochMillis = 100L * index,
                        updatedAtEpochMillis = 200L * index,
                        lastUsedAtEpochMillis = 300L * index,
                    )
                }
            val targetFavorite = existingFavorites[4]
            val blankAliasHistory =
                SendHistory(
                    id = "hist-blank",
                    target = targetFavorite.target,
                    alias = "   ",
                    sentAtEpochMillis = 9_000L,
                )
            val repository =
                FakeWolStorageRepository(
                    initialSnapshot =
                        AppSnapshot(
                            favorites = existingFavorites,
                            histories = listOf(blankAliasHistory),
                            selectedFavoriteId = existingFavorites.first().id,
                        ),
                )
            val useCase =
                PromoteHistoryToFavoriteUseCase(
                    storageRepository = repository,
                    nowEpochMillis = { 12_000L },
                    generateId = { "unused-id" },
                )

            val result = useCase(blankAliasHistory)

            val expectedUpdated =
                targetFavorite.copy(
                    alias = "Saved PC 5",
                    updatedAtEpochMillis = 12_000L,
                )
            assertEquals(StorageWriteResult.Success(expectedUpdated), result)
            assertEquals(AppSnapshot.MAX_FAVORITES, repository.currentPersistentSnapshot.favorites.size)
            assertEquals(expectedUpdated, repository.currentPersistentSnapshot.favorites[4])
            assertEquals(existingFavorites.first().id, repository.currentPersistentSnapshot.selectedFavoriteId)
        }

    @Test
    fun `promote history updates existing favorite alias when history alias is non-blank at limit`() =
        runTest {
            val existingFavorites =
                (1..AppSnapshot.MAX_FAVORITES).map { index ->
                    sampleFavorite(
                        index = index,
                        alias = "Old Alias $index",
                        createdAtEpochMillis = 100L * index,
                        updatedAtEpochMillis = 200L * index,
                        lastUsedAtEpochMillis = 300L * index,
                    )
                }
            val targetFavorite = existingFavorites[9]
            val namedHistory =
                SendHistory(
                    id = "hist-named",
                    target = targetFavorite.target,
                    alias = "New History Alias",
                    sentAtEpochMillis = 15_000L,
                )
            val repository =
                FakeWolStorageRepository(
                    initialSnapshot =
                        AppSnapshot(
                            favorites = existingFavorites,
                            histories = listOf(namedHistory),
                            selectedFavoriteId = existingFavorites.first().id,
                        ),
                )
            val useCase =
                PromoteHistoryToFavoriteUseCase(
                    storageRepository = repository,
                    nowEpochMillis = { 20_000L },
                    generateId = { "unused-id" },
                )

            val result = useCase(namedHistory)

            val expectedUpdated =
                targetFavorite.copy(
                    alias = "New History Alias",
                    updatedAtEpochMillis = 20_000L,
                )
            assertEquals(StorageWriteResult.Success(expectedUpdated), result)
            assertEquals(AppSnapshot.MAX_FAVORITES, repository.currentPersistentSnapshot.favorites.size)
            assertEquals(expectedUpdated, repository.currentPersistentSnapshot.favorites[9])
            assertEquals(existingFavorites.first().id, repository.currentPersistentSnapshot.selectedFavoriteId)
        }

    @Test
    fun `delete history removes matching entry and preserves other snapshot fields`() =
        runTest {
            val favorite = sampleFavorite(1)
            val firstHistory = sampleHistory(1, sentAtEpochMillis = 3_000L)
            val targetHistory = sampleHistory(2, sentAtEpochMillis = 2_000L)
            val thirdHistory = sampleHistory(3, sentAtEpochMillis = 1_000L)
            val repository =
                FakeWolStorageRepository(
                    initialSnapshot =
                        AppSnapshot(
                            favorites = listOf(favorite),
                            histories = listOf(firstHistory, targetHistory, thirdHistory),
                            selectedFavoriteId = favorite.id,
                            favoriteSortOrder = FavoriteSortOrder.ALIAS,
                            themeMode = ThemeMode.DARK,
                        ),
                )
            val useCase = DeleteHistoryUseCase(repository)

            val result = useCase(targetHistory.id)

            assertEquals(StorageWriteResult.Success(DeletedHistory(targetHistory)), result)
            val snapshot = repository.currentPersistentSnapshot
            assertEquals(listOf(firstHistory, thirdHistory), snapshot.histories)
            assertEquals(listOf(favorite), snapshot.favorites)
            assertEquals(favorite.id, snapshot.selectedFavoriteId)
            assertEquals(FavoriteSortOrder.ALIAS, snapshot.favoriteSortOrder)
            assertEquals(ThemeMode.DARK, snapshot.themeMode)
        }

    @Test
    fun `delete history with non-existent id returns Success null without modifying snapshot`() =
        runTest {
            val initialSnapshot =
                AppSnapshot(
                    favorites = listOf(sampleFavorite(1)),
                    histories = listOf(sampleHistory(1, sentAtEpochMillis = 1_000L)),
                    selectedFavoriteId = "fav-1",
                    favoriteSortOrder = FavoriteSortOrder.REGISTERED,
                    themeMode = ThemeMode.LIGHT,
                )
            val repository = FakeWolStorageRepository(initialSnapshot = initialSnapshot)
            val useCase = DeleteHistoryUseCase(repository)

            val result = useCase("missing-history-id")

            assertEquals(StorageWriteResult.Success(null), result)
            assertEquals(initialSnapshot, repository.currentPersistentSnapshot)
        }

    @Test
    fun `restore history restores exact original entry in descending sentAtEpochMillis order`() =
        runTest {
            val newest = sampleHistory(1, sentAtEpochMillis = 3_000L)
            val deletedTarget =
                SendHistory(
                    id = "hist-original",
                    target = sampleTarget(2),
                    alias = "Studio Rig",
                    sentAtEpochMillis = 2_000L,
                )
            val oldest = sampleHistory(3, sentAtEpochMillis = 1_000L)
            val repository =
                FakeWolStorageRepository(
                    initialSnapshot =
                        AppSnapshot(
                            histories = listOf(newest, deletedTarget, oldest),
                        ),
                )
            val deleteUseCase = DeleteHistoryUseCase(repository)
            val restoreUseCase = RestoreHistoryUseCase(repository)

            val deleteResult = deleteUseCase(deletedTarget.id)
            val deleted = (deleteResult as StorageWriteResult.Success).value!!
            assertEquals(listOf(newest, oldest), repository.currentPersistentSnapshot.histories)

            val restoreResult = restoreUseCase(deleted)

            assertEquals(StorageWriteResult.Success(deletedTarget), restoreResult)
            assertEquals(
                listOf(newest, deletedTarget, oldest),
                repository.currentPersistentSnapshot.histories,
            )
        }

    @Test
    fun `restore history enforces MAX_HISTORIES cap by evicting oldest entry`() =
        runTest {
            val existingHistories =
                (1..AppSnapshot.MAX_HISTORIES).map { index ->
                    sampleHistory(
                        index = index,
                        sentAtEpochMillis = (AppSnapshot.MAX_HISTORIES + 1 - index) * 100L,
                    )
                }
            val restored =
                SendHistory(
                    id = "hist-restored",
                    target = sampleTarget(150),
                    alias = "Restored Box",
                    sentAtEpochMillis = 9_950L,
                )
            val repository =
                FakeWolStorageRepository(
                    initialSnapshot = AppSnapshot(histories = existingHistories),
                )
            val useCase = RestoreHistoryUseCase(repository)

            val result = useCase(DeletedHistory(restored))

            assertEquals(StorageWriteResult.Success(restored), result)
            val histories = repository.currentPersistentSnapshot.histories
            assertEquals(AppSnapshot.MAX_HISTORIES, histories.size)
            assertEquals(existingHistories.first(), histories[0])
            assertEquals(restored, histories[1])
            assertTrue(histories.none { it.id == existingHistories.last().id })
            assertEquals(
                histories.sortedWith(compareByDescending<SendHistory> { it.sentAtEpochMillis }.thenBy { it.id }),
                histories,
            )
        }

    @Test
    fun `restore history keeps newer entry when same target already exists without creating duplicates`() =
        runTest {
            val sharedTarget = sampleTarget(10)
            val newerHistory =
                SendHistory(
                    id = "hist-newer",
                    target = sharedTarget,
                    alias = "Newer Alias",
                    sentAtEpochMillis = 5_000L,
                )
            val olderDeleted =
                SendHistory(
                    id = "hist-older",
                    target = sharedTarget,
                    alias = "Older Alias",
                    sentAtEpochMillis = 2_000L,
                )
            val otherHistory = sampleHistory(2, sentAtEpochMillis = 3_000L)
            val repository =
                FakeWolStorageRepository(
                    initialSnapshot =
                        AppSnapshot(
                            histories = listOf(newerHistory, otherHistory),
                        ),
                )
            val useCase = RestoreHistoryUseCase(repository)

            val result = useCase(DeletedHistory(olderDeleted))

            assertEquals(StorageWriteResult.Success(newerHistory), result)
            assertEquals(listOf(newerHistory, otherHistory), repository.currentPersistentSnapshot.histories)
            assertEquals(1, repository.currentPersistentSnapshot.histories.count { it.target == sharedTarget })
        }

    @Test
    fun `clear histories empties histories while preserving favorites selection sort order and theme mode`() =
        runTest {
            val favorites = listOf(sampleFavorite(1), sampleFavorite(2))
            val repository =
                FakeWolStorageRepository(
                    initialSnapshot =
                        AppSnapshot(
                            favorites = favorites,
                            histories =
                                listOf(
                                    sampleHistory(1, sentAtEpochMillis = 3_000L),
                                    sampleHistory(2, sentAtEpochMillis = 2_000L),
                                ),
                            selectedFavoriteId = favorites[1].id,
                            favoriteSortOrder = FavoriteSortOrder.REGISTERED,
                            themeMode = ThemeMode.DARK,
                        ),
                )
            val useCase = ClearHistoriesUseCase(repository)

            val result = useCase()

            assertEquals(StorageWriteResult.Success(Unit), result)
            val snapshot = repository.currentPersistentSnapshot
            assertTrue(snapshot.histories.isEmpty())
            assertEquals(favorites, snapshot.favorites)
            assertEquals(favorites[1].id, snapshot.selectedFavoriteId)
            assertEquals(FavoriteSortOrder.REGISTERED, snapshot.favoriteSortOrder)
            assertEquals(ThemeMode.DARK, snapshot.themeMode)
        }

    @Test
    fun `update theme mode transitions SYSTEM to DARK to LIGHT while preserving all other fields`() =
        runTest {
            val favorites = listOf(sampleFavorite(1))
            val histories = listOf(sampleHistory(1, sentAtEpochMillis = 4_000L))
            val repository =
                FakeWolStorageRepository(
                    initialSnapshot =
                        AppSnapshot(
                            favorites = favorites,
                            histories = histories,
                            selectedFavoriteId = favorites.first().id,
                            favoriteSortOrder = FavoriteSortOrder.ALIAS,
                            themeMode = ThemeMode.SYSTEM,
                        ),
                )
            val useCase = UpdateThemeModeUseCase(repository)

            val darkResult = useCase(ThemeMode.DARK)
            assertEquals(StorageWriteResult.Success(ThemeMode.DARK), darkResult)
            assertEquals(
                AppSnapshot(
                    favorites = favorites,
                    histories = histories,
                    selectedFavoriteId = favorites.first().id,
                    favoriteSortOrder = FavoriteSortOrder.ALIAS,
                    themeMode = ThemeMode.DARK,
                ),
                repository.currentPersistentSnapshot,
            )

            val lightResult = useCase(ThemeMode.LIGHT)
            assertEquals(StorageWriteResult.Success(ThemeMode.LIGHT), lightResult)
            assertEquals(
                AppSnapshot(
                    favorites = favorites,
                    histories = histories,
                    selectedFavoriteId = favorites.first().id,
                    favoriteSortOrder = FavoriteSortOrder.ALIAS,
                    themeMode = ThemeMode.LIGHT,
                ),
                repository.currentPersistentSnapshot,
            )
        }

    @Test
    fun `history and settings use cases fail with BlockedInTemporaryMode without modifying snapshot`() =
        runTest {
            val history = sampleHistory(1, sentAtEpochMillis = 5_000L)
            val persistentSnapshot =
                AppSnapshot(
                    favorites = listOf(sampleFavorite(1)),
                    histories = listOf(history),
                    selectedFavoriteId = "fav-1",
                    favoriteSortOrder = FavoriteSortOrder.REGISTERED,
                    themeMode = ThemeMode.DARK,
                )
            val repository =
                FakeWolStorageRepository(
                    initialSnapshot = persistentSnapshot,
                    initialMode = StorageMode.TEMPORARY,
                )

            val promoteResult =
                PromoteHistoryToFavoriteUseCase(
                    storageRepository = repository,
                    nowEpochMillis = { 10_000L },
                    generateId = { "fav-new" },
                )(history)
            val deleteResult = DeleteHistoryUseCase(repository)(history.id)
            val restoreResult =
                RestoreHistoryUseCase(repository)(
                    DeletedHistory(sampleHistory(2, sentAtEpochMillis = 1_000L)),
                )
            val clearResult = ClearHistoriesUseCase(repository)()
            val themeResult = UpdateThemeModeUseCase(repository)(ThemeMode.LIGHT)

            val blocked = StorageWriteResult.Failure(StorageWriteError.BlockedInTemporaryMode)
            assertEquals(blocked, promoteResult)
            assertEquals(blocked, deleteResult)
            assertEquals(blocked, restoreResult)
            assertEquals(blocked, clearResult)
            assertEquals(blocked, themeResult)
            assertEquals(persistentSnapshot, repository.currentPersistentSnapshot)
            assertNull(repository.currentActiveSnapshot.selectedFavoriteId)
            assertTrue(repository.currentActiveSnapshot.histories.isEmpty())
        }

    @Test
    fun `promote history preserves existing favorite schedule`() =
        runTest {
            val schedule = FavoriteSchedule.defaultEnabled()
            val existing = sampleFavorite(1, alias = "Old").copy(schedule = schedule)
            val history =
                SendHistory(
                    id = "hist-1",
                    target = existing.target,
                    alias = "Promoted",
                    sentAtEpochMillis = 9_000L,
                )
            val repository =
                FakeWolStorageRepository(
                    initialSnapshot = AppSnapshot(favorites = listOf(existing), histories = listOf(history)),
                )
            val useCase =
                PromoteHistoryToFavoriteUseCase(
                    storageRepository = repository,
                    nowEpochMillis = { 10_000L },
                    generateId = { "unused" },
                )

            val result = useCase(history)

            assertEquals(
                StorageWriteResult.Success(existing.copy(alias = "Promoted", updatedAtEpochMillis = 10_000L)),
                result,
            )
            assertEquals(
                schedule,
                repository.currentPersistentSnapshot.favorites
                    .first()
                    .schedule,
            )
        }

    @Test
    fun adSettingDefaultsOnAndUpdatesOnlyItsOwnField() =
        runTest {
            val snapshot =
                AppSnapshot(themeMode = ThemeMode.DARK, histories = listOf(sampleHistory(1, sentAtEpochMillis = 100L)))
            val repository = FakeWolStorageRepository(initialSnapshot = snapshot)
            val update = UpdateAdEnabledUseCase(repository)

            assertTrue(snapshot.isAdEnabled)
            assertEquals(StorageWriteResult.Success(false), update(false))
            assertEquals(StorageReadResult.Success(snapshot.copy(isAdEnabled = false)), repository.readSnapshot())
            assertEquals(StorageWriteResult.Success(true), update(true))
            assertEquals(StorageReadResult.Success(snapshot), repository.readSnapshot())
        }

    private fun sampleTarget(index: Int): WolTarget {
        val suffix = index.toString(16).padStart(2, '0').uppercase()
        return WolTarget(
            macAddress = "AA:BB:CC:DD:00:$suffix",
            host = TargetHost.Ipv4("192.168.0.$index"),
            port = 9,
        )
    }

    private fun sampleFavorite(
        index: Int,
        alias: String = "Device $index",
        createdAtEpochMillis: Long = 1_000L + index,
        updatedAtEpochMillis: Long = createdAtEpochMillis,
        lastUsedAtEpochMillis: Long? = null,
    ): Favorite =
        Favorite(
            id = "fav-$index",
            target = sampleTarget(index),
            alias = alias,
            createdAtEpochMillis = createdAtEpochMillis,
            updatedAtEpochMillis = updatedAtEpochMillis,
            lastUsedAtEpochMillis = lastUsedAtEpochMillis,
        )

    private fun sampleHistory(
        index: Int,
        alias: String = "History $index",
        sentAtEpochMillis: Long,
    ): SendHistory =
        SendHistory(
            id = "hist-$index",
            target = sampleTarget(index),
            alias = alias,
            sentAtEpochMillis = sentAtEpochMillis,
        )
}
