package com.imeanttobe.wol.feature.favoriteadd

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
import com.imeanttobe.wol.domain.model.WolTarget
import com.imeanttobe.wol.domain.repository.FavoriteScheduleScheduler
import com.imeanttobe.wol.domain.repository.WolStorageRepository
import com.imeanttobe.wol.domain.usecase.AddFavoriteUseCase
import com.imeanttobe.wol.domain.usecase.ObserveAppSnapshotUseCase
import com.imeanttobe.wol.domain.usecase.ObserveStorageModeUseCase
import com.imeanttobe.wol.domain.usecase.UpdateFavoriteUseCase
import com.imeanttobe.wol.domain.validator.FavoriteScheduleValidator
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
class FavoriteAddViewModelTest {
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
    fun addModeValidatesInputsAndClearsErrorsOnEdit() =
        runTest(mainDispatcher) {
            val storageRepository = FakeWolStorageRepository()
            val viewModel = createViewModel(favoriteId = null, storageRepository = storageRepository)

            advanceUntilIdle()

            viewModel.onIntent(FavoriteAddIntent.ChangeMac("invalid"))
            viewModel.onIntent(FavoriteAddIntent.ChangeHost("bad host"))
            viewModel.onIntent(FavoriteAddIntent.ChangePort("70000"))
            viewModel.onIntent(FavoriteAddIntent.ClickSave)
            advanceUntilIdle()

            val errors = viewModel.uiState.value.inputErrors
            assertEquals(MacValidationError.INVALID_FORMAT, errors.macError)
            assertEquals(HostValidationError.INVALID_FORMAT, errors.hostError)
            assertEquals(PortValidationError.OUT_OF_RANGE, errors.portError)
            assertEquals(0, storageRepository.updateCount)

            viewModel.onIntent(FavoriteAddIntent.ChangeMac("aa-bb-cc-dd-ee-ff"))
            assertNull(viewModel.uiState.value.inputErrors.macError)
            viewModel.onIntent(FavoriteAddIntent.ChangeHost("192.168.0.10"))
            assertNull(viewModel.uiState.value.inputErrors.hostError)
            viewModel.onIntent(FavoriteAddIntent.ChangePort("9"))
            assertNull(viewModel.uiState.value.inputErrors.portError)
        }

    @Test
    fun addModeSavesFavoriteAndEmitsNavigationEffect() =
        runTest(mainDispatcher) {
            val storageRepository = FakeWolStorageRepository()
            val viewModel = createViewModel(favoriteId = null, storageRepository = storageRepository)
            val effects = mutableListOf<FavoriteAddEffect>()
            val effectJob =
                backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
                    viewModel.effect.collect(effects::add)
                }

            advanceUntilIdle()

            viewModel.onIntent(FavoriteAddIntent.ChangeMac("aa-bb-cc-dd-ee-ff"))
            viewModel.onIntent(FavoriteAddIntent.ChangeHost("home.example.com"))
            viewModel.onIntent(FavoriteAddIntent.ChangePort("7"))
            viewModel.onIntent(FavoriteAddIntent.ChangeAlias("  Home PC  "))
            viewModel.onIntent(FavoriteAddIntent.ClickSave)
            advanceUntilIdle()

            val saved = storageRepository.currentSnapshot.favorites.single()
            assertEquals("AA:BB:CC:DD:EE:FF", saved.target.macAddress)
            assertEquals(TargetHost.Domain("home.example.com"), saved.target.host)
            assertEquals(7, saved.target.port)
            assertEquals("Home PC", saved.alias)
            assertEquals(
                listOf(
                    FavoriteAddEffect.NavigateBackWithSavedMessage(
                        UiText.StringResource(R.string.favorite_add_saved_message),
                    ),
                ),
                effects,
            )

            effectJob.cancel()
        }

    @Test
    fun addModeShowsSnackbarWhenFavoriteLimitIsExceeded() =
        runTest(mainDispatcher) {
            val fullFavorites =
                (1..AppSnapshot.MAX_FAVORITES).map { index ->
                    val suffix = index.toString(16).padStart(2, '0').uppercase()
                    createFavorite(id = "fav-$index", mac = "AA:BB:CC:DD:EE:$suffix", alias = "Device $index")
                }
            val storageRepository =
                FakeWolStorageRepository(
                    initialSnapshot = AppSnapshot(favorites = fullFavorites),
                )
            val viewModel = createViewModel(favoriteId = null, storageRepository = storageRepository)
            val effects = mutableListOf<FavoriteAddEffect>()
            val effectJob =
                backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
                    viewModel.effect.collect(effects::add)
                }

            advanceUntilIdle()

            viewModel.onIntent(FavoriteAddIntent.ChangeMac("11:22:33:44:55:66"))
            viewModel.onIntent(FavoriteAddIntent.ClickSave)
            advanceUntilIdle()

            assertEquals(
                listOf(
                    FavoriteAddEffect.ShowSnackbar(
                        UiText.StringResource(R.string.error_favorite_limit_exceeded, AppSnapshot.MAX_FAVORITES),
                    ),
                ),
                effects,
            )
            effectJob.cancel()
        }

    @Test
    fun editModeLoadsExistingFavoriteAndUpdatesSuccessfully() =
        runTest(mainDispatcher) {
            val existing =
                Favorite(
                    id = "fav-1",
                    target =
                        WolTarget(
                            macAddress = "AA:BB:CC:DD:EE:01",
                            host = TargetHost.Broadcast,
                            port = 9,
                        ),
                    alias = "Desktop",
                    createdAtEpochMillis = 1_000L,
                )
            val storageRepository =
                FakeWolStorageRepository(
                    initialSnapshot = AppSnapshot(favorites = listOf(existing)),
                )
            val viewModel = createViewModel(favoriteId = "fav-1", storageRepository = storageRepository)
            val effects = mutableListOf<FavoriteAddEffect>()
            val effectJob =
                backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
                    viewModel.effect.collect(effects::add)
                }

            advanceUntilIdle()

            val loaded = viewModel.uiState.value
            assertTrue(loaded.isEditMode)
            assertFalse(loaded.isLoading)
            assertFalse(loaded.isTargetMissing)
            assertEquals("AA:BB:CC:DD:EE:01", loaded.macInput)
            assertEquals("", loaded.hostInput)
            assertEquals("9", loaded.portInput)
            assertEquals("Desktop", loaded.aliasInput)

            viewModel.onIntent(FavoriteAddIntent.ChangeAlias("Updated Desktop"))
            viewModel.onIntent(FavoriteAddIntent.ChangeHost("192.168.0.20"))
            viewModel.onIntent(FavoriteAddIntent.ClickSave)
            advanceUntilIdle()

            val updated = storageRepository.currentSnapshot.favorites.single()
            assertEquals("Updated Desktop", updated.alias)
            assertEquals(TargetHost.Ipv4("192.168.0.20"), updated.target.host)
            assertEquals(
                listOf(
                    FavoriteAddEffect.NavigateBackWithSavedMessage(
                        UiText.StringResource(R.string.favorite_edit_saved_message),
                    ),
                ),
                effects,
            )

            effectJob.cancel()
        }

    @Test
    fun editModeShowsDuplicateErrorWhenTargetCollidesWithAnotherFavorite() =
        runTest(mainDispatcher) {
            val first = createFavorite(id = "fav-1", mac = "AA:BB:CC:DD:EE:01", alias = "First")
            val second = createFavorite(id = "fav-2", mac = "AA:BB:CC:DD:EE:02", alias = "Second")
            val storageRepository =
                FakeWolStorageRepository(
                    initialSnapshot = AppSnapshot(favorites = listOf(first, second)),
                )
            val viewModel = createViewModel(favoriteId = "fav-1", storageRepository = storageRepository)
            val effects = mutableListOf<FavoriteAddEffect>()
            val effectJob =
                backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
                    viewModel.effect.collect(effects::add)
                }

            advanceUntilIdle()

            viewModel.onIntent(FavoriteAddIntent.ChangeMac("AA:BB:CC:DD:EE:02"))
            viewModel.onIntent(FavoriteAddIntent.ClickSave)
            advanceUntilIdle()

            assertEquals(
                listOf(
                    FavoriteAddEffect.ShowSnackbar(
                        UiText.StringResource(R.string.error_duplicate_favorite_target),
                    ),
                ),
                effects,
            )
            effectJob.cancel()
        }

    @Test
    fun editModeMarksTargetMissingWhenFavoriteDoesNotExist() =
        runTest(mainDispatcher) {
            val storageRepository = FakeWolStorageRepository(initialSnapshot = AppSnapshot())
            val viewModel = createViewModel(favoriteId = "missing-id", storageRepository = storageRepository)

            advanceUntilIdle()

            val state = viewModel.uiState.value
            assertFalse(state.isLoading)
            assertTrue(state.isTargetMissing)
            assertFalse(state.canSave)

            viewModel.onIntent(FavoriteAddIntent.ClickSave)
            advanceUntilIdle()
            assertEquals(0, storageRepository.updateCount)
        }

    @Test
    fun temporaryModeDisablesSaveAndShowsBlockedSnackbar() =
        runTest(mainDispatcher) {
            val storageRepository = FakeWolStorageRepository(initialMode = StorageMode.TEMPORARY)
            val viewModel = createViewModel(favoriteId = null, storageRepository = storageRepository)
            val effects = mutableListOf<FavoriteAddEffect>()
            val effectJob =
                backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
                    viewModel.effect.collect(effects::add)
                }

            advanceUntilIdle()

            assertTrue(viewModel.uiState.value.isTemporaryMode)
            assertFalse(viewModel.uiState.value.canSave)

            viewModel.onIntent(FavoriteAddIntent.ChangeMac("AA:BB:CC:DD:EE:FF"))
            viewModel.onIntent(FavoriteAddIntent.ClickSave)
            advanceUntilIdle()

            assertEquals(0, storageRepository.updateCount)
            assertEquals(
                listOf(
                    FavoriteAddEffect.ShowSnackbar(
                        UiText.StringResource(R.string.error_blocked_in_temporary_mode),
                    ),
                ),
                effects,
            )
            effectJob.cancel()
        }

    @Test
    fun savingGuardsDoubleTapAndRecoversFromCancellation() =
        runTest(mainDispatcher) {
            val gate = CompletableDeferred<Unit>()
            val storageRepository = FakeWolStorageRepository(beforeUpdate = { gate.await() })
            val viewModel = createViewModel(favoriteId = null, storageRepository = storageRepository)

            advanceUntilIdle()
            viewModel.onIntent(FavoriteAddIntent.ChangeMac("AA:BB:CC:DD:EE:FF"))

            viewModel.onIntent(FavoriteAddIntent.ClickSave)
            viewModel.onIntent(FavoriteAddIntent.ClickSave)
            assertTrue(viewModel.uiState.value.isSaving)

            runCurrent()
            assertEquals(1, storageRepository.updateCount)

            gate.cancel(CancellationException("Cancelled save"))
            advanceUntilIdle()
            assertFalse(viewModel.uiState.value.isSaving)
        }

    @Test
    fun editModeAllowsUpdatingExistingFavoriteWhenFavoriteLimitIsReached() =
        runTest(mainDispatcher) {
            val fullFavorites =
                (1..AppSnapshot.MAX_FAVORITES).map { index ->
                    val suffix = index.toString(16).padStart(2, '0').uppercase()
                    createFavorite(id = "fav-$index", mac = "AA:BB:CC:DD:EE:$suffix", alias = "Device $index")
                }
            val storageRepository =
                FakeWolStorageRepository(
                    initialSnapshot = AppSnapshot(favorites = fullFavorites),
                )
            val viewModel = createViewModel(favoriteId = "fav-1", storageRepository = storageRepository)
            val effects = mutableListOf<FavoriteAddEffect>()
            val effectJob =
                backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
                    viewModel.effect.collect(effects::add)
                }

            advanceUntilIdle()
            viewModel.onIntent(FavoriteAddIntent.ChangeAlias("Renamed Device 1"))
            viewModel.onIntent(FavoriteAddIntent.ClickSave)
            advanceUntilIdle()

            assertEquals(
                "Renamed Device 1",
                storageRepository.currentSnapshot.favorites
                    .first { it.id == "fav-1" }
                    .alias,
            )
            assertEquals(
                listOf(
                    FavoriteAddEffect.NavigateBackWithSavedMessage(
                        UiText.StringResource(R.string.favorite_edit_saved_message),
                    ),
                ),
                effects,
            )
            effectJob.cancel()
        }

    @Test
    fun saveSurfacesStorageIoFailureAndRecoversSavingState() =
        runTest(mainDispatcher) {
            val storageRepository =
                FakeWolStorageRepository(
                    forcedUpdateFailure = StorageWriteError.StorageIoFailure("disk error"),
                )
            val viewModel = createViewModel(favoriteId = null, storageRepository = storageRepository)
            val effects = mutableListOf<FavoriteAddEffect>()
            val effectJob =
                backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
                    viewModel.effect.collect(effects::add)
                }

            advanceUntilIdle()
            viewModel.onIntent(FavoriteAddIntent.ChangeMac("AA:BB:CC:DD:EE:FF"))
            viewModel.onIntent(FavoriteAddIntent.ClickSave)
            advanceUntilIdle()

            assertFalse(viewModel.uiState.value.isSaving)
            assertEquals(
                listOf(
                    FavoriteAddEffect.ShowSnackbar(
                        UiText.StringResource(R.string.error_storage_io_failure),
                    ),
                ),
                effects,
            )
            effectJob.cancel()
        }

    @Test
    fun clickBackEmitsNavigateBackEffect() =
        runTest(mainDispatcher) {
            val storageRepository = FakeWolStorageRepository()
            val viewModel = createViewModel(favoriteId = null, storageRepository = storageRepository)
            val effects = mutableListOf<FavoriteAddEffect>()
            val effectJob =
                backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
                    viewModel.effect.collect(effects::add)
                }

            advanceUntilIdle()
            viewModel.onIntent(FavoriteAddIntent.ClickBack)
            advanceUntilIdle()

            assertEquals(listOf(FavoriteAddEffect.NavigateBack), effects)
            effectJob.cancel()
        }

    private fun createViewModel(
        favoriteId: String?,
        storageRepository: FakeWolStorageRepository,
    ): FavoriteAddViewModel {
        val validator = WolTargetValidator()
        val scheduleValidator = FavoriteScheduleValidator()
        val scheduleScheduler = NoOpFavoriteScheduleScheduler
        return FavoriteAddViewModel(
            favoriteId = favoriteId,
            observeAppSnapshotUseCase = ObserveAppSnapshotUseCase(storageRepository),
            observeStorageModeUseCase = ObserveStorageModeUseCase(storageRepository),
            addFavoriteUseCase =
                AddFavoriteUseCase(
                    storageRepository = storageRepository,
                    validator = validator,
                    scheduleValidator = scheduleValidator,
                    scheduleScheduler = scheduleScheduler,
                ),
            updateFavoriteUseCase =
                UpdateFavoriteUseCase(
                    storageRepository = storageRepository,
                    validator = validator,
                    scheduleValidator = scheduleValidator,
                    scheduleScheduler = scheduleScheduler,
                ),
        )
    }

    private object NoOpFavoriteScheduleScheduler : FavoriteScheduleScheduler {
        override fun canScheduleExactAlarms(): Boolean = false

        override suspend fun schedule(favorite: Favorite) = Unit

        override suspend fun cancel(favoriteId: String) = Unit

        override suspend fun syncAll(favorites: List<Favorite>) = Unit

        override suspend fun cancelAll() = Unit
    }

    private fun createFavorite(
        id: String,
        mac: String,
        alias: String,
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
        )

    private class FakeWolStorageRepository(
        initialSnapshot: AppSnapshot = AppSnapshot(),
        initialMode: StorageMode = StorageMode.PERSISTENT,
        private val beforeUpdate: (suspend () -> Unit)? = null,
        private val forcedUpdateFailure: StorageWriteError? = null,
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
            forcedUpdateFailure?.let { return StorageWriteResult.Failure(it) }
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
