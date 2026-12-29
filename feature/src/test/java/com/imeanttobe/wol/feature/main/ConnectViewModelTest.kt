package com.imeanttobe.wol.feature.main

import com.imeanttobe.wol.domain.model.AppSnapshot
import com.imeanttobe.wol.domain.model.Favorite
import com.imeanttobe.wol.domain.model.HostValidationError
import com.imeanttobe.wol.domain.model.MacValidationError
import com.imeanttobe.wol.domain.model.PortValidationError
import com.imeanttobe.wol.domain.model.SnapshotMutation
import com.imeanttobe.wol.domain.model.StorageMode
import com.imeanttobe.wol.domain.model.StorageReadResult
import com.imeanttobe.wol.domain.model.StorageWriteError
import com.imeanttobe.wol.domain.model.StorageWriteResult
import com.imeanttobe.wol.domain.model.TargetHost
import com.imeanttobe.wol.domain.model.WolSendFailureReason
import com.imeanttobe.wol.domain.model.WolSendResult
import com.imeanttobe.wol.domain.model.WolTarget
import com.imeanttobe.wol.domain.repository.WolPacketRepository
import com.imeanttobe.wol.domain.repository.WolStorageRepository
import com.imeanttobe.wol.domain.usecase.ObserveAppSnapshotUseCase
import com.imeanttobe.wol.domain.usecase.ObserveStorageModeUseCase
import com.imeanttobe.wol.domain.usecase.SelectFavoriteUseCase
import com.imeanttobe.wol.domain.usecase.SendWakeOnLanUseCase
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
class ConnectViewModelTest {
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
    fun initialStateEntersDirectInputWhenNoFavoritesExist() =
        runTest(mainDispatcher) {
            val storageRepository = FakeWolStorageRepository(initialSnapshot = AppSnapshot())
            val viewModel = createViewModel(storageRepository)

            advanceUntilIdle()

            val state = viewModel.uiState.value
            assertEquals(ConnectInputMode.DIRECT_INPUT, state.mode)
            assertTrue(state.favorites.isEmpty())
            assertNull(state.selectedFavoriteId)
            assertFalse(state.isTemporaryMode)
        }

    @Test
    fun initialStateSelectsSavedFavoriteOrFallsBackToFirstSortedFavorite() =
        runTest(mainDispatcher) {
            val first = createFavorite(id = "fav-1", mac = "AA:BB:CC:DD:EE:01", alias = "Workstation", lastUsed = 200L)
            val second = createFavorite(id = "fav-2", mac = "AA:BB:CC:DD:EE:02", alias = "NAS", lastUsed = 100L)
            val storageRepository =
                FakeWolStorageRepository(
                    initialSnapshot =
                        AppSnapshot(
                            favorites = listOf(first, second),
                            selectedFavoriteId = "fav-2",
                        ),
                )
            val viewModel = createViewModel(storageRepository)

            advanceUntilIdle()

            assertEquals(ConnectInputMode.FAVORITE, viewModel.uiState.value.mode)
            assertEquals("fav-2", viewModel.uiState.value.selectedFavoriteId)
            assertEquals(second, viewModel.uiState.value.selectedFavorite)

            storageRepository.emitSnapshot(
                AppSnapshot(
                    favorites = listOf(first, second),
                    selectedFavoriteId = "missing-id",
                ),
            )
            advanceUntilIdle()

            assertEquals("fav-1", viewModel.uiState.value.selectedFavoriteId)
            assertEquals(first, viewModel.uiState.value.selectedFavorite)
        }

    @Test
    fun selectingFavoritePersistsSelectionAndDirectInputStaysOnSnapshotRefresh() =
        runTest(mainDispatcher) {
            val first = createFavorite(id = "fav-1", mac = "AA:BB:CC:DD:EE:01", alias = "Desktop", lastUsed = 200L)
            val second = createFavorite(id = "fav-2", mac = "AA:BB:CC:DD:EE:02", alias = "Server", lastUsed = 100L)
            val storageRepository =
                FakeWolStorageRepository(
                    initialSnapshot =
                        AppSnapshot(
                            favorites = listOf(first, second),
                            selectedFavoriteId = "fav-1",
                        ),
                )
            val viewModel = createViewModel(storageRepository)

            advanceUntilIdle()

            viewModel.onIntent(ConnectIntent.SelectFavorite("fav-2"))
            advanceUntilIdle()

            assertEquals(ConnectInputMode.FAVORITE, viewModel.uiState.value.mode)
            assertEquals("fav-2", viewModel.uiState.value.selectedFavoriteId)
            assertEquals("fav-2", storageRepository.currentSnapshot.selectedFavoriteId)

            viewModel.onIntent(ConnectIntent.SelectDirectInput)
            storageRepository.emitSnapshot(
                storageRepository.currentSnapshot.copy(
                    favorites = listOf(first, second.copy(alias = "Updated Server")),
                ),
            )
            advanceUntilIdle()

            assertEquals(ConnectInputMode.DIRECT_INPUT, viewModel.uiState.value.mode)
            assertEquals(
                "Updated Server",
                viewModel.uiState.value.selectedFavorite
                    ?.alias,
            )
        }

    @Test
    fun favoriteModificationDeletionAndFirstStandaloneAddSyncImmediately() =
        runTest(mainDispatcher) {
            val first = createFavorite(id = "fav-1", mac = "AA:BB:CC:DD:EE:01", alias = "Desktop", lastUsed = 200L)
            val second = createFavorite(id = "fav-2", mac = "AA:BB:CC:DD:EE:02", alias = "Server", lastUsed = 100L)
            val storageRepository =
                FakeWolStorageRepository(
                    initialSnapshot =
                        AppSnapshot(
                            favorites = listOf(first, second),
                            selectedFavoriteId = "fav-1",
                        ),
                )
            val viewModel = createViewModel(storageRepository)
            advanceUntilIdle()

            // Modify selected favorite
            storageRepository.emitSnapshot(
                AppSnapshot(
                    favorites = listOf(first.copy(alias = "Studio PC"), second),
                    selectedFavoriteId = "fav-1",
                ),
            )
            advanceUntilIdle()
            assertEquals(
                "Studio PC",
                viewModel.uiState.value.selectedFavorite
                    ?.alias,
            )

            // Delete selected favorite -> falls back to remaining favorite
            storageRepository.emitSnapshot(
                AppSnapshot(
                    favorites = listOf(second),
                    selectedFavoriteId = "fav-2",
                ),
            )
            advanceUntilIdle()
            assertEquals(ConnectInputMode.FAVORITE, viewModel.uiState.value.mode)
            assertEquals("fav-2", viewModel.uiState.value.selectedFavoriteId)

            // Delete last favorite -> switches to direct input
            storageRepository.emitSnapshot(AppSnapshot())
            advanceUntilIdle()
            assertEquals(ConnectInputMode.DIRECT_INPUT, viewModel.uiState.value.mode)
            assertNull(viewModel.uiState.value.selectedFavoriteId)

            // First standalone favorite added from empty -> switches to favorite mode
            storageRepository.emitSnapshot(
                AppSnapshot(
                    favorites = listOf(first),
                    selectedFavoriteId = "fav-1",
                ),
            )
            advanceUntilIdle()
            assertEquals(ConnectInputMode.FAVORITE, viewModel.uiState.value.mode)
            assertEquals("fav-1", viewModel.uiState.value.selectedFavoriteId)
        }

    @Test
    fun directInputValidationErrorsShowInlineAndClearOnFieldEdit() =
        runTest(mainDispatcher) {
            val storageRepository = FakeWolStorageRepository(initialSnapshot = AppSnapshot())
            val packetRepository = FakeWolPacketRepository()
            val viewModel = createViewModel(storageRepository, packetRepository)
            val effects = mutableListOf<ConnectEffect>()
            val collectJob =
                backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
                    viewModel.effect.collect { effects.add(it) }
                }

            advanceUntilIdle()

            viewModel.onIntent(ConnectIntent.ChangeMac("invalid"))
            viewModel.onIntent(ConnectIntent.ChangeHost("bad host"))
            viewModel.onIntent(ConnectIntent.ChangePort("70000"))
            viewModel.onIntent(ConnectIntent.ClickConnect)
            advanceUntilIdle()

            assertEquals(MacValidationError.INVALID_FORMAT, viewModel.uiState.value.inputErrors.macError)
            assertEquals(HostValidationError.INVALID_FORMAT, viewModel.uiState.value.inputErrors.hostError)
            assertEquals(PortValidationError.OUT_OF_RANGE, viewModel.uiState.value.inputErrors.portError)
            assertEquals(0, packetRepository.sentTargets.size)
            assertTrue(effects.isEmpty())

            viewModel.onIntent(ConnectIntent.ChangeMac("AA:BB:CC:DD:EE:FF"))
            assertNull(viewModel.uiState.value.inputErrors.macError)
            assertEquals(HostValidationError.INVALID_FORMAT, viewModel.uiState.value.inputErrors.hostError)
            assertEquals(PortValidationError.OUT_OF_RANGE, viewModel.uiState.value.inputErrors.portError)

            viewModel.onIntent(ConnectIntent.ChangeHost("192.168.0.10"))
            assertNull(viewModel.uiState.value.inputErrors.hostError)
            assertEquals(PortValidationError.OUT_OF_RANGE, viewModel.uiState.value.inputErrors.portError)

            viewModel.onIntent(ConnectIntent.ChangePort("9"))
            assertNull(viewModel.uiState.value.inputErrors.portError)

            collectJob.cancel()
        }

    @Test
    fun clickConnectPreventsDoubleTapWhileSendingInFlight() =
        runTest(mainDispatcher) {
            val favorite = createFavorite(id = "fav-1", mac = "AA:BB:CC:DD:EE:01", alias = "Desktop")
            val gate = CompletableDeferred<WolSendResult>()
            val storageRepository =
                FakeWolStorageRepository(
                    initialSnapshot =
                        AppSnapshot(
                            favorites = listOf(favorite),
                            selectedFavoriteId = favorite.id,
                        ),
                )
            val packetRepository =
                FakeWolPacketRepository(
                    sendHandler = { gate.await() },
                )
            val viewModel = createViewModel(storageRepository, packetRepository)
            val effects = mutableListOf<ConnectEffect>()
            val collectJob =
                backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
                    viewModel.effect.collect { effects.add(it) }
                }

            advanceUntilIdle()

            viewModel.onIntent(ConnectIntent.ClickConnect)
            assertTrue(viewModel.uiState.value.isSending)
            viewModel.onIntent(ConnectIntent.ClickConnect)
            runCurrent()

            assertEquals(1, packetRepository.sentTargets.size)

            gate.complete(WolSendResult.Success)
            advanceUntilIdle()

            assertFalse(viewModel.uiState.value.isSending)
            assertEquals(
                listOf(ConnectEffect.ShowSnackbar(UiText.StringResource(R.string.wol_send_success))),
                effects,
            )

            collectJob.cancel()
        }

    @Test
    fun directInputSendWithSaveToFavoriteSwitchesToFavoriteModeAndClearsForm() =
        runTest(mainDispatcher) {
            val existing = createFavorite(id = "fav-1", mac = "AA:BB:CC:DD:EE:01", alias = "Desktop")
            val storageRepository =
                FakeWolStorageRepository(
                    initialSnapshot =
                        AppSnapshot(
                            favorites = listOf(existing),
                            selectedFavoriteId = existing.id,
                        ),
                )
            val packetRepository =
                FakeWolPacketRepository(
                    sendHandler = { WolSendResult.Success },
                )
            val viewModel = createViewModel(storageRepository, packetRepository)
            val effects = mutableListOf<ConnectEffect>()
            val collectJob =
                backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
                    viewModel.effect.collect { effects.add(it) }
                }

            advanceUntilIdle()

            viewModel.onIntent(ConnectIntent.SelectDirectInput)
            viewModel.onIntent(ConnectIntent.ChangeMac("11-22-33-44-55-66"))
            viewModel.onIntent(ConnectIntent.ChangeAlias("Living Room"))
            viewModel.onIntent(ConnectIntent.ToggleSaveToFavorite(true))
            viewModel.onIntent(ConnectIntent.ClickConnect)
            advanceUntilIdle()

            val state = viewModel.uiState.value
            assertEquals(ConnectInputMode.FAVORITE, state.mode)
            assertEquals("Living Room", state.selectedFavorite?.alias)
            assertEquals("11:22:33:44:55:66", state.selectedFavorite?.target?.macAddress)
            assertEquals("", state.macInput)
            assertEquals("", state.hostInput)
            assertEquals("", state.portInput)
            assertEquals("", state.aliasInput)
            assertFalse(state.shouldSaveToFavorite)
            assertEquals(
                listOf(
                    ConnectEffect.ShowSnackbar(
                        UiText.StringResource(R.string.wol_send_success),
                    ),
                ),
                effects,
            )

            collectJob.cancel()
        }

    @Test
    fun sendWithFavoriteLimitExceededShowsBothSendResultAndLimitError() =
        runTest(mainDispatcher) {
            val thirtyFavorites =
                (1..AppSnapshot.MAX_FAVORITES).map { index ->
                    val suffix = index.toString(16).uppercase().padStart(2, '0')
                    createFavorite(
                        id = "fav-$index",
                        mac = "AA:BB:CC:DD:EE:$suffix",
                        alias = "Device $index",
                    )
                }
            val storageRepository =
                FakeWolStorageRepository(
                    initialSnapshot =
                        AppSnapshot(
                            favorites = thirtyFavorites,
                            selectedFavoriteId = "fav-1",
                        ),
                )
            val viewModel = createViewModel(storageRepository)
            val effects = mutableListOf<ConnectEffect>()
            val collectJob =
                backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
                    viewModel.effect.collect { effects.add(it) }
                }

            advanceUntilIdle()

            viewModel.onIntent(ConnectIntent.SelectDirectInput)
            viewModel.onIntent(ConnectIntent.ChangeMac("FF:EE:DD:CC:BB:AA"))
            viewModel.onIntent(ConnectIntent.ToggleSaveToFavorite(true))
            viewModel.onIntent(ConnectIntent.ClickConnect)
            advanceUntilIdle()

            assertEquals(ConnectInputMode.DIRECT_INPUT, viewModel.uiState.value.mode)
            assertEquals(
                listOf(
                    ConnectEffect.ShowSnackbar(UiText.StringResource(R.string.wol_send_success)),
                    ConnectEffect.ShowSnackbar(
                        UiText.StringResource(R.string.error_favorite_limit_exceeded, AppSnapshot.MAX_FAVORITES),
                    ),
                ),
                effects,
            )

            collectJob.cancel()
        }

    @Test
    fun sendFailureEmitsMappedFailureSnackbar() =
        runTest(mainDispatcher) {
            val storageRepository = FakeWolStorageRepository(initialSnapshot = AppSnapshot())
            val packetRepository =
                FakeWolPacketRepository(
                    sendHandler = { WolSendResult.Failure(WolSendFailureReason.NoNetwork) },
                )
            val viewModel = createViewModel(storageRepository, packetRepository)
            val effects = mutableListOf<ConnectEffect>()
            val collectJob =
                backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
                    viewModel.effect.collect { effects.add(it) }
                }

            advanceUntilIdle()

            viewModel.onIntent(ConnectIntent.ChangeMac("AA:BB:CC:DD:EE:FF"))
            viewModel.onIntent(ConnectIntent.ClickConnect)
            advanceUntilIdle()

            assertFalse(viewModel.uiState.value.isSending)
            assertEquals(
                listOf(ConnectEffect.ShowSnackbar(UiText.StringResource(R.string.error_send_no_network))),
                effects,
            )

            collectJob.cancel()
        }

    @Test
    fun localNetworkPermissionRequiredRequestsPermissionAndRetriesOnceWhenGranted() =
        runTest(mainDispatcher) {
            var attempt = 0
            val storageRepository = FakeWolStorageRepository(initialSnapshot = AppSnapshot())
            val packetRepository =
                FakeWolPacketRepository(
                    sendHandler = {
                        attempt += 1
                        if (attempt == 1) {
                            WolSendResult.Failure(WolSendFailureReason.LocalNetworkPermissionRequired)
                        } else {
                            WolSendResult.Success
                        }
                    },
                )
            val viewModel = createViewModel(storageRepository, packetRepository)
            val effects = mutableListOf<ConnectEffect>()
            val collectJob =
                backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
                    viewModel.effect.collect { effects.add(it) }
                }

            advanceUntilIdle()

            viewModel.onIntent(ConnectIntent.ChangeMac("AA:BB:CC:DD:EE:FF"))
            viewModel.onIntent(ConnectIntent.ClickConnect)
            advanceUntilIdle()

            assertEquals(listOf(ConnectEffect.RequestLocalNetworkPermission), effects)
            assertEquals(1, packetRepository.sentTargets.size)

            viewModel.onIntent(ConnectIntent.OnLocalNetworkPermissionResult(granted = true))
            advanceUntilIdle()

            assertEquals(2, packetRepository.sentTargets.size)
            assertEquals(
                listOf(
                    ConnectEffect.RequestLocalNetworkPermission,
                    ConnectEffect.ShowSnackbar(UiText.StringResource(R.string.wol_send_success)),
                ),
                effects,
            )

            collectJob.cancel()
        }

    @Test
    fun localNetworkPermissionDeniedOrStillMissingShowsOpenSettingsSnackbarWithoutLooping() =
        runTest(mainDispatcher) {
            val storageRepository = FakeWolStorageRepository(initialSnapshot = AppSnapshot())
            val packetRepository =
                FakeWolPacketRepository(
                    sendHandler = { WolSendResult.Failure(WolSendFailureReason.LocalNetworkPermissionRequired) },
                )
            val viewModel = createViewModel(storageRepository, packetRepository)
            val effects = mutableListOf<ConnectEffect>()
            val collectJob =
                backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
                    viewModel.effect.collect { effects.add(it) }
                }

            advanceUntilIdle()

            viewModel.onIntent(ConnectIntent.ChangeMac("AA:BB:CC:DD:EE:FF"))
            viewModel.onIntent(ConnectIntent.ClickConnect)
            advanceUntilIdle()
            viewModel.onIntent(ConnectIntent.OnLocalNetworkPermissionResult(granted = false))
            advanceUntilIdle()

            val expectedSettingsSnackbar =
                ConnectEffect.ShowSnackbar(
                    message = UiText.StringResource(R.string.error_send_local_network_permission_required),
                    actionLabel = UiText.StringResource(R.string.action_open_settings),
                    openAppSettingsOnAction = true,
                )
            assertEquals(
                listOf(
                    ConnectEffect.RequestLocalNetworkPermission,
                    expectedSettingsSnackbar,
                ),
                effects,
            )

            // If retry after granted still reports permission missing, show settings snackbar instead of looping.
            effects.clear()
            viewModel.onIntent(ConnectIntent.ClickConnect)
            advanceUntilIdle()
            viewModel.onIntent(ConnectIntent.OnLocalNetworkPermissionResult(granted = true))
            advanceUntilIdle()

            assertEquals(
                listOf(
                    ConnectEffect.RequestLocalNetworkPermission,
                    expectedSettingsSnackbar,
                ),
                effects,
            )

            collectJob.cancel()
        }

    @Test
    fun pendingPermissionGuardsDoubleTapAndRetriesOriginalTargetSnapshot() =
        runTest(mainDispatcher) {
            var attempt = 0
            val storageRepository = FakeWolStorageRepository(initialSnapshot = AppSnapshot())
            val packetRepository =
                FakeWolPacketRepository(
                    sendHandler = {
                        attempt += 1
                        if (attempt == 1) {
                            WolSendResult.Failure(WolSendFailureReason.LocalNetworkPermissionRequired)
                        } else {
                            WolSendResult.Success
                        }
                    },
                )
            val viewModel = createViewModel(storageRepository, packetRepository)
            val effects = mutableListOf<ConnectEffect>()
            val collectJob =
                backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
                    viewModel.effect.collect { effects.add(it) }
                }

            advanceUntilIdle()

            viewModel.onIntent(ConnectIntent.ChangeMac("AA:BB:CC:DD:EE:01"))
            viewModel.onIntent(ConnectIntent.ClickConnect)
            advanceUntilIdle()

            // Double-tap while permission prompt is pending must be ignored.
            viewModel.onIntent(ConnectIntent.ClickConnect)
            // Changing fields while awaiting permission must not alter the retried target snapshot.
            viewModel.onIntent(ConnectIntent.ChangeMac("AA:BB:CC:DD:EE:99"))
            advanceUntilIdle()

            assertEquals(listOf(ConnectEffect.RequestLocalNetworkPermission), effects)
            assertEquals(1, packetRepository.sentTargets.size)

            viewModel.onIntent(ConnectIntent.OnLocalNetworkPermissionResult(granted = true))
            advanceUntilIdle()

            assertEquals(2, packetRepository.sentTargets.size)
            assertEquals("AA:BB:CC:DD:EE:01", packetRepository.sentTargets[0].macAddress)
            assertEquals("AA:BB:CC:DD:EE:01", packetRepository.sentTargets[1].macAddress)

            collectJob.cancel()
        }

    @Test
    fun temporaryModeForcesDirectInputDisablesFavoriteSaveAndAllowsSending() =
        runTest(mainDispatcher) {
            val favorite = createFavorite(id = "fav-1", mac = "AA:BB:CC:DD:EE:01", alias = "Desktop")
            val storageRepository =
                FakeWolStorageRepository(
                    initialSnapshot = AppSnapshot(favorites = listOf(favorite), selectedFavoriteId = favorite.id),
                    initialMode = StorageMode.TEMPORARY,
                )
            val packetRepository = FakeWolPacketRepository()
            val viewModel = createViewModel(storageRepository, packetRepository)
            val effects = mutableListOf<ConnectEffect>()
            val collectJob =
                backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
                    viewModel.effect.collect { effects.add(it) }
                }

            advanceUntilIdle()

            assertTrue(viewModel.uiState.value.isTemporaryMode)
            assertEquals(ConnectInputMode.DIRECT_INPUT, viewModel.uiState.value.mode)
            assertFalse(viewModel.uiState.value.canSaveToFavorite)
            assertTrue(
                viewModel.uiState.value.favorites
                    .isEmpty(),
            )

            viewModel.onIntent(ConnectIntent.ToggleSaveToFavorite(true))
            assertFalse(viewModel.uiState.value.shouldSaveToFavorite)

            viewModel.onIntent(ConnectIntent.ChangeMac("AA:BB:CC:DD:EE:FF"))
            viewModel.onIntent(ConnectIntent.ClickConnect)
            advanceUntilIdle()

            assertEquals(1, packetRepository.sentTargets.size)
            assertEquals(0, storageRepository.updateCount)
            assertEquals(
                listOf(ConnectEffect.ShowSnackbar(UiText.StringResource(R.string.wol_send_success))),
                effects,
            )

            collectJob.cancel()
        }

    @Test
    fun selectFavoriteAndSendStorageIoFailureEmitMappedSnackbars() =
        runTest(mainDispatcher) {
            val first = createFavorite(id = "fav-1", mac = "AA:BB:CC:DD:EE:01", alias = "Desktop")
            val second = createFavorite(id = "fav-2", mac = "AA:BB:CC:DD:EE:02", alias = "Server")
            val storageRepository =
                FakeWolStorageRepository(
                    initialSnapshot =
                        AppSnapshot(
                            favorites = listOf(first, second),
                            selectedFavoriteId = first.id,
                        ),
                    updateFailureError = StorageWriteError.StorageIoFailure("disk error"),
                )
            val viewModel = createViewModel(storageRepository)
            val effects = mutableListOf<ConnectEffect>()
            val collectJob =
                backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
                    viewModel.effect.collect { effects.add(it) }
                }

            advanceUntilIdle()

            viewModel.onIntent(ConnectIntent.SelectFavorite("fav-2"))
            advanceUntilIdle()

            viewModel.onIntent(ConnectIntent.ClickConnect)
            advanceUntilIdle()

            assertEquals(
                listOf(
                    ConnectEffect.ShowSnackbar(UiText.StringResource(R.string.error_storage_io_failure)),
                    ConnectEffect.ShowSnackbar(UiText.StringResource(R.string.wol_send_success)),
                    ConnectEffect.ShowSnackbar(UiText.StringResource(R.string.error_storage_io_failure)),
                ),
                effects,
            )

            collectJob.cancel()
        }

    @Test
    fun cancellationWhileSendingResetsIsSendingWithoutEmittingSnackbar() =
        runTest(mainDispatcher) {
            var shouldCancel = true
            val storageRepository = FakeWolStorageRepository(initialSnapshot = AppSnapshot())
            val packetRepository =
                FakeWolPacketRepository(
                    sendHandler = {
                        if (shouldCancel) {
                            throw CancellationException("cancelled")
                        }
                        WolSendResult.Success
                    },
                )
            val viewModel = createViewModel(storageRepository, packetRepository)
            val effects = mutableListOf<ConnectEffect>()
            val collectJob =
                backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
                    viewModel.effect.collect { effects.add(it) }
                }

            advanceUntilIdle()

            viewModel.onIntent(ConnectIntent.ChangeMac("AA:BB:CC:DD:EE:FF"))
            viewModel.onIntent(ConnectIntent.ClickConnect)
            advanceUntilIdle()

            assertFalse(viewModel.uiState.value.isSending)
            assertTrue(effects.isEmpty())

            shouldCancel = false
            viewModel.onIntent(ConnectIntent.ClickConnect)
            advanceUntilIdle()

            assertFalse(viewModel.uiState.value.isSending)
            assertEquals(
                listOf(ConnectEffect.ShowSnackbar(UiText.StringResource(R.string.wol_send_success))),
                effects,
            )

            collectJob.cancel()
        }

    @Test
    fun bannerFollowsObservedAdsSettingAndStorageMode() =
        runTest(mainDispatcher) {
            val storage = FakeWolStorageRepository(initialSnapshot = AppSnapshot(isAdEnabled = false))
            val viewModel = createViewModel(storage)
            assertFalse(viewModel.uiState.value.shouldShowAdBanner)
            advanceUntilIdle()
            assertFalse(viewModel.uiState.value.shouldShowAdBanner)

            storage.emitSnapshot(AppSnapshot(isAdEnabled = true))
            advanceUntilIdle()
            assertTrue(viewModel.uiState.value.shouldShowAdBanner)

            storage.enterTemporaryMode()
            advanceUntilIdle()
            assertFalse(viewModel.uiState.value.shouldShowAdBanner)
            assertFalse(
                viewModel.uiState.value
                    .copy(isAdEnabled = false)
                    .shouldShowAdBanner,
            )
        }

    private fun createViewModel(
        storageRepository: FakeWolStorageRepository,
        packetRepository: FakeWolPacketRepository = FakeWolPacketRepository(),
    ): ConnectViewModel =
        ConnectViewModel(
            observeAppSnapshotUseCase = ObserveAppSnapshotUseCase(storageRepository),
            observeStorageModeUseCase = ObserveStorageModeUseCase(storageRepository),
            selectFavoriteUseCase = SelectFavoriteUseCase(storageRepository),
            sendWakeOnLanUseCase =
                SendWakeOnLanUseCase(
                    packetRepository = packetRepository,
                    storageRepository = storageRepository,
                    validator = WolTargetValidator(),
                ),
        )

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
        private val updateFailureError: StorageWriteError? = null,
    ) : WolStorageRepository {
        private val _appSnapshot = MutableStateFlow(initialSnapshot)
        private val _storageMode = MutableStateFlow(initialMode)

        override val appSnapshot: Flow<AppSnapshot> = _appSnapshot.asStateFlow()
        override val storageMode: StateFlow<StorageMode> = _storageMode.asStateFlow()

        val currentSnapshot: AppSnapshot
            get() = _appSnapshot.value

        var updateCount: Int = 0
            private set

        fun emitSnapshot(snapshot: AppSnapshot) {
            _appSnapshot.value = snapshot
        }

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
            if (_storageMode.value == StorageMode.TEMPORARY) {
                return StorageWriteResult.Failure(StorageWriteError.BlockedInTemporaryMode)
            }
            updateFailureError?.let { error ->
                return StorageWriteResult.Failure(error)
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
