package com.imeanttobe.wol.domain.usecase

import com.imeanttobe.wol.domain.fake.FakeFavoriteScheduleScheduler
import com.imeanttobe.wol.domain.fake.FakeWolStorageRepository
import com.imeanttobe.wol.domain.model.AppSnapshot
import com.imeanttobe.wol.domain.model.DeletedFavorite
import com.imeanttobe.wol.domain.model.Favorite
import com.imeanttobe.wol.domain.model.FavoriteSchedule
import com.imeanttobe.wol.domain.model.FavoriteScheduleInput
import com.imeanttobe.wol.domain.model.FavoriteScheduleUpdate
import com.imeanttobe.wol.domain.model.FavoriteSortOrder
import com.imeanttobe.wol.domain.model.MacValidationError
import com.imeanttobe.wol.domain.model.ScheduleValidationError
import com.imeanttobe.wol.domain.model.StorageMode
import com.imeanttobe.wol.domain.model.StorageWriteError
import com.imeanttobe.wol.domain.model.StorageWriteResult
import com.imeanttobe.wol.domain.model.TargetHost
import com.imeanttobe.wol.domain.model.WolInputErrors
import com.imeanttobe.wol.domain.model.WolTarget
import com.imeanttobe.wol.domain.model.WolTargetInput
import com.imeanttobe.wol.domain.validator.FavoriteScheduleValidator
import com.imeanttobe.wol.domain.validator.WolTargetValidator
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.util.Locale

class FavoriteUseCasesTest {
    private val validator = WolTargetValidator()
    private val scheduleValidator = FavoriteScheduleValidator()

    @Test
    fun `addFavorite returns ValidationFailed when input is invalid`() =
        runTest {
            val repository = FakeWolStorageRepository()
            val useCase =
                AddFavoriteUseCase(
                    storageRepository = repository,
                    validator = validator,
                    scheduleValidator = scheduleValidator,
                    scheduleScheduler = FakeFavoriteScheduleScheduler(),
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
                    scheduleValidator = scheduleValidator,
                    scheduleScheduler = FakeFavoriteScheduleScheduler(),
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
                    scheduleValidator = scheduleValidator,
                    scheduleScheduler = FakeFavoriteScheduleScheduler(),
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
                    scheduleValidator = scheduleValidator,
                    scheduleScheduler = FakeFavoriteScheduleScheduler(),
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
                    scheduleValidator = scheduleValidator,
                    scheduleScheduler = FakeFavoriteScheduleScheduler(),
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
                    scheduleValidator = scheduleValidator,
                    scheduleScheduler = FakeFavoriteScheduleScheduler(),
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
                    scheduleValidator = scheduleValidator,
                    scheduleScheduler = FakeFavoriteScheduleScheduler(),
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
            val scheduler = FakeFavoriteScheduleScheduler()
            val useCase =
                UpdateFavoriteUseCase(
                    storageRepository = repository,
                    validator = validator,
                    scheduleValidator = scheduleValidator,
                    scheduleScheduler = scheduler,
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
            assertTrue(scheduler.events.isEmpty())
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
                    scheduleValidator = scheduleValidator,
                    scheduleScheduler = FakeFavoriteScheduleScheduler(),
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
            val useCase = DeleteFavoriteUseCase(repository, FakeFavoriteScheduleScheduler())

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
            val useCase = DeleteFavoriteUseCase(repository, FakeFavoriteScheduleScheduler())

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
            val useCase = DeleteFavoriteUseCase(repository, FakeFavoriteScheduleScheduler())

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
            val useCase = DeleteFavoriteUseCase(repository, FakeFavoriteScheduleScheduler())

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
            val deleteUseCase = DeleteFavoriteUseCase(repository, FakeFavoriteScheduleScheduler())
            val restoreUseCase = RestoreFavoriteUseCase(repository, FakeFavoriteScheduleScheduler())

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
            val deleteUseCase = DeleteFavoriteUseCase(repository, FakeFavoriteScheduleScheduler())
            val restoreUseCase = RestoreFavoriteUseCase(repository, FakeFavoriteScheduleScheduler())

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
            val restoreUseCase = RestoreFavoriteUseCase(repository, FakeFavoriteScheduleScheduler())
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
            val restoreUseCase = RestoreFavoriteUseCase(repository, FakeFavoriteScheduleScheduler())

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

            val scheduler = FakeFavoriteScheduleScheduler()
            val addUseCase =
                AddFavoriteUseCase(
                    storageRepository = repository,
                    validator = validator,
                    scheduleValidator = scheduleValidator,
                    scheduleScheduler = scheduler,
                    nowEpochMillis = { 10_000L },
                    generateId = { "fav-new" },
                )
            val updateUseCase =
                UpdateFavoriteUseCase(
                    storageRepository = repository,
                    validator = validator,
                    scheduleValidator = scheduleValidator,
                    scheduleScheduler = scheduler,
                    nowEpochMillis = { 10_000L },
                )
            val deleteUseCase = DeleteFavoriteUseCase(repository, scheduler)
            val restoreUseCase = RestoreFavoriteUseCase(repository, scheduler)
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
            assertTrue(scheduler.events.isEmpty())
            assertEquals(0, scheduler.cancelAllCount)
        }

    @Test
    fun `addFavorite syncs enabled schedule and blocks saving when exact alarm permission denied`() =
        runTest {
            val enabledInput =
                FavoriteScheduleInput(
                    enabled = true,
                    hour = 8,
                    minute = 30,
                    daysOfWeek = setOf(DayOfWeek.MONDAY, DayOfWeek.FRIDAY),
                )
            val permittedRepo = FakeWolStorageRepository()
            val permittedScheduler = FakeFavoriteScheduleScheduler(canScheduleExactAlarmsValue = true)
            val addPermitted =
                AddFavoriteUseCase(
                    storageRepository = permittedRepo,
                    validator = validator,
                    scheduleValidator = scheduleValidator,
                    scheduleScheduler = permittedScheduler,
                    nowEpochMillis = { 1_000L },
                    generateId = { "fav-sched" },
                )

            val saved =
                (
                    addPermitted(
                        input = WolTargetInput(macAddress = "AA:BB:CC:DD:EE:01", alias = "Morning PC"),
                        scheduleInput = enabledInput,
                    ) as SaveFavoriteResult.Saved
                ).favorite

            assertEquals(listOf(saved), permittedScheduler.scheduledFavorites)
            assertTrue(permittedScheduler.cancelledFavoriteIds.isEmpty())

            val deniedRepo = FakeWolStorageRepository()
            val deniedScheduler = FakeFavoriteScheduleScheduler(canScheduleExactAlarmsValue = false)
            val addDenied =
                AddFavoriteUseCase(
                    storageRepository = deniedRepo,
                    validator = validator,
                    scheduleValidator = scheduleValidator,
                    scheduleScheduler = deniedScheduler,
                    nowEpochMillis = { 1_000L },
                    generateId = { "fav-sched" },
                )

            val deniedResult =
                addDenied(
                    input = WolTargetInput(macAddress = "AA:BB:CC:DD:EE:01", alias = "Morning PC"),
                    scheduleInput = enabledInput,
                )

            assertEquals(SaveFavoriteResult.ExactAlarmPermissionRequired, deniedResult)
            assertEquals(0, deniedRepo.updateCount)
            assertTrue(deniedRepo.currentPersistentSnapshot.favorites.isEmpty())
            assertTrue(deniedScheduler.events.isEmpty())
        }

    @Test
    fun `addFavorite overwrites existing schedule and cancels alarm when saved disabled or null`() =
        runTest {
            val existing =
                favorite(index = 1).copy(
                    schedule = FavoriteSchedule.defaultEnabled(),
                )
            val repository =
                FakeWolStorageRepository(
                    initialSnapshot = AppSnapshot(favorites = listOf(existing), selectedFavoriteId = existing.id),
                )
            val scheduler = FakeFavoriteScheduleScheduler()
            val useCase =
                AddFavoriteUseCase(
                    storageRepository = repository,
                    validator = validator,
                    scheduleValidator = scheduleValidator,
                    scheduleScheduler = scheduler,
                    nowEpochMillis = { 2_000L },
                    generateId = { "unused" },
                )

            val disabledInput =
                FavoriteScheduleInput(
                    enabled = false,
                    hour = 10,
                    minute = 15,
                    daysOfWeek = setOf(DayOfWeek.TUESDAY),
                )
            val updated =
                (
                    useCase(
                        input = WolTargetInput(macAddress = existing.target.macAddress, alias = "Updated"),
                        scheduleInput = disabledInput,
                    ) as SaveFavoriteResult.Saved
                ).favorite

            assertEquals(
                FavoriteSchedule(enabled = false, hour = 10, minute = 15, daysOfWeek = setOf(DayOfWeek.TUESDAY)),
                updated.schedule,
            )
            assertEquals(listOf(existing.id), scheduler.cancelledFavoriteIds)
            assertTrue(scheduler.scheduledFavorites.isEmpty())

            useCase(
                input = WolTargetInput(macAddress = existing.target.macAddress, alias = "Cleared"),
                scheduleInput = null,
            )
            assertNull(
                repository.currentPersistentSnapshot.favorites
                    .first()
                    .schedule,
            )
            assertEquals(listOf(existing.id, existing.id), scheduler.cancelledFavoriteIds)
        }

    @Test
    fun `addFavorite merges target and schedule validation errors without calling scheduler`() =
        runTest {
            val repository = FakeWolStorageRepository()
            val scheduler = FakeFavoriteScheduleScheduler()
            val useCase =
                AddFavoriteUseCase(
                    storageRepository = repository,
                    validator = validator,
                    scheduleValidator = scheduleValidator,
                    scheduleScheduler = scheduler,
                )

            val result =
                useCase(
                    input = WolTargetInput(macAddress = ""),
                    scheduleInput =
                        FavoriteScheduleInput(
                            enabled = true,
                            hour = 9,
                            minute = 0,
                            daysOfWeek = emptySet(),
                        ),
                )

            assertEquals(
                SaveFavoriteResult.ValidationFailed(
                    WolInputErrors(
                        macError = MacValidationError.BLANK,
                        scheduleError = ScheduleValidationError.EMPTY_DAYS_OF_WEEK,
                    ),
                ),
                result,
            )
            assertEquals(0, repository.updateCount)
            assertTrue(scheduler.events.isEmpty())
        }

    @Test
    fun `updateFavorite preserves existing schedule by default and syncs explicit overwrite`() =
        runTest {
            val initialSchedule = FavoriteSchedule.defaultEnabled()
            val existing = favorite(index = 1).copy(schedule = initialSchedule)
            val repository =
                FakeWolStorageRepository(
                    initialSnapshot = AppSnapshot(favorites = listOf(existing), selectedFavoriteId = existing.id),
                )
            val scheduler = FakeFavoriteScheduleScheduler()
            val useCase =
                UpdateFavoriteUseCase(
                    storageRepository = repository,
                    validator = validator,
                    scheduleValidator = scheduleValidator,
                    scheduleScheduler = scheduler,
                    nowEpochMillis = { 3_000L },
                )

            val preserved =
                (
                    useCase(
                        favoriteId = existing.id,
                        input = WolTargetInput(macAddress = existing.target.macAddress, alias = "Renamed PC"),
                    ) as SaveFavoriteResult.Saved
                ).favorite
            assertEquals(initialSchedule, preserved.schedule)
            assertTrue(scheduler.events.isEmpty())

            val enabled =
                (
                    useCase(
                        favoriteId = existing.id,
                        input = WolTargetInput(macAddress = existing.target.macAddress, alias = "PC"),
                        scheduleUpdate =
                            FavoriteScheduleUpdate.Overwrite(
                                FavoriteScheduleInput(
                                    enabled = true,
                                    hour = 7,
                                    minute = 45,
                                    daysOfWeek = setOf(DayOfWeek.MONDAY),
                                ),
                            ),
                    ) as SaveFavoriteResult.Saved
                ).favorite
            assertEquals(listOf(enabled), scheduler.scheduledFavorites)

            val disabled =
                (
                    useCase(
                        favoriteId = existing.id,
                        input = WolTargetInput(macAddress = existing.target.macAddress, alias = "PC"),
                        scheduleUpdate =
                            FavoriteScheduleUpdate.Overwrite(
                                FavoriteScheduleInput(
                                    enabled = false,
                                    hour = 7,
                                    minute = 45,
                                    daysOfWeek = setOf(DayOfWeek.MONDAY),
                                ),
                            ),
                    ) as SaveFavoriteResult.Saved
                ).favorite
            assertEquals(
                FavoriteSchedule(enabled = false, hour = 7, minute = 45, daysOfWeek = setOf(DayOfWeek.MONDAY)),
                disabled.schedule,
            )
            assertEquals(listOf(existing.id), scheduler.cancelledFavoriteIds)

            val cleared =
                (
                    useCase(
                        favoriteId = existing.id,
                        input = WolTargetInput(macAddress = existing.target.macAddress, alias = "PC"),
                        scheduleUpdate = FavoriteScheduleUpdate.Overwrite(null),
                    ) as SaveFavoriteResult.Saved
                ).favorite
            assertNull(cleared.schedule)
            assertEquals(listOf(existing.id, existing.id), scheduler.cancelledFavoriteIds)

            scheduler.canScheduleExactAlarmsValue = false
            val deniedResult =
                useCase(
                    favoriteId = existing.id,
                    input = WolTargetInput(macAddress = existing.target.macAddress, alias = "PC"),
                    scheduleUpdate =
                        FavoriteScheduleUpdate.Overwrite(
                            FavoriteScheduleInput(
                                enabled = true,
                                hour = 8,
                                minute = 0,
                                daysOfWeek = setOf(DayOfWeek.TUESDAY),
                            ),
                        ),
                )
            assertEquals(SaveFavoriteResult.ExactAlarmPermissionRequired, deniedResult)
            assertNull(
                repository.currentPersistentSnapshot.favorites
                    .first()
                    .schedule,
            )
        }

    @Test
    fun `deleteFavorite cancels alarm only on success`() =
        runTest {
            val existing = favorite(index = 1).copy(schedule = FavoriteSchedule.defaultEnabled())
            val repository =
                FakeWolStorageRepository(
                    initialSnapshot = AppSnapshot(favorites = listOf(existing), selectedFavoriteId = existing.id),
                )
            val scheduler = FakeFavoriteScheduleScheduler()
            val useCase = DeleteFavoriteUseCase(repository, scheduler)

            useCase("missing-id")
            assertTrue(scheduler.cancelledFavoriteIds.isEmpty())

            useCase(existing.id)
            assertEquals(listOf(existing.id), scheduler.cancelledFavoriteIds)
        }

    @Test
    fun `restoreFavorite reschedules only when restored schedule is enabled and permitted`() =
        runTest {
            val enabledFav = favorite(index = 1).copy(schedule = FavoriteSchedule.defaultEnabled())
            val disabledFav =
                favorite(index = 2).copy(
                    schedule =
                        FavoriteSchedule(
                            enabled = false,
                            hour = 9,
                            minute = 0,
                            daysOfWeek = FavoriteSchedule.ALL_DAYS,
                        ),
                )
            val repository = FakeWolStorageRepository()

            val permittedScheduler = FakeFavoriteScheduleScheduler(canScheduleExactAlarmsValue = true)
            RestoreFavoriteUseCase(repository, permittedScheduler)(DeletedFavorite(enabledFav, null))
            RestoreFavoriteUseCase(repository, permittedScheduler)(DeletedFavorite(disabledFav, null))
            assertEquals(listOf(enabledFav), permittedScheduler.scheduledFavorites)

            val deniedRepo = FakeWolStorageRepository()
            val deniedScheduler = FakeFavoriteScheduleScheduler(canScheduleExactAlarmsValue = false)
            RestoreFavoriteUseCase(deniedRepo, deniedScheduler)(DeletedFavorite(enabledFav, null))
            assertTrue(deniedScheduler.scheduledFavorites.isEmpty())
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
