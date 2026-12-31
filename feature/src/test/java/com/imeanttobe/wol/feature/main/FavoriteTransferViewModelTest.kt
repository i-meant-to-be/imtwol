package com.imeanttobe.wol.feature.main

import com.imeanttobe.wol.domain.model.AppSnapshot
import com.imeanttobe.wol.domain.model.BackupFavoriteEntry
import com.imeanttobe.wol.domain.model.Favorite
import com.imeanttobe.wol.domain.model.FavoriteBackupReadResult
import com.imeanttobe.wol.domain.model.FavoriteBackupWriteResult
import com.imeanttobe.wol.domain.model.FavoriteSchedule
import com.imeanttobe.wol.domain.model.FavoriteTransferError
import com.imeanttobe.wol.domain.model.SnapshotMutation
import com.imeanttobe.wol.domain.model.StorageMode
import com.imeanttobe.wol.domain.model.StorageReadResult
import com.imeanttobe.wol.domain.model.StorageWriteError
import com.imeanttobe.wol.domain.model.StorageWriteResult
import com.imeanttobe.wol.domain.model.TargetHost
import com.imeanttobe.wol.domain.model.WolTarget
import com.imeanttobe.wol.domain.model.WolTargetInput
import com.imeanttobe.wol.domain.repository.FavoriteBackupRepository
import com.imeanttobe.wol.domain.repository.WolStorageRepository
import com.imeanttobe.wol.domain.usecase.ExportFavoritesUseCase
import com.imeanttobe.wol.domain.usecase.ImportFavoritesUseCase
import com.imeanttobe.wol.domain.usecase.ObserveAppSnapshotUseCase
import com.imeanttobe.wol.domain.usecase.ObserveStorageModeUseCase
import com.imeanttobe.wol.domain.validator.WolTargetValidator
import com.imeanttobe.wol.feature.R
import com.imeanttobe.wol.feature.common.UiText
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
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.DayOfWeek

@OptIn(ExperimentalCoroutinesApi::class)
class FavoriteTransferViewModelTest {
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
    fun exportAndImportFavoritesFlowUpdatesSharedStateAndEmitsExpectedEffects() =
        runTest(mainDispatcher) {
            val storageRepository =
                FakeWolStorageRepository(
                    initialSnapshot = AppSnapshot(favorites = listOf(createFavorite("fav-1"))),
                )
            val backupRepository =
                FakeFavoriteBackupRepository().apply {
                    readResult =
                        FavoriteBackupReadResult.Success(
                            listOf(
                                BackupFavoriteEntry.Parsed(
                                    WolTargetInput("11:22:33:44:55:66", "192.168.0.20", "9", "Office PC"),
                                    schedule = FavoriteSchedule(true, 7, 30, setOf(DayOfWeek.MONDAY)),
                                ),
                                BackupFavoriteEntry.Malformed,
                            ),
                        )
                }
            val viewModel = createViewModel(storageRepository, backupRepository)
            val effects = mutableListOf<FavoriteTransferEffect>()
            val effectJob =
                backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
                    viewModel.effect.collect(effects::add)
                }

            advanceUntilIdle()
            assertEquals(1, viewModel.uiState.value.favoriteCount)
            assertTrue(viewModel.uiState.value.canExport)
            assertTrue(viewModel.uiState.value.canImport)

            viewModel.onIntent(FavoriteTransferIntent.ClickExport)
            advanceUntilIdle()
            val pickerEffect = effects.last() as FavoriteTransferEffect.LaunchExportPicker
            assertTrue(pickerEffect.suggestedFileName.startsWith("imtwol-favorites-"))
            assertTrue(pickerEffect.suggestedFileName.endsWith(".json"))

            viewModel.onIntent(FavoriteTransferIntent.ExportToUri("content://backup/out.json"))
            advanceUntilIdle()
            assertEquals(
                FavoriteTransferEffect.ShowSnackbar(UiText.StringResource(R.string.favorite_export_success, 1)),
                effects.last(),
            )
            assertFalse(viewModel.uiState.value.isExporting)

            viewModel.onIntent(FavoriteTransferIntent.ClickImport)
            advanceUntilIdle()
            assertEquals(FavoriteTransferEffect.LaunchImportPicker, effects.last())

            val countBeforeImport = effects.size
            viewModel.onIntent(FavoriteTransferIntent.ImportFromUri("content://backup/in.json"))
            advanceUntilIdle()
            assertEquals(2, viewModel.uiState.value.favoriteCount)
            assertEquals(
                listOf(
                    FavoriteTransferEffect.ShowSnackbar(
                        message =
                            UiText.StringResource(
                                R.string.favorite_import_partial_success_with_disabled_schedule,
                                1,
                                1,
                            ),
                        isLongDuration = true,
                    ),
                ),
                effects.drop(countBeforeImport),
            )
            assertFalse(viewModel.uiState.value.isImporting)

            effectJob.cancel()
        }

    @Test
    fun blocksEmptyExportAndTemporaryModeAndEmitsPickerUnavailableMessage() =
        runTest(mainDispatcher) {
            val emptyViewModel = createViewModel(FakeWolStorageRepository(), FakeFavoriteBackupRepository())
            val emptyEffects = mutableListOf<FavoriteTransferEffect>()
            val emptyJob =
                backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
                    emptyViewModel.effect.collect(emptyEffects::add)
                }

            advanceUntilIdle()
            assertFalse(emptyViewModel.uiState.value.canExport)
            assertTrue(emptyViewModel.uiState.value.canImport)
            emptyViewModel.onIntent(FavoriteTransferIntent.ClickExport)
            advanceUntilIdle()
            assertTrue(emptyEffects.isEmpty())

            emptyViewModel.onIntent(FavoriteTransferIntent.OnPickerUnavailable)
            advanceUntilIdle()
            assertEquals(
                listOf(
                    FavoriteTransferEffect.ShowSnackbar(
                        UiText.StringResource(R.string.error_favorite_backup_picker_unavailable),
                    ),
                ),
                emptyEffects,
            )
            emptyJob.cancel()

            val tempViewModel =
                createViewModel(
                    FakeWolStorageRepository(initialMode = StorageMode.TEMPORARY),
                    FakeFavoriteBackupRepository(),
                )
            val tempEffects = mutableListOf<FavoriteTransferEffect>()
            val tempJob =
                backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
                    tempViewModel.effect.collect(tempEffects::add)
                }

            advanceUntilIdle()
            assertFalse(tempViewModel.uiState.value.canExport)
            assertFalse(tempViewModel.uiState.value.canImport)
            tempViewModel.onIntent(FavoriteTransferIntent.ClickImport)
            advanceUntilIdle()
            assertEquals(
                listOf(
                    FavoriteTransferEffect.ShowSnackbar(
                        UiText.StringResource(R.string.error_blocked_in_temporary_mode),
                    ),
                ),
                tempEffects,
            )
            tempJob.cancel()
        }

    @Test
    fun exportAndImportShareInFlightGuardAndMapErrors() =
        runTest(mainDispatcher) {
            val exportGate = CompletableDeferred<Unit>()
            val storageRepository =
                FakeWolStorageRepository(
                    initialSnapshot = AppSnapshot(favorites = listOf(createFavorite("fav-1"))),
                )
            val backupRepository =
                FakeFavoriteBackupRepository(writeGate = exportGate).apply {
                    writeResult = FavoriteBackupWriteResult.Failure(FavoriteTransferError.WriteFailed)
                    readResult = FavoriteBackupReadResult.Failure(FavoriteTransferError.InvalidFileFormat)
                }
            val viewModel = createViewModel(storageRepository, backupRepository)
            val effects = mutableListOf<FavoriteTransferEffect>()
            val effectJob =
                backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
                    viewModel.effect.collect(effects::add)
                }

            advanceUntilIdle()
            viewModel.onIntent(FavoriteTransferIntent.ExportToUri("content://backup/out.json"))
            runCurrent()
            assertTrue(viewModel.uiState.value.isExporting)
            assertTrue(viewModel.uiState.value.isTransferring)
            assertFalse(viewModel.uiState.value.canImport)

            // Import is blocked while export is in flight
            viewModel.onIntent(FavoriteTransferIntent.ImportFromUri("content://backup/in.json"))
            runCurrent()
            assertEquals(0, backupRepository.readCallCount)

            exportGate.complete(Unit)
            advanceUntilIdle()
            assertFalse(viewModel.uiState.value.isExporting)
            assertEquals(
                FavoriteTransferEffect.ShowSnackbar(UiText.StringResource(R.string.error_favorite_backup_write_failed)),
                effects.last(),
            )

            viewModel.onIntent(FavoriteTransferIntent.ImportFromUri("content://backup/broken.json"))
            advanceUntilIdle()
            assertEquals(
                FavoriteTransferEffect.ShowSnackbar(
                    UiText.StringResource(R.string.error_favorite_backup_invalid_format),
                ),
                effects.last(),
            )
            effectJob.cancel()
        }

    private fun createViewModel(
        storageRepository: FakeWolStorageRepository,
        backupRepository: FakeFavoriteBackupRepository,
    ): FavoriteTransferViewModel =
        FavoriteTransferViewModel(
            observeAppSnapshotUseCase = ObserveAppSnapshotUseCase(storageRepository),
            observeStorageModeUseCase = ObserveStorageModeUseCase(storageRepository),
            exportFavoritesUseCase = ExportFavoritesUseCase(storageRepository, backupRepository),
            importFavoritesUseCase =
                ImportFavoritesUseCase(
                    storageRepository = storageRepository,
                    backupRepository = backupRepository,
                    validator = WolTargetValidator(),
                ),
        )

    private fun createFavorite(id: String): Favorite =
        Favorite(
            id = id,
            target = WolTarget("AA:BB:CC:DD:EE:FF", TargetHost.Broadcast, 9),
            alias = "Home desktop",
            createdAtEpochMillis = 1_000L,
        )

    private class FakeWolStorageRepository(
        initialSnapshot: AppSnapshot = AppSnapshot(),
        initialMode: StorageMode = StorageMode.PERSISTENT,
    ) : WolStorageRepository {
        private val _appSnapshot = MutableStateFlow(initialSnapshot)
        private val _storageMode = MutableStateFlow(initialMode)

        override val appSnapshot: Flow<AppSnapshot> = _appSnapshot.asStateFlow()
        override val storageMode: StateFlow<StorageMode> = _storageMode.asStateFlow()

        override suspend fun readSnapshot(): StorageReadResult = StorageReadResult.Success(_appSnapshot.value)

        override suspend fun resetStorage(): StorageWriteResult<AppSnapshot> {
            val empty = AppSnapshot()
            _appSnapshot.value = empty
            _storageMode.value = StorageMode.PERSISTENT
            return StorageWriteResult.Success(empty)
        }

        override suspend fun enterTemporaryMode(): AppSnapshot {
            _storageMode.value = StorageMode.TEMPORARY
            return AppSnapshot()
        }

        override suspend fun <T> updateSnapshot(
            transform: (AppSnapshot) -> SnapshotMutation<T>,
        ): StorageWriteResult<T> {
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

    private class FakeFavoriteBackupRepository(
        private val writeGate: CompletableDeferred<Unit>? = null,
    ) : FavoriteBackupRepository {
        var writeResult: FavoriteBackupWriteResult = FavoriteBackupWriteResult.Success
        var readResult: FavoriteBackupReadResult = FavoriteBackupReadResult.Success(emptyList())
        var readCallCount: Int = 0
            private set

        override suspend fun writeFavorites(
            documentUri: String,
            favorites: List<Favorite>,
            exportedAtEpochMillis: Long,
        ): FavoriteBackupWriteResult {
            writeGate?.await()
            return writeResult
        }

        override suspend fun readFavorites(documentUri: String): FavoriteBackupReadResult {
            readCallCount += 1
            return readResult
        }
    }
}
