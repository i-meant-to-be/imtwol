package com.imeanttobe.wol.domain.usecase

import com.imeanttobe.wol.domain.fake.FakeWolStorageRepository
import com.imeanttobe.wol.domain.model.AppSnapshot
import com.imeanttobe.wol.domain.model.DeletedFavorite
import com.imeanttobe.wol.domain.model.Favorite
import com.imeanttobe.wol.domain.model.FavoriteSortOrder
import com.imeanttobe.wol.domain.model.MacValidationError
import com.imeanttobe.wol.domain.model.StorageMode
import com.imeanttobe.wol.domain.model.StorageWriteError
import com.imeanttobe.wol.domain.model.StorageWriteResult
import com.imeanttobe.wol.domain.model.TargetHost
import com.imeanttobe.wol.domain.model.WolInputErrors
import com.imeanttobe.wol.domain.model.WolTarget
import com.imeanttobe.wol.domain.model.WolTargetInput
import com.imeanttobe.wol.domain.validator.WolTargetValidator
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

class FavoriteUseCasesTest {
    private val validator = WolTargetValidator()

    @Test
    fun `addFavorite returns ValidationFailed when input is invalid`() =
        runTest {
            val repository = FakeWolStorageRepository()
            val useCase =
                AddFavoriteUseCase(
                    storageRepository = repository,
                    validator = validator,
                    nowEpochMillis = { 1_000L },
                    generateId = { "fav-1" },
                )

            val result = useCase(WolTargetInput(macAddress = "   ", alias = "Desktop"))

            assertEquals(
                SaveFavoriteResult.ValidationFailed(
                    WolInputErrors(macError = MacValidationError.BLANK),
                ),
                result,
            )
            assertEquals(0, repository.updateCount)
            assertTrue(repository.currentPersistentSnapshot.favorites.isEmpty())
        }

    @Test
    fun `addFavorite sets selectedFavoriteId when adding first favorite to empty list`() =
        runTest {
            val repository = FakeWolStorageRepository()
            val useCase =
                AddFavoriteUseCase(
                    storageRepository = repository,
                    validator = validator,
                    nowEpochMillis = { 1_000L },
                    generateId = { "fav-1" },
                )

            val result =
                useCase(
                    WolTargetInput(
                        macAddress = "aa-bb-cc-dd-ee-01",
                        host = "192.168.0.10",
                        port = "9",
                        alias = "  Office PC  ",
                    ),
                )

            val expected =
                Favorite(
                    id = "fav-1",
                    target =
                        WolTarget(
                            macAddress = "AA:BB:CC:DD:EE:01",
                            host = TargetHost.Ipv4("192.168.0.10"),
                            port = 9,
                        ),
                    alias = "Office PC",
                    createdAtEpochMillis = 1_000L,
                    updatedAtEpochMillis = 1_000L,
                    lastUsedAtEpochMillis = null,
                )
            assertEquals(SaveFavoriteResult.Saved(expected), result)
            assertEquals("fav-1", repository.currentPersistentSnapshot.selectedFavoriteId)
            assertEquals(listOf(expected), repository.currentPersistentSnapshot.favorites)
        }

    @Test
    fun `addFavorite keeps existing selectedFavoriteId when adding second favorite`() =
        runTest {
            val first = favorite(index = 1)
            val repository =
                FakeWolStorageRepository(
                    initialSnapshot =
                        AppSnapshot(
                            favorites = listOf(first),
                            selectedFavoriteId = first.id,
                        ),
                )
            val useCase =
                AddFavoriteUseCase(
                    storageRepository = repository,
                    validator = validator,
                    nowEpochMillis = { 2_000L },
                    generateId = { "fav-2" },
                )

            val result =
                useCase(
                    WolTargetInput(
                        macAddress = "AA:BB:CC:DD:EE:02",
                        alias = "Second PC",
                    ),
                )

            assertTrue(result is SaveFavoriteResult.Saved)
            assertEquals(first.id, repository.currentPersistentSnapshot.selectedFavoriteId)
            assertEquals(2, repository.currentPersistentSnapshot.favorites.size)
        }

    @Test
    fun `addFavorite fails with FavoriteLimitExceeded when adding 31st distinct favorite`() =
        runTest {
            val thirtyFavorites =
                List(AppSnapshot.MAX_FAVORITES) { index ->
                    favorite(index = index)
                }
            val repository =
                FakeWolStorageRepository(
                    initialSnapshot =
                        AppSnapshot(
                            favorites = thirtyFavorites,
                            selectedFavoriteId = thirtyFavorites.first().id,
                        ),
                )
            val useCase =
                AddFavoriteUseCase(
                    storageRepository = repository,
                    validator = validator,
                    nowEpochMillis = { 5_000L },
                    generateId = { "fav-31" },
                )

            val result =
                useCase(
                    WolTargetInput(
                        macAddress = "00:11:22:33:44:FF",
                        alias = "Overflow",
                    ),
                )

            assertEquals(
                SaveFavoriteResult.Failed(StorageWriteError.FavoriteLimitExceeded),
                result,
            )
            assertEquals(AppSnapshot.MAX_FAVORITES, repository.currentPersistentSnapshot.favorites.size)
        }

    @Test
    fun `addFavorite updates existing favorite when list already has 30 items`() =
        runTest {
            val thirtyFavorites =
                List(AppSnapshot.MAX_FAVORITES) { index ->
                    favorite(
                        index = index,
                        alias = "Old $index",
                        createdAt = 100L + index,
                        updatedAt = 200L + index,
                        lastUsedAt = 300L + index,
                    )
                }
            val targetFavorite = thirtyFavorites[5]
            val repository =
                FakeWolStorageRepository(
                    initialSnapshot =
                        AppSnapshot(
                            favorites = thirtyFavorites,
                            selectedFavoriteId = thirtyFavorites.first().id,
                        ),
                )
            val useCase =
                AddFavoriteUseCase(
                    storageRepository = repository,
                    validator = validator,
                    nowEpochMillis = { 9_999L },
                    generateId = { "unused-id" },
                )

            val result =
                useCase(
                    WolTargetInput(
                        macAddress = targetFavorite.target.macAddress.lowercase(Locale.ROOT),
                        alias = "  Updated Alias  ",
                    ),
                )

            val expectedUpdated =
                targetFavorite.copy(
                    alias = "Updated Alias",
                    updatedAtEpochMillis = 9_999L,
                )
            assertEquals(SaveFavoriteResult.Saved(expectedUpdated), result)
            assertEquals(AppSnapshot.MAX_FAVORITES, repository.currentPersistentSnapshot.favorites.size)
            val persisted = repository.currentPersistentSnapshot.favorites.first { it.id == targetFavorite.id }
            assertEquals(expectedUpdated, persisted)
            assertEquals(targetFavorite.createdAtEpochMillis, persisted.createdAtEpochMillis)
            assertEquals(targetFavorite.lastUsedAtEpochMillis, persisted.lastUsedAtEpochMillis)
        }

    @Test
    fun `updateFavorite returns ValidationFailed when input is invalid`() =
        runTest {
            val existing = favorite(index = 1)
            val repository =
                FakeWolStorageRepository(
                    initialSnapshot =
                        AppSnapshot(
                            favorites = listOf(existing),
                            selectedFavoriteId = existing.id,
                        ),
                )
            val useCase =
                UpdateFavoriteUseCase(
                    storageRepository = repository,
                    validator = validator,
                    nowEpochMillis = { 2_000L },
                )

            val result =
                useCase(
                    favoriteId = existing.id,
                    input = WolTargetInput(macAddress = "invalid-mac"),
                )

            assertEquals(
                SaveFavoriteResult.ValidationFailed(
                    WolInputErrors(macError = MacValidationError.INVALID_FORMAT),
                ),
                result,
            )
            assertEquals(0, repository.updateCount)
        }

    @Test
    fun `updateFavorite updates target alias and updatedAt while preserving id timestamps and selection`() =
        runTest {
            val first =
                favorite(
                    index = 1,
                    alias = "First",
                    createdAt = 100L,
                    updatedAt = 200L,
                    lastUsedAt = 300L,
                )
            val second = favorite(index = 2, alias = "Second")
            val repository =
                FakeWolStorageRepository(
                    initialSnapshot =
                        AppSnapshot(
                            favorites = listOf(first, second),
                            selectedFavoriteId = second.id,
                        ),
                )
            val useCase =
                UpdateFavoriteUseCase(
                    storageRepository = repository,
                    validator = validator,
                    nowEpochMillis = { 5_555L },
                )

            val result =
                useCase(
                    favoriteId = first.id,
                    input =
                        WolTargetInput(
                            macAddress = "112233445566",
                            host = "nas.local",
                            port = "7",
                            alias = "  Home NAS  ",
                        ),
                )

            val expected =
                first.copy(
                    target =
                        WolTarget(
                            macAddress = "11:22:33:44:55:66",
                            host = TargetHost.Domain("nas.local"),
                            port = 7,
                        ),
                    alias = "Home NAS",
                    updatedAtEpochMillis = 5_555L,
                )
            assertEquals(SaveFavoriteResult.Saved(expected), result)
            assertEquals(second.id, repository.currentPersistentSnapshot.selectedFavoriteId)
            val persisted = repository.currentPersistentSnapshot.favorites.first { it.id == first.id }
            assertEquals(expected, persisted)
            assertEquals(100L, persisted.createdAtEpochMillis)
            assertEquals(300L, persisted.lastUsedAtEpochMillis)
        }

    @Test
    fun `updateFavorite fails with DuplicateFavoriteTarget when target matches another favorite`() =
        runTest {
            val first = favorite(index = 1)
            val second = favorite(index = 2)
            val initialSnapshot =
                AppSnapshot(
                    favorites = listOf(first, second),
                    selectedFavoriteId = first.id,
                )
            val repository = FakeWolStorageRepository(initialSnapshot = initialSnapshot)
            val useCase =
                UpdateFavoriteUseCase(
                    storageRepository = repository,
                    validator = validator,
                    nowEpochMillis = { 2_000L },
                )

            val result =
                useCase(
                    favoriteId = first.id,
                    input =
                        WolTargetInput(
                            macAddress = second.target.macAddress,
                            alias = "Conflict",
                        ),
                )

            assertEquals(
                SaveFavoriteResult.Failed(StorageWriteError.DuplicateFavoriteTarget),
                result,
            )
            assertEquals(initialSnapshot, repository.currentPersistentSnapshot)
        }

    @Test
    fun `updateFavorite fails with FavoriteNotFound when favoriteId does not exist`() =
        runTest {
            val first = favorite(index = 1)
            val initialSnapshot =
                AppSnapshot(
                    favorites = listOf(first),
                    selectedFavoriteId = first.id,
                )
            val repository = FakeWolStorageRepository(initialSnapshot = initialSnapshot)
            val useCase =
                UpdateFavoriteUseCase(
                    storageRepository = repository,
                    validator = validator,
                    nowEpochMillis = { 2_000L },
                )

            val result =
                useCase(
                    favoriteId = "missing-id",
                    input = WolTargetInput(macAddress = "AA:BB:CC:DD:EE:FF", alias = "Missing"),
                )

            assertEquals(
                SaveFavoriteResult.Failed(StorageWriteError.FavoriteNotFound),
                result,
            )
            assertEquals(initialSnapshot, repository.currentPersistentSnapshot)
        }

    @Test
    fun `deleteFavorite replaces selectedFavoriteId using favoriteSortOrder when deleting selected favorite`() =
        runTest {
            val selected = favorite(index = 1, alias = "Charlie")
            val secondInSort = favorite(index = 2, alias = "Bravo")
            val firstInSort = favorite(index = 3, alias = "Alpha")
            val repository =
                FakeWolStorageRepository(
                    initialSnapshot =
                        AppSnapshot(
                            favorites = listOf(selected, secondInSort, firstInSort),
                            selectedFavoriteId = selected.id,
                            favoriteSortOrder = FavoriteSortOrder.ALIAS,
                        ),
                )
            val useCase = DeleteFavoriteUseCase(repository)

            val result = useCase(selected.id)

            assertEquals(
                StorageWriteResult.Success(
                    DeletedFavorite(
                        favorite = selected,
                        previousSelectedFavoriteId = selected.id,
                    ),
                ),
                result,
            )
            assertEquals(listOf(secondInSort, firstInSort), repository.currentPersistentSnapshot.favorites)
            assertEquals(firstInSort.id, repository.currentPersistentSnapshot.selectedFavoriteId)
        }

    @Test
    fun `deleteFavorite sets selectedFavoriteId to null when deleting last favorite`() =
        runTest {
            val onlyFavorite = favorite(index = 1)
            val repository =
                FakeWolStorageRepository(
                    initialSnapshot =
                        AppSnapshot(
                            favorites = listOf(onlyFavorite),
                            selectedFavoriteId = onlyFavorite.id,
                        ),
                )
            val useCase = DeleteFavoriteUseCase(repository)

            val result = useCase(onlyFavorite.id)

            assertEquals(
                StorageWriteResult.Success(
                    DeletedFavorite(
                        favorite = onlyFavorite,
                        previousSelectedFavoriteId = onlyFavorite.id,
                    ),
                ),
                result,
            )
            assertTrue(repository.currentPersistentSnapshot.favorites.isEmpty())
            assertNull(repository.currentPersistentSnapshot.selectedFavoriteId)
        }

    @Test
    fun `deleteFavorite keeps current selectedFavoriteId when deleting non-selected favorite`() =
        runTest {
            val selected = favorite(index = 1, alias = "Alpha")
            val other = favorite(index = 2, alias = "Beta")
            val repository =
                FakeWolStorageRepository(
                    initialSnapshot =
                        AppSnapshot(
                            favorites = listOf(selected, other),
                            selectedFavoriteId = selected.id,
                        ),
                )
            val useCase = DeleteFavoriteUseCase(repository)

            val result = useCase(other.id)

            assertEquals(
                StorageWriteResult.Success(
                    DeletedFavorite(
                        favorite = other,
                        previousSelectedFavoriteId = selected.id,
                    ),
                ),
                result,
            )
            assertEquals(listOf(selected), repository.currentPersistentSnapshot.favorites)
            assertEquals(selected.id, repository.currentPersistentSnapshot.selectedFavoriteId)
        }

    @Test
    fun `deleteFavorite returns FavoriteNotFound when favoriteId does not exist`() =
        runTest {
            val existing = favorite(index = 1)
            val repository =
                FakeWolStorageRepository(
                    initialSnapshot =
                        AppSnapshot(
                            favorites = listOf(existing),
                            selectedFavoriteId = existing.id,
                        ),
                )
            val useCase = DeleteFavoriteUseCase(repository)

            val result = useCase("unknown-id")

            assertEquals(StorageWriteResult.Failure(StorageWriteError.FavoriteNotFound), result)
            assertEquals(listOf(existing), repository.currentPersistentSnapshot.favorites)
        }

    @Test
    fun `restoreFavorite restores exact fields and previous selectedFavoriteId`() =
        runTest {
            val original =
                Favorite(
                    id = "fav-original",
                    target =
                        WolTarget(
                            macAddress = "AA:BB:CC:DD:EE:01",
                            host = TargetHost.Ipv4("192.168.1.50"),
                            port = 4000,
                        ),
                    alias = "Workstation",
                    createdAtEpochMillis = 1_111L,
                    updatedAtEpochMillis = 2_222L,
                    lastUsedAtEpochMillis = 3_333L,
                )
            val other = favorite(index = 2, alias = "Other")
            val repository =
                FakeWolStorageRepository(
                    initialSnapshot =
                        AppSnapshot(
                            favorites = listOf(original, other),
                            selectedFavoriteId = original.id,
                        ),
                )
            val deleteUseCase = DeleteFavoriteUseCase(repository)
            val restoreUseCase = RestoreFavoriteUseCase(repository)

            val deleted = (deleteUseCase(original.id) as StorageWriteResult.Success).value
            assertEquals(other.id, repository.currentPersistentSnapshot.selectedFavoriteId)

            val restoredResult = restoreUseCase(deleted)

            assertEquals(StorageWriteResult.Success(original), restoredResult)
            assertEquals(original.id, repository.currentPersistentSnapshot.selectedFavoriteId)
            val persisted = repository.currentPersistentSnapshot.favorites.first { it.id == original.id }
            assertEquals(original, persisted)
        }

    @Test
    fun `restoreFavorite selects restored item when list was empty`() =
        runTest {
            val lastFavorite = favorite(index = 1, alias = "Last")
            val repository =
                FakeWolStorageRepository(
                    initialSnapshot =
                        AppSnapshot(
                            favorites = listOf(lastFavorite),
                            selectedFavoriteId = lastFavorite.id,
                        ),
                )
            val deleteUseCase = DeleteFavoriteUseCase(repository)
            val restoreUseCase = RestoreFavoriteUseCase(repository)

            val deleted = (deleteUseCase(lastFavorite.id) as StorageWriteResult.Success).value
            assertNull(repository.currentPersistentSnapshot.selectedFavoriteId)

            val restoredResult =
                restoreUseCase(
                    deleted.copy(previousSelectedFavoriteId = null),
                )

            assertEquals(StorageWriteResult.Success(lastFavorite), restoredResult)
            assertEquals(lastFavorite.id, repository.currentPersistentSnapshot.selectedFavoriteId)
            assertEquals(listOf(lastFavorite), repository.currentPersistentSnapshot.favorites)
        }

    @Test
    fun `restoreFavorite fails with FavoriteLimitExceeded when already at 30 favorites`() =
        runTest {
            val thirtyFavorites =
                List(AppSnapshot.MAX_FAVORITES) { index ->
                    favorite(index = index)
                }
            val repository =
                FakeWolStorageRepository(
                    initialSnapshot =
                        AppSnapshot(
                            favorites = thirtyFavorites,
                            selectedFavoriteId = thirtyFavorites.first().id,
                        ),
                )
            val restoreUseCase = RestoreFavoriteUseCase(repository)
            val deleted =
                DeletedFavorite(
                    favorite = favorite(index = 99),
                    previousSelectedFavoriteId = null,
                )

            val result = restoreUseCase(deleted)

            assertEquals(
                StorageWriteResult.Failure(StorageWriteError.FavoriteLimitExceeded),
                result,
            )
            assertEquals(AppSnapshot.MAX_FAVORITES, repository.currentPersistentSnapshot.favorites.size)
        }

    @Test
    fun `restoreFavorite fails with DuplicateFavoriteTarget when another favorite has same target`() =
        runTest {
            val deletedFavorite = favorite(index = 1, alias = "Deleted")
            val replacementFavorite =
                favorite(index = 2, alias = "Replacement")
                    .copy(target = deletedFavorite.target)
            val repository =
                FakeWolStorageRepository(
                    initialSnapshot =
                        AppSnapshot(
                            favorites = listOf(replacementFavorite),
                            selectedFavoriteId = replacementFavorite.id,
                        ),
                )
            val restoreUseCase = RestoreFavoriteUseCase(repository)

            val result =
                restoreUseCase(
                    DeletedFavorite(
                        favorite = deletedFavorite,
                        previousSelectedFavoriteId = deletedFavorite.id,
                    ),
                )

            assertEquals(
                StorageWriteResult.Failure(StorageWriteError.DuplicateFavoriteTarget),
                result,
            )
            assertEquals(listOf(replacementFavorite), repository.currentPersistentSnapshot.favorites)
        }

    @Test
    fun `selectFavorite selects valid id and fails with FavoriteNotFound for unknown id`() =
        runTest {
            val first = favorite(index = 1)
            val second = favorite(index = 2)
            val repository =
                FakeWolStorageRepository(
                    initialSnapshot =
                        AppSnapshot(
                            favorites = listOf(first, second),
                            selectedFavoriteId = first.id,
                        ),
                )
            val useCase = SelectFavoriteUseCase(repository)

            val success = useCase(second.id)
            assertEquals(StorageWriteResult.Success(second.id), success)
            assertEquals(second.id, repository.currentPersistentSnapshot.selectedFavoriteId)

            val failure = useCase("unknown-id")
            assertEquals(StorageWriteResult.Failure(StorageWriteError.FavoriteNotFound), failure)
            assertEquals(second.id, repository.currentPersistentSnapshot.selectedFavoriteId)
        }

    @Test
    fun `updateFavoriteSortOrder persists updated sort order in snapshot`() =
        runTest {
            val repository =
                FakeWolStorageRepository(
                    initialSnapshot = AppSnapshot(favoriteSortOrder = FavoriteSortOrder.RECENTLY_USED),
                )
            val useCase = UpdateFavoriteSortOrderUseCase(repository)

            val result = useCase(FavoriteSortOrder.ALIAS)

            assertEquals(StorageWriteResult.Success(FavoriteSortOrder.ALIAS), result)
            assertEquals(FavoriteSortOrder.ALIAS, repository.currentPersistentSnapshot.favoriteSortOrder)
        }

    @Test
    fun `all favorite write use cases return BlockedInTemporaryMode without modifying persistent snapshot`() =
        runTest {
            val existing = favorite(index = 1, alias = "Existing")
            val initialSnapshot =
                AppSnapshot(
                    favorites = listOf(existing),
                    selectedFavoriteId = existing.id,
                    favoriteSortOrder = FavoriteSortOrder.RECENTLY_USED,
                )
            val repository =
                FakeWolStorageRepository(
                    initialSnapshot = initialSnapshot,
                    initialMode = StorageMode.TEMPORARY,
                )

            val addUseCase =
                AddFavoriteUseCase(
                    storageRepository = repository,
                    validator = validator,
                    nowEpochMillis = { 10_000L },
                    generateId = { "fav-new" },
                )
            val updateUseCase =
                UpdateFavoriteUseCase(
                    storageRepository = repository,
                    validator = validator,
                    nowEpochMillis = { 10_000L },
                )
            val deleteUseCase = DeleteFavoriteUseCase(repository)
            val restoreUseCase = RestoreFavoriteUseCase(repository)
            val selectUseCase = SelectFavoriteUseCase(repository)
            val updateSortOrderUseCase = UpdateFavoriteSortOrderUseCase(repository)

            assertEquals(
                SaveFavoriteResult.Failed(StorageWriteError.BlockedInTemporaryMode),
                addUseCase(WolTargetInput(macAddress = "AA:BB:CC:DD:EE:FF", alias = "New")),
            )
            assertEquals(
                SaveFavoriteResult.Failed(StorageWriteError.BlockedInTemporaryMode),
                updateUseCase(existing.id, WolTargetInput(macAddress = "AA:BB:CC:DD:EE:FF", alias = "Updated")),
            )
            assertEquals(
                StorageWriteResult.Failure(StorageWriteError.BlockedInTemporaryMode),
                deleteUseCase(existing.id),
            )
            assertEquals(
                StorageWriteResult.Failure(StorageWriteError.BlockedInTemporaryMode),
                restoreUseCase(DeletedFavorite(favorite = favorite(index = 2), previousSelectedFavoriteId = null)),
            )
            assertEquals(
                StorageWriteResult.Failure(StorageWriteError.BlockedInTemporaryMode),
                selectUseCase(existing.id),
            )
            assertEquals(
                StorageWriteResult.Failure(StorageWriteError.BlockedInTemporaryMode),
                updateSortOrderUseCase(FavoriteSortOrder.REGISTERED),
            )

            assertEquals(initialSnapshot, repository.currentPersistentSnapshot)
        }

    private fun favorite(
        index: Int,
        alias: String = "Device $index",
        createdAt: Long = 1_000L + index,
        updatedAt: Long = createdAt,
        lastUsedAt: Long? = null,
    ): Favorite {
        val lastOctet = index.toString(16).uppercase(Locale.ROOT).padStart(2, '0')
        return Favorite(
            id = "fav-$index",
            target = WolTarget(macAddress = "00:11:22:33:44:$lastOctet"),
            alias = alias,
            createdAtEpochMillis = createdAt,
            updatedAtEpochMillis = updatedAt,
            lastUsedAtEpochMillis = lastUsedAt,
        )
    }
}
