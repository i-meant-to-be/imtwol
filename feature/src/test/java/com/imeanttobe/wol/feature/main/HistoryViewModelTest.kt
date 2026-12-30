package com.imeanttobe.wol.feature.main

import com.imeanttobe.wol.domain.model.AppSnapshot
import com.imeanttobe.wol.domain.model.DeletedHistory
import com.imeanttobe.wol.domain.model.Favorite
import com.imeanttobe.wol.domain.model.FavoriteSortOrder
import com.imeanttobe.wol.domain.model.SendHistory
import com.imeanttobe.wol.domain.model.SnapshotMutation
import com.imeanttobe.wol.domain.model.StorageMode
import com.imeanttobe.wol.domain.model.StorageReadResult
import com.imeanttobe.wol.domain.model.StorageWriteError
import com.imeanttobe.wol.domain.model.StorageWriteResult
import com.imeanttobe.wol.domain.model.TargetHost
import com.imeanttobe.wol.domain.model.WolSendFailureReason
import com.imeanttobe.wol.domain.model.WolSendResult
import com.imeanttobe.wol.domain.model.WolTarget
import com.imeanttobe.wol.domain.repository.FavoriteScheduleScheduler
import com.imeanttobe.wol.domain.repository.WolPacketRepository
import com.imeanttobe.wol.domain.repository.WolStorageRepository
import com.imeanttobe.wol.domain.usecase.CanScheduleExactAlarmsUseCase
import com.imeanttobe.wol.domain.usecase.DeleteFavoriteUseCase
import com.imeanttobe.wol.domain.usecase.DeleteHistoryUseCase
import com.imeanttobe.wol.domain.usecase.ObserveAppSnapshotUseCase
import com.imeanttobe.wol.domain.usecase.ObserveStorageModeUseCase
import com.imeanttobe.wol.domain.usecase.PromoteHistoryToFavoriteUseCase
import com.imeanttobe.wol.domain.usecase.RestoreFavoriteUseCase
import com.imeanttobe.wol.domain.usecase.RestoreHistoryUseCase
import com.imeanttobe.wol.domain.usecase.SendWakeOnLanUseCase
import com.imeanttobe.wol.domain.usecase.SyncFavoriteSchedulesUseCase
import com.imeanttobe.wol.domain.usecase.UpdateFavoriteSortOrderUseCase
import com.imeanttobe.wol.domain.validator.WolTargetValidator
import com.imeanttobe.wol.feature.R
import com.imeanttobe.wol.feature.common.UiText
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class HistoryViewModelTest {
    private val mainDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(mainDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun observesSortedFavoritesRecentHistoriesAndSortOrder() =
        runTest(mainDispatcher) {
            val favoriteA =
                createFavorite(
                    id = "fav-a",
                    mac = "AA:BB:CC:DD:EE:01",
                    alias = "Workstation",
                    lastUsed = 100L,
                )
            val favoriteB =
                createFavorite(
                    id = "fav-b",
                    mac = "AA:BB:CC:DD:EE:02",
                    alias = "NAS",
                    lastUsed = 500L,
                )
            val historyOld =
                createHistory(
                    id = "hist-1",
                    mac = "AA:BB:CC:DD:EE:01",
                    alias = "Workstation",
                    sentAt = 1_000L,
                )
            val historyNew =
                createHistory(
                    id = "hist-2",
                    mac = "11:22:33:44:55:66",
                    alias = "Server",
                    sentAt = 3_000L,
                )

            val storageRepository =
                FakeWolStorageRepository(
                    initialSnapshot =
                        AppSnapshot(
                            favorites = listOf(favoriteA, favoriteB),
                            histories = listOf(historyOld, historyNew),
                            favoriteSortOrder = FavoriteSortOrder.RECENTLY_USED,
                        ),
                )
            val viewModel = createViewModel(storageRepository)

            advanceUntilIdle()

            val state = viewModel.uiState.value
            assertEquals(HistorySegment.FAVORITES, state.selectedSegment)
            assertEquals(listOf("fav-b", "fav-a"), state.favorites.map { it.id })
            assertEquals(setOf(favoriteA.target, favoriteB.target), state.favoriteTargets)
            assertEquals(listOf("hist-2", "hist-1"), state.histories.map { it.id })
            assertEquals(FavoriteSortOrder.RECENTLY_USED, state.favoriteSortOrder)
            assertFalse(state.isTemporaryMode)
        }

    @Test
    fun selectingSortOrderPersistsAndReordersFavorites() =
        runTest(mainDispatcher) {
            val zeta = createFavorite(id = "fav-z", mac = "AA:BB:CC:DD:EE:01", alias = "Zeta", lastUsed = 500L)
            val alpha = createFavorite(id = "fav-a", mac = "AA:BB:CC:DD:EE:02", alias = "Alpha", lastUsed = 100L)
            val storageRepository =
                FakeWolStorageRepository(
                    initialSnapshot =
                        AppSnapshot(
                            favorites = listOf(zeta, alpha),
                            favoriteSortOrder = FavoriteSortOrder.RECENTLY_USED,
                        ),
                )
            val viewModel = createViewModel(storageRepository)

            advanceUntilIdle()
            assertEquals(
                listOf("fav-z", "fav-a"),
                viewModel.uiState.value.favorites
                    .map { it.id },
            )

            viewModel.onIntent(HistoryIntent.SelectSortOrder(FavoriteSortOrder.ALIAS))
            advanceUntilIdle()

            assertEquals(FavoriteSortOrder.ALIAS, viewModel.uiState.value.favoriteSortOrder)
            assertEquals(
                listOf("fav-a", "fav-z"),
                viewModel.uiState.value.favorites
                    .map { it.id },
            )
        }

    @Test
    fun oneTapSendFavoriteAndHistoryHandlesSuccessFailureAndGuardsDoubleTap() =
        runTest(mainDispatcher) {
            val favorite = createFavorite(id = "fav-1", mac = "AA:BB:CC:DD:EE:01", alias = "Desktop")
            val history = createHistory(id = "hist-1", mac = "11:22:33:44:55:66", alias = "Lab", sentAt = 2_000L)
            val storageRepository =
                FakeWolStorageRepository(
                    initialSnapshot =
                        AppSnapshot(
                            favorites = listOf(favorite),
                            histories = listOf(history),
                        ),
                )
            val gate = CompletableDeferred<WolSendResult>()
            val packetRepository = FakeWolPacketRepository { gate.await() }
            val viewModel = createViewModel(storageRepository, packetRepository)
            val effects = mutableListOf<HistoryEffect>()
            val effectJob =
                backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
                    viewModel.effect.collect(effects::add)
                }

            advanceUntilIdle()

            viewModel.onIntent(HistoryIntent.ClickSendFavorite(favorite.id))
            viewModel.onIntent(HistoryIntent.ClickSendHistory(history.id))
            assertEquals(favoriteSendingKey(favorite.id), viewModel.uiState.value.sendingItemKey)
            assertTrue(viewModel.uiState.value.isSending)

            runCurrent()
            assertEquals(1, packetRepository.sentTargets.size)

            gate.complete(WolSendResult.Success)
            advanceUntilIdle()

            assertNull(viewModel.uiState.value.sendingItemKey)
            assertEquals(
                listOf(
                    HistoryEffect.ShowSnackbar(
                        UiText.StringResource(R.string.wol_send_success),
                    ),
                ),
                effects,
            )

            val failingPacketRepository =
                FakeWolPacketRepository {
                    WolSendResult.Failure(WolSendFailureReason.NoNetwork)
                }
            val failingViewModel = createViewModel(storageRepository, failingPacketRepository)
            val failureEffects = mutableListOf<HistoryEffect>()
            val failureJob =
                backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
                    failingViewModel.effect.collect(failureEffects::add)
                }
            advanceUntilIdle()

            failingViewModel.onIntent(HistoryIntent.ClickSendHistory(history.id))
            advanceUntilIdle()

            assertEquals(
                listOf(
                    HistoryEffect.ShowSnackbar(UiText.StringResource(R.string.error_send_no_network)),
                ),
                failureEffects,
            )

            effectJob.cancel()
            failureJob.cancel()
        }

    @Test
    fun oneTapSendHandlesLocalNetworkPermissionGrantRetryAndDenyOpenSettingsSnackbar() =
        runTest(mainDispatcher) {
            val favorite = createFavorite(id = "fav-1", mac = "AA:BB:CC:DD:EE:01", alias = "Desktop")
            val history = createHistory(id = "hist-1", mac = "11:22:33:44:55:66", alias = "Lab", sentAt = 2_000L)
            val storageRepository =
                FakeWolStorageRepository(
                    initialSnapshot =
                        AppSnapshot(
                            favorites = listOf(favorite),
                            histories = listOf(history),
                        ),
                )
            var shouldFailPermission = true
            val packetRepository =
                FakeWolPacketRepository {
                    if (shouldFailPermission) {
                        WolSendResult.Failure(WolSendFailureReason.LocalNetworkPermissionRequired)
                    } else {
                        WolSendResult.Success
                    }
                }
            val viewModel = createViewModel(storageRepository, packetRepository)
            val effects = mutableListOf<HistoryEffect>()
            val effectJob =
                backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
                    viewModel.effect.collect(effects::add)
                }

            advanceUntilIdle()

            // Favorite send: permission requested -> granted -> retried once and succeeds.
            viewModel.onIntent(HistoryIntent.ClickSendFavorite(favorite.id))
            advanceUntilIdle()
            assertEquals(listOf(HistoryEffect.RequestLocalNetworkPermission), effects)

            shouldFailPermission = false
            viewModel.onIntent(HistoryIntent.OnLocalNetworkPermissionResult(granted = true))
            advanceUntilIdle()
            assertEquals(
                listOf(
                    HistoryEffect.RequestLocalNetworkPermission,
                    HistoryEffect.ShowSnackbar(UiText.StringResource(R.string.wol_send_success)),
                ),
                effects,
            )

            // History send: permission denied -> shows Open settings snackbar.
            effects.clear()
            shouldFailPermission = true
            viewModel.onIntent(HistoryIntent.ClickSendHistory(history.id))
            advanceUntilIdle()
            viewModel.onIntent(HistoryIntent.OnLocalNetworkPermissionResult(granted = false))
            advanceUntilIdle()

            val expectedSettingsSnackbar =
                HistoryEffect.ShowSnackbar(
                    message = UiText.StringResource(R.string.error_send_local_network_permission_required),
                    actionLabel = UiText.StringResource(R.string.action_open_settings),
                    openAppSettingsOnAction = true,
                )
            assertEquals(
                listOf(
                    HistoryEffect.RequestLocalNetworkPermission,
                    expectedSettingsSnackbar,
                ),
                effects,
            )

            // If retry after granted still reports missing permission, emit settings snackbar without looping.
            effects.clear()
            viewModel.onIntent(HistoryIntent.ClickSendHistory(history.id))
            advanceUntilIdle()
            viewModel.onIntent(HistoryIntent.OnLocalNetworkPermissionResult(granted = true))
            advanceUntilIdle()

            assertEquals(
                listOf(
                    HistoryEffect.RequestLocalNetworkPermission,
                    expectedSettingsSnackbar,
                ),
                effects,
            )

            effectJob.cancel()
        }

    @Test
    fun pendingPermissionInHistoryIgnoresSecondItemTapUntilResolved() =
        runTest(mainDispatcher) {
            val favorite = createFavorite(id = "fav-1", mac = "AA:BB:CC:DD:EE:01", alias = "Desktop")
            val history = createHistory(id = "hist-1", mac = "11:22:33:44:55:66", alias = "Lab", sentAt = 2_000L)
            val storageRepository =
                FakeWolStorageRepository(
                    initialSnapshot =
                        AppSnapshot(
                            favorites = listOf(favorite),
                            histories = listOf(history),
                        ),
                )
            var shouldFailPermission = true
            val packetRepository =
                FakeWolPacketRepository {
                    if (shouldFailPermission) {
                        WolSendResult.Failure(WolSendFailureReason.LocalNetworkPermissionRequired)
                    } else {
                        WolSendResult.Success
                    }
                }
            val viewModel = createViewModel(storageRepository, packetRepository)
            val effects = mutableListOf<HistoryEffect>()
            val effectJob =
                backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
                    viewModel.effect.collect(effects::add)
                }

            advanceUntilIdle()

            viewModel.onIntent(HistoryIntent.ClickSendFavorite(favorite.id))
            advanceUntilIdle()
            viewModel.onIntent(HistoryIntent.ClickSendHistory(history.id))
            advanceUntilIdle()

            assertEquals(1, packetRepository.sentTargets.size)
            assertEquals(listOf(HistoryEffect.RequestLocalNetworkPermission), effects)

            shouldFailPermission = false
            viewModel.onIntent(HistoryIntent.OnLocalNetworkPermissionResult(granted = true))
            advanceUntilIdle()

            assertEquals(2, packetRepository.sentTargets.size)
            assertEquals(favorite.target, packetRepository.sentTargets[0])
            assertEquals(favorite.target, packetRepository.sentTargets[1])

            effectJob.cancel()
        }

    @Test
    fun cancellationDuringSendResetsSendingState() =
        runTest(mainDispatcher) {
            val favorite = createFavorite(id = "fav-1", mac = "AA:BB:CC:DD:EE:01", alias = "Desktop")
            val storageRepository =
                FakeWolStorageRepository(
                    initialSnapshot = AppSnapshot(favorites = listOf(favorite)),
                )
            val packetRepository =
                FakeWolPacketRepository {
                    throw CancellationException("Cancelled in test")
                }
            val viewModel = createViewModel(storageRepository, packetRepository)

            advanceUntilIdle()

            viewModel.onIntent(HistoryIntent.ClickSendFavorite(favorite.id))
            advanceUntilIdle()

            assertNull(viewModel.uiState.value.sendingItemKey)
            assertFalse(viewModel.uiState.value.isSending)
        }

    @Test
    fun deleteFavoriteAndUndoRestoresOriginalMetadataAndSelection() =
        runTest(mainDispatcher) {
            val original =
                Favorite(
                    id = "fav-original",
                    target =
                        WolTarget(
                            macAddress = "AA:BB:CC:DD:EE:01",
                            host = TargetHost.Domain("home.example.com"),
                            port = 7,
                        ),
                    alias = "Home desktop",
                    createdAtEpochMillis = 1_000L,
                    updatedAtEpochMillis = 2_000L,
                    lastUsedAtEpochMillis = 3_000L,
                )
            val other = createFavorite(id = "fav-other", mac = "AA:BB:CC:DD:EE:02", alias = "NAS", lastUsed = 1_500L)
            val storageRepository =
                FakeWolStorageRepository(
                    initialSnapshot =
                        AppSnapshot(
                            favorites = listOf(original, other),
                            selectedFavoriteId = original.id,
                        ),
                )
            val viewModel = createViewModel(storageRepository)
            val effects = mutableListOf<HistoryEffect>()
            val effectJob =
                backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
                    viewModel.effect.collect(effects::add)
                }

            advanceUntilIdle()

            viewModel.onIntent(HistoryIntent.ClickDeleteFavorite(original.id))
            advanceUntilIdle()

            assertEquals(
                listOf("fav-other"),
                viewModel.uiState.value.favorites
                    .map { it.id },
            )
            assertEquals("fav-other", storageRepository.currentSnapshot.selectedFavoriteId)

            val undoEffect = effects.single() as HistoryEffect.ShowSnackbar
            assertEquals(
                UiText.StringResource(R.string.favorite_deleted_message, "Home desktop"),
                undoEffect.message,
            )
            assertEquals(UiText.StringResource(R.string.action_undo), undoEffect.actionLabel)

            viewModel.onIntent(HistoryIntent.PerformUndo(undoEffect.undoAction!!))
            advanceUntilIdle()

            val restored = storageRepository.currentSnapshot.favorites.first { it.id == original.id }
            assertEquals(original, restored)
            assertEquals(original.id, storageRepository.currentSnapshot.selectedFavoriteId)

            effectJob.cancel()
        }

    @Test
    fun promoteHistoryToFavoriteAddsFavoriteAndSurfacesLimitError() =
        runTest(mainDispatcher) {
            val history = createHistory(id = "hist-1", mac = "11:22:33:44:55:66", alias = "Test PC", sentAt = 5_000L)
            val storageRepository =
                FakeWolStorageRepository(
                    initialSnapshot = AppSnapshot(histories = listOf(history)),
                )
            val viewModel = createViewModel(storageRepository)
            val effects = mutableListOf<HistoryEffect>()
            val effectJob =
                backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
                    viewModel.effect.collect(effects::add)
                }

            advanceUntilIdle()

            viewModel.onIntent(HistoryIntent.ClickPromoteHistory(history.id))
            advanceUntilIdle()

            assertTrue(history.target in viewModel.uiState.value.favoriteTargets)
            assertEquals(
                listOf(
                    HistoryEffect.ShowSnackbar(
                        UiText.StringResource(R.string.history_promoted_to_favorite, "Test PC"),
                    ),
                ),
                effects,
            )

            val fullFavorites =
                (1..AppSnapshot.MAX_FAVORITES).map { index ->
                    val suffix = index.toString(16).padStart(2, '0').uppercase()
                    createFavorite(id = "fav-$index", mac = "AA:BB:CC:DD:EE:$suffix", alias = "PC $index")
                }
            val fullStorage =
                FakeWolStorageRepository(
                    initialSnapshot =
                        AppSnapshot(
                            favorites = fullFavorites,
                            histories = listOf(history),
                        ),
                )
            val fullViewModel = createViewModel(fullStorage)
            val fullEffects = mutableListOf<HistoryEffect>()
            val fullJob =
                backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
                    fullViewModel.effect.collect(fullEffects::add)
                }

            advanceUntilIdle()
            fullViewModel.onIntent(HistoryIntent.ClickPromoteHistory(history.id))
            advanceUntilIdle()

            assertEquals(
                listOf(
                    HistoryEffect.ShowSnackbar(
                        UiText.StringResource(R.string.error_favorite_limit_exceeded, AppSnapshot.MAX_FAVORITES),
                    ),
                ),
                fullEffects,
            )

            effectJob.cancel()
            fullJob.cancel()
        }

    @Test
    fun deleteHistoryAndUndoRestoresOriginalHistoryEntry() =
        runTest(mainDispatcher) {
            val history = createHistory(id = "hist-1", mac = "11:22:33:44:55:66", alias = "Lab PC", sentAt = 9_000L)
            val storageRepository =
                FakeWolStorageRepository(
                    initialSnapshot = AppSnapshot(histories = listOf(history)),
                )
            val viewModel = createViewModel(storageRepository)
            val effects = mutableListOf<HistoryEffect>()
            val effectJob =
                backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
                    viewModel.effect.collect(effects::add)
                }

            advanceUntilIdle()

            viewModel.onIntent(HistoryIntent.ClickDeleteHistory(history.id))
            advanceUntilIdle()
            assertTrue(
                viewModel.uiState.value.histories
                    .isEmpty(),
            )

            val undoEffect = effects.single() as HistoryEffect.ShowSnackbar
            assertEquals(
                UiText.StringResource(R.string.history_deleted_message, "Lab PC"),
                undoEffect.message,
            )
            assertEquals(UiText.StringResource(R.string.action_undo), undoEffect.actionLabel)

            viewModel.onIntent(HistoryIntent.PerformUndo(undoEffect.undoAction!!))
            advanceUntilIdle()

            assertEquals(listOf(history), viewModel.uiState.value.histories)
            effectJob.cancel()
        }

    @Test
    fun temporaryModeHidesSavedDataAndBlocksMutations() =
        runTest(mainDispatcher) {
            val favorite = createFavorite(id = "fav-1", mac = "AA:BB:CC:DD:EE:01", alias = "Desktop")
            val history = createHistory(id = "hist-1", mac = "11:22:33:44:55:66", alias = "Lab", sentAt = 1_000L)
            val storageRepository =
                FakeWolStorageRepository(
                    initialSnapshot =
                        AppSnapshot(
                            favorites = listOf(favorite),
                            histories = listOf(history),
                        ),
                    initialMode = StorageMode.TEMPORARY,
                )
            val viewModel = createViewModel(storageRepository)
            val effects = mutableListOf<HistoryEffect>()
            val effectJob =
                backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
                    viewModel.effect.collect(effects::add)
                }

            advanceUntilIdle()

            assertTrue(viewModel.uiState.value.isTemporaryMode)
            assertFalse(viewModel.uiState.value.canModifyStorage)
            assertTrue(
                viewModel.uiState.value.favorites
                    .isEmpty(),
            )
            assertTrue(
                viewModel.uiState.value.histories
                    .isEmpty(),
            )

            viewModel.onIntent(HistoryIntent.ClickAddFavorite)
            viewModel.onIntent(HistoryIntent.ClickEditFavorite("fav-1"))
            viewModel.onIntent(HistoryIntent.SelectSortOrder(FavoriteSortOrder.ALIAS))
            viewModel.onIntent(HistoryIntent.ClickDeleteFavorite("fav-1"))
            viewModel.onIntent(HistoryIntent.ClickPromoteHistory("hist-1"))
            viewModel.onIntent(HistoryIntent.ClickDeleteHistory("hist-1"))
            viewModel.onIntent(HistoryIntent.PerformUndo(HistoryUndoAction.RestoreHistory(DeletedHistory(history))))
            advanceUntilIdle()

            assertEquals(0, storageRepository.updateCount)
            assertEquals(7, effects.size)
            effects.forEach { effect ->
                assertEquals(
                    HistoryEffect.ShowSnackbar(UiText.StringResource(R.string.error_blocked_in_temporary_mode)),
                    effect,
                )
            }

            effectJob.cancel()
        }

    @Test
    fun promoteHistoryAndDeleteFavoriteGuardDoubleTap() =
        runTest(mainDispatcher) {
            val gate = CompletableDeferred<Unit>()
            val favorite = createFavorite(id = "fav-1", mac = "AA:BB:CC:DD:EE:01", alias = "Desktop")
            val history = createHistory(id = "hist-1", mac = "11:22:33:44:55:66", alias = "Lab", sentAt = 2_000L)
            val storageRepository =
                FakeWolStorageRepository(
                    initialSnapshot =
                        AppSnapshot(
                            favorites = listOf(favorite),
                            histories = listOf(history),
                        ),
                    beforeUpdate = { gate.await() },
                )
            val viewModel = createViewModel(storageRepository)
            val effects = mutableListOf<HistoryEffect>()
            val effectJob =
                backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
                    viewModel.effect.collect(effects::add)
                }

            advanceUntilIdle()

            viewModel.onIntent(HistoryIntent.ClickPromoteHistory(history.id))
            viewModel.onIntent(HistoryIntent.ClickPromoteHistory(history.id))
            viewModel.onIntent(HistoryIntent.ClickDeleteFavorite(favorite.id))
            viewModel.onIntent(HistoryIntent.ClickDeleteFavorite(favorite.id))
            assertTrue(viewModel.uiState.value.isMutatingHistory(history.id))
            assertTrue(viewModel.uiState.value.isMutatingFavorite(favorite.id))

            runCurrent()
            assertEquals(2, storageRepository.updateCount)

            gate.complete(Unit)
            advanceUntilIdle()

            assertFalse(viewModel.uiState.value.isMutatingHistory(history.id))
            assertFalse(viewModel.uiState.value.isMutatingFavorite(favorite.id))
            assertEquals(2, effects.size)

            effectJob.cancel()
        }

    @Test
    fun navigationEffectsEmitForAddAndEditFavoriteInPersistentMode() =
        runTest(mainDispatcher) {
            val storageRepository = FakeWolStorageRepository()
            val viewModel = createViewModel(storageRepository)
            val effects = mutableListOf<HistoryEffect>()
            val effectJob =
                backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
                    viewModel.effect.collect(effects::add)
                }

            advanceUntilIdle()

            viewModel.onIntent(HistoryIntent.ClickAddFavorite)
            viewModel.onIntent(HistoryIntent.ClickEditFavorite("fav-42"))
            advanceUntilIdle()

            assertEquals(
                listOf(
                    HistoryEffect.NavigateToFavoriteAdd(null),
                    HistoryEffect.NavigateToFavoriteAdd("fav-42"),
                ),
                effects,
            )
            effectJob.cancel()
        }

    @Test
    fun refreshExactAlarmPermissionUpdatesStateAndResyncsOnlyInPersistentMode() =
        runTest(mainDispatcher) {
            val storageRepository = FakeWolStorageRepository()
            val scheduler = FakeFavoriteScheduleScheduler(exactAlarmsAllowed = true)
            val viewModel = createViewModel(storageRepository = storageRepository, scheduler = scheduler)
            advanceUntilIdle()

            assertTrue(viewModel.uiState.value.canScheduleExactAlarms)

            scheduler.exactAlarmsAllowed = false
            viewModel.onIntent(HistoryIntent.RefreshExactAlarmPermission)
            advanceUntilIdle()
            assertFalse(viewModel.uiState.value.canScheduleExactAlarms)
            assertEquals(0, scheduler.syncAllCount)

            scheduler.exactAlarmsAllowed = true
            viewModel.onIntent(HistoryIntent.RefreshExactAlarmPermission)
            advanceUntilIdle()
            assertTrue(viewModel.uiState.value.canScheduleExactAlarms)
            assertEquals(1, scheduler.syncAllCount)

            val tempStorage = FakeWolStorageRepository(initialMode = StorageMode.TEMPORARY)
            val tempScheduler = FakeFavoriteScheduleScheduler(exactAlarmsAllowed = false)
            val tempViewModel = createViewModel(storageRepository = tempStorage, scheduler = tempScheduler)
            advanceUntilIdle()
            assertFalse(tempViewModel.uiState.value.canScheduleExactAlarms)

            tempScheduler.exactAlarmsAllowed = true
            tempViewModel.onIntent(HistoryIntent.RefreshExactAlarmPermission)
            advanceUntilIdle()
            assertTrue(tempViewModel.uiState.value.canScheduleExactAlarms)
            assertEquals(0, tempScheduler.syncAllCount)
        }

    private fun createViewModel(
        storageRepository: FakeWolStorageRepository,
        packetRepository: FakeWolPacketRepository = FakeWolPacketRepository(),
        scheduler: FakeFavoriteScheduleScheduler = FakeFavoriteScheduleScheduler(),
    ): HistoryViewModel =
        HistoryViewModel(
            observeAppSnapshotUseCase = ObserveAppSnapshotUseCase(storageRepository),
            observeStorageModeUseCase = ObserveStorageModeUseCase(storageRepository),
            sendWakeOnLanUseCase =
                SendWakeOnLanUseCase(
                    packetRepository = packetRepository,
                    storageRepository = storageRepository,
                    validator = WolTargetValidator(),
                ),
            updateFavoriteSortOrderUseCase = UpdateFavoriteSortOrderUseCase(storageRepository),
            deleteFavoriteUseCase = DeleteFavoriteUseCase(storageRepository, scheduler),
            restoreFavoriteUseCase = RestoreFavoriteUseCase(storageRepository, scheduler),
            promoteHistoryToFavoriteUseCase = PromoteHistoryToFavoriteUseCase(storageRepository),
            deleteHistoryUseCase = DeleteHistoryUseCase(storageRepository),
            restoreHistoryUseCase = RestoreHistoryUseCase(storageRepository),
            canScheduleExactAlarmsUseCase = CanScheduleExactAlarmsUseCase(scheduler),
            syncFavoriteSchedulesUseCase =
                SyncFavoriteSchedulesUseCase(
                    storageRepository = storageRepository,
                    scheduleScheduler = scheduler,
                ),
        )

    private class FakeFavoriteScheduleScheduler(
        var exactAlarmsAllowed: Boolean = true,
    ) : FavoriteScheduleScheduler {
        var syncAllCount: Int = 0
            private set

        override fun canScheduleExactAlarms(): Boolean = exactAlarmsAllowed

        override suspend fun schedule(favorite: Favorite) = Unit

        override suspend fun cancel(favoriteId: String) = Unit

        override suspend fun syncAll(favorites: List<Favorite>) {
            syncAllCount += 1
        }

        override suspend fun cancelAll() = Unit
    }

    private fun createFavorite(
        id: String,
        mac: String,
        alias: String,
        lastUsed: Long? = null,
    ): Favorite =
        Favorite(
            id = id,
            target =
                WolTarget(
                    macAddress = mac,
                    host = TargetHost.Broadcast,
                    port = 9,
                ),
            alias = alias,
            createdAtEpochMillis = 1_000L,
            updatedAtEpochMillis = 1_000L,
            lastUsedAtEpochMillis = lastUsed,
        )

    private fun createHistory(
        id: String,
        mac: String,
        alias: String,
        sentAt: Long,
    ): SendHistory =
        SendHistory(
            id = id,
            target =
                WolTarget(
                    macAddress = mac,
                    host = TargetHost.Broadcast,
                    port = 9,
                ),
            alias = alias,
            sentAtEpochMillis = sentAt,
        )

    private class FakeWolPacketRepository(
        private val sendHandler: suspend (WolTarget) -> WolSendResult = { WolSendResult.Success },
    ) : WolPacketRepository {
        val sentTargets = mutableListOf<WolTarget>()

        override suspend fun sendMagicPacket(target: WolTarget): WolSendResult {
            sentTargets.add(target)
            return sendHandler(target)
        }
    }

    private class FakeWolStorageRepository(
        initialSnapshot: AppSnapshot = AppSnapshot(),
        initialMode: StorageMode = StorageMode.PERSISTENT,
        private val beforeUpdate: (suspend () -> Unit)? = null,
    ) : WolStorageRepository {
        private val _appSnapshot = MutableStateFlow(initialSnapshot)
        private val _storageMode = MutableStateFlow(initialMode)

        override val appSnapshot: Flow<AppSnapshot> = _appSnapshot.asStateFlow()
        override val storageMode: StateFlow<StorageMode> = _storageMode.asStateFlow()

        val currentSnapshot: AppSnapshot
            get() = _appSnapshot.value

        var updateCount: Int = 0
            private set

        override suspend fun readSnapshot(): StorageReadResult = StorageReadResult.Success(_appSnapshot.value)

        override suspend fun resetStorage(): StorageWriteResult<AppSnapshot> {
            val empty = AppSnapshot()
            _appSnapshot.value = empty
            _storageMode.value = StorageMode.PERSISTENT
            return StorageWriteResult.Success(empty)
        }

        override suspend fun enterTemporaryMode(): AppSnapshot {
            val empty = AppSnapshot()
            _appSnapshot.value = empty
            _storageMode.value = StorageMode.TEMPORARY
            return empty
        }

        override suspend fun <T> updateSnapshot(
            transform: (AppSnapshot) -> SnapshotMutation<T>,
        ): StorageWriteResult<T> {
            updateCount += 1
            beforeUpdate?.invoke()
            if (_storageMode.value == StorageMode.TEMPORARY) {
                return StorageWriteResult.Failure(StorageWriteError.BlockedInTemporaryMode)
            }
            return when (val mutation = transform(_appSnapshot.value)) {
                is SnapshotMutation.Commit -> {
                    _appSnapshot.value = mutation.newSnapshot
                    StorageWriteResult.Success(mutation.result)
                }

                is SnapshotMutation.Abort -> {
                    StorageWriteResult.Failure(mutation.error)
                }
            }
        }
    }
}
