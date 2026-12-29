package com.imeanttobe.wol.feature.main

import com.imeanttobe.wol.domain.model.AppLanguage
import com.imeanttobe.wol.domain.model.AppSnapshot
import com.imeanttobe.wol.domain.model.Favorite
import com.imeanttobe.wol.domain.model.SendHistory
import com.imeanttobe.wol.domain.model.SnapshotMutation
import com.imeanttobe.wol.domain.model.StorageMode
import com.imeanttobe.wol.domain.model.StorageReadResult
import com.imeanttobe.wol.domain.model.StorageWriteError
import com.imeanttobe.wol.domain.model.StorageWriteResult
import com.imeanttobe.wol.domain.model.TargetHost
import com.imeanttobe.wol.domain.model.ThemeMode
import com.imeanttobe.wol.domain.model.WolTarget
import com.imeanttobe.wol.domain.repository.AppLanguageRepository
import com.imeanttobe.wol.domain.repository.WolStorageRepository
import com.imeanttobe.wol.domain.usecase.ClearHistoriesUseCase
import com.imeanttobe.wol.domain.usecase.ObserveAppLanguageUseCase
import com.imeanttobe.wol.domain.usecase.ObserveAppSnapshotUseCase
import com.imeanttobe.wol.domain.usecase.ObserveStorageModeUseCase
import com.imeanttobe.wol.domain.usecase.UpdateAdEnabledUseCase
import com.imeanttobe.wol.domain.usecase.UpdateAppLanguageUseCase
import com.imeanttobe.wol.domain.usecase.UpdateThemeModeUseCase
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
class SettingsViewModelTest {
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
    fun observesThemeModeAppLanguageHistoryCountAndStorageMode() =
        runTest(mainDispatcher) {
            val storageRepository =
                FakeWolStorageRepository(
                    initialSnapshot =
                        AppSnapshot(
                            themeMode = ThemeMode.DARK,
                            histories = listOf(createHistory("hist-1"), createHistory("hist-2")),
                        ),
                )
            val languageRepository = FakeAppLanguageRepository(AppLanguage.KOREAN)
            val viewModel = createViewModel(storageRepository, languageRepository)

            advanceUntilIdle()

            val state = viewModel.uiState.value
            assertEquals(ThemeMode.DARK, state.themeMode)
            assertEquals(AppLanguage.KOREAN, state.appLanguage)
            assertEquals(2, state.historyCount)
            assertFalse(state.isTemporaryMode)
            assertTrue(state.canModifyStorage)
            assertTrue(state.canClearHistories)
        }

    @Test
    fun selectingThemeUpdatesStorageAndSkipsRedundantWriteForSameTheme() =
        runTest(mainDispatcher) {
            val storageRepository =
                FakeWolStorageRepository(
                    initialSnapshot = AppSnapshot(themeMode = ThemeMode.SYSTEM),
                )
            val viewModel = createViewModel(storageRepository)
            advanceUntilIdle()

            viewModel.onIntent(SettingsIntent.ClickThemeSetting)
            assertEquals(SettingsDialog.ThemeSelection, viewModel.uiState.value.activeDialog)

            viewModel.onIntent(SettingsIntent.SelectThemeMode(ThemeMode.SYSTEM))
            advanceUntilIdle()
            assertNull(viewModel.uiState.value.activeDialog)
            assertEquals(0, storageRepository.updateCallCount)

            viewModel.onIntent(SettingsIntent.ClickThemeSetting)
            viewModel.onIntent(SettingsIntent.SelectThemeMode(ThemeMode.DARK))
            advanceUntilIdle()

            assertNull(viewModel.uiState.value.activeDialog)
            assertEquals(1, storageRepository.updateCallCount)
            assertEquals(ThemeMode.DARK, viewModel.uiState.value.themeMode)
        }

    @Test
    fun themeUpdateIoFailureEmitsErrorSnackbar() =
        runTest(mainDispatcher) {
            val storageRepository =
                FakeWolStorageRepository(
                    forcedWriteError = StorageWriteError.StorageIoFailure("disk error"),
                )
            val viewModel = createViewModel(storageRepository)
            val effects = mutableListOf<SettingsEffect>()
            val collectJob =
                backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
                    viewModel.effect.collect { effects.add(it) }
                }
            advanceUntilIdle()

            viewModel.onIntent(SettingsIntent.SelectThemeMode(ThemeMode.LIGHT))
            advanceUntilIdle()

            assertEquals(
                listOf(SettingsEffect.ShowSnackbar(UiText.StringResource(R.string.error_storage_io_failure))),
                effects,
            )
            collectJob.cancel()
        }

    @Test
    fun selectingAppLanguageUpdatesRepositoryAndSkipsSameSelection() =
        runTest(mainDispatcher) {
            val languageRepository = FakeAppLanguageRepository(AppLanguage.SYSTEM)
            val viewModel = createViewModel(languageRepository = languageRepository)
            advanceUntilIdle()

            viewModel.onIntent(SettingsIntent.ClickLanguageSetting)
            assertEquals(SettingsDialog.LanguageSelection, viewModel.uiState.value.activeDialog)

            viewModel.onIntent(SettingsIntent.SelectAppLanguage(AppLanguage.SYSTEM))
            advanceUntilIdle()
            assertNull(viewModel.uiState.value.activeDialog)
            assertEquals(0, languageRepository.updateCallCount)

            viewModel.onIntent(SettingsIntent.ClickLanguageSetting)
            viewModel.onIntent(SettingsIntent.SelectAppLanguage(AppLanguage.ENGLISH))
            advanceUntilIdle()

            assertNull(viewModel.uiState.value.activeDialog)
            assertEquals(1, languageRepository.updateCallCount)
            assertEquals(AppLanguage.ENGLISH, viewModel.uiState.value.appLanguage)
        }

    @Test
    fun clearingHistoriesRequiresConfirmationPreservesFavoritesAndGuardsDoubleTap() =
        runTest(mainDispatcher) {
            val favorite = createFavorite("fav-1")
            val gate = CompletableDeferred<Unit>()
            val storageRepository =
                FakeWolStorageRepository(
                    initialSnapshot =
                        AppSnapshot(
                            favorites = listOf(favorite),
                            histories = listOf(createHistory("hist-1"), createHistory("hist-2")),
                        ),
                    updateGate = gate,
                )
            val viewModel = createViewModel(storageRepository)
            val effects = mutableListOf<SettingsEffect>()
            val collectJob =
                backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
                    viewModel.effect.collect { effects.add(it) }
                }
            advanceUntilIdle()

            viewModel.onIntent(SettingsIntent.ClickClearHistories)
            assertEquals(SettingsDialog.ClearHistoriesConfirm, viewModel.uiState.value.activeDialog)

            viewModel.onIntent(SettingsIntent.DismissDialog)
            assertNull(viewModel.uiState.value.activeDialog)

            viewModel.onIntent(SettingsIntent.ClickClearHistories)
            viewModel.onIntent(SettingsIntent.ConfirmClearHistories)
            viewModel.onIntent(SettingsIntent.ConfirmClearHistories)
            viewModel.onIntent(SettingsIntent.DismissDialog)
            runCurrent()

            assertTrue(viewModel.uiState.value.isClearingHistories)
            assertEquals(SettingsDialog.ClearHistoriesConfirm, viewModel.uiState.value.activeDialog)
            assertEquals(1, storageRepository.updateCallCount)

            gate.complete(Unit)
            advanceUntilIdle()

            assertFalse(viewModel.uiState.value.isClearingHistories)
            assertNull(viewModel.uiState.value.activeDialog)
            assertEquals(0, viewModel.uiState.value.historyCount)
            assertEquals(listOf(favorite), storageRepository.currentSnapshot.favorites)
            assertEquals(
                listOf(
                    SettingsEffect.ShowSnackbar(
                        UiText.StringResource(R.string.settings_clear_histories_success),
                    ),
                ),
                effects,
            )
            collectJob.cancel()
        }

    @Test
    fun clickingClearHistoriesWhenEmptyDoesNotOpenDialog() =
        runTest(mainDispatcher) {
            val storageRepository = FakeWolStorageRepository(initialSnapshot = AppSnapshot())
            val viewModel = createViewModel(storageRepository)
            advanceUntilIdle()

            viewModel.onIntent(SettingsIntent.ClickClearHistories)

            assertNull(viewModel.uiState.value.activeDialog)
            assertFalse(viewModel.uiState.value.canClearHistories)
        }

    @Test
    fun clearingHistoriesIoFailureClosesDialogAndEmitsErrorSnackbar() =
        runTest(mainDispatcher) {
            val storageRepository =
                FakeWolStorageRepository(
                    initialSnapshot = AppSnapshot(histories = listOf(createHistory("hist-1"))),
                    forcedWriteError = StorageWriteError.StorageIoFailure("io failure"),
                )
            val viewModel = createViewModel(storageRepository)
            val effects = mutableListOf<SettingsEffect>()
            val collectJob =
                backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
                    viewModel.effect.collect { effects.add(it) }
                }
            advanceUntilIdle()

            viewModel.onIntent(SettingsIntent.ClickClearHistories)
            viewModel.onIntent(SettingsIntent.ConfirmClearHistories)
            advanceUntilIdle()

            assertFalse(viewModel.uiState.value.isClearingHistories)
            assertNull(viewModel.uiState.value.activeDialog)
            assertEquals(
                listOf(SettingsEffect.ShowSnackbar(UiText.StringResource(R.string.error_storage_io_failure))),
                effects,
            )
            collectJob.cancel()
        }

    @Test
    fun temporaryModeBlocksThemeAndHistoryClearWhileAllowingLanguageAndInfoDialogs() =
        runTest(mainDispatcher) {
            val storageRepository =
                FakeWolStorageRepository(
                    initialSnapshot = AppSnapshot(histories = listOf(createHistory("hist-1"))),
                    initialStorageMode = StorageMode.TEMPORARY,
                )
            val languageRepository = FakeAppLanguageRepository(AppLanguage.SYSTEM)
            val viewModel = createViewModel(storageRepository, languageRepository)
            val effects = mutableListOf<SettingsEffect>()
            val collectJob =
                backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
                    viewModel.effect.collect { effects.add(it) }
                }
            advanceUntilIdle()

            assertTrue(viewModel.uiState.value.isTemporaryMode)
            assertFalse(viewModel.uiState.value.canModifyStorage)
            assertFalse(viewModel.uiState.value.canClearHistories)
            assertEquals(0, viewModel.uiState.value.historyCount)

            viewModel.onIntent(SettingsIntent.ClickThemeSetting)
            viewModel.onIntent(SettingsIntent.SelectThemeMode(ThemeMode.DARK))
            viewModel.onIntent(SettingsIntent.ClickClearHistories)
            viewModel.onIntent(SettingsIntent.ConfirmClearHistories)
            advanceUntilIdle()

            assertNull(viewModel.uiState.value.activeDialog)
            assertEquals(0, storageRepository.updateCallCount)
            assertEquals(
                List(4) {
                    SettingsEffect.ShowSnackbar(
                        UiText.StringResource(R.string.error_blocked_in_temporary_mode),
                    )
                },
                effects,
            )

            viewModel.onIntent(SettingsIntent.ClickLanguageSetting)
            assertEquals(SettingsDialog.LanguageSelection, viewModel.uiState.value.activeDialog)
            viewModel.onIntent(SettingsIntent.SelectAppLanguage(AppLanguage.KOREAN))
            advanceUntilIdle()

            assertEquals(AppLanguage.KOREAN, viewModel.uiState.value.appLanguage)
            assertEquals(1, languageRepository.updateCallCount)

            viewModel.onIntent(SettingsIntent.ClickWolGuide)
            assertEquals(SettingsDialog.WolGuide, viewModel.uiState.value.activeDialog)
            collectJob.cancel()
        }

    @Test
    fun infoDialogsOpenAndDismissCleanly() =
        runTest(mainDispatcher) {
            val viewModel = createViewModel()
            advanceUntilIdle()

            viewModel.onIntent(SettingsIntent.ClickWolGuide)
            assertEquals(SettingsDialog.WolGuide, viewModel.uiState.value.activeDialog)
            viewModel.onIntent(SettingsIntent.DismissDialog)
            assertNull(viewModel.uiState.value.activeDialog)

            viewModel.onIntent(SettingsIntent.ClickPrivacyPolicy)
            assertEquals(SettingsDialog.PrivacyPolicy, viewModel.uiState.value.activeDialog)
            viewModel.onIntent(SettingsIntent.DismissDialog)
            assertNull(viewModel.uiState.value.activeDialog)

            viewModel.onIntent(SettingsIntent.ClickOpenSourceLicenses)
            assertEquals(SettingsDialog.OpenSourceLicenses, viewModel.uiState.value.activeDialog)
            viewModel.onIntent(SettingsIntent.DismissDialog)
            assertNull(viewModel.uiState.value.activeDialog)
        }

    @Test
    fun clearingHistoriesCancellationResetsLoadingStateAndRethrows() =
        runTest(mainDispatcher) {
            val gate = CompletableDeferred<Unit>()
            val storageRepository =
                FakeWolStorageRepository(
                    initialSnapshot = AppSnapshot(histories = listOf(createHistory("hist-1"))),
                    updateGate = gate,
                )
            val viewModel = createViewModel(storageRepository)
            advanceUntilIdle()

            viewModel.onIntent(SettingsIntent.ClickClearHistories)
            viewModel.onIntent(SettingsIntent.ConfirmClearHistories)
            runCurrent()
            assertTrue(viewModel.uiState.value.isClearingHistories)

            gate.completeExceptionally(CancellationException("cancelled"))
            runCurrent()

            assertFalse(viewModel.uiState.value.isClearingHistories)
            assertEquals(SettingsDialog.ClearHistoriesConfirm, viewModel.uiState.value.activeDialog)
        }

    @Test
    fun switchingToTemporaryModeDismissesStorageDialogsAndPreservesNonStorageDialogs() =
        runTest(mainDispatcher) {
            val storageRepository =
                FakeWolStorageRepository(
                    initialSnapshot = AppSnapshot(histories = listOf(createHistory("hist-1"))),
                )
            val viewModel = createViewModel(storageRepository)
            advanceUntilIdle()

            viewModel.onIntent(SettingsIntent.ClickClearHistories)
            assertEquals(SettingsDialog.ClearHistoriesConfirm, viewModel.uiState.value.activeDialog)

            storageRepository.enterTemporaryMode()
            advanceUntilIdle()

            assertTrue(viewModel.uiState.value.isTemporaryMode)
            assertNull(viewModel.uiState.value.activeDialog)

            storageRepository.resetStorage()
            advanceUntilIdle()

            viewModel.onIntent(SettingsIntent.ClickThemeSetting)
            assertEquals(SettingsDialog.ThemeSelection, viewModel.uiState.value.activeDialog)

            storageRepository.enterTemporaryMode()
            advanceUntilIdle()
            assertNull(viewModel.uiState.value.activeDialog)

            viewModel.onIntent(SettingsIntent.ClickLanguageSetting)
            assertEquals(SettingsDialog.LanguageSelection, viewModel.uiState.value.activeDialog)
            viewModel.onIntent(SettingsIntent.ClickWolGuide)
            assertEquals(SettingsDialog.WolGuide, viewModel.uiState.value.activeDialog)
        }

    @Test
    fun rawArticleSectionParserHandlesHeadingsParagraphsAndBlankInput() {
        assertTrue(parseRawArticleSections("   \r\n  ").isEmpty())

        val parsed =
            parseRawArticleSections(
                "## First\r\nLine 1\r\n\r\nLine 2\r\n## Second\r\nOnly line\r\n",
            )
        assertEquals(
            listOf(
                RawArticleSection(title = "First", body = "Line 1\n\nLine 2"),
                RawArticleSection(title = "Second", body = "Only line"),
            ),
            parsed,
        )
    }

    @Test
    fun observesFavoriteCountForExportEnablement() =
        runTest(mainDispatcher) {
            val emptyViewModel = createViewModel(FakeWolStorageRepository())
            advanceUntilIdle()
            assertEquals(0, emptyViewModel.uiState.value.favoriteCount)
            assertFalse(emptyViewModel.uiState.value.canExportFavorites)
            assertTrue(emptyViewModel.uiState.value.canImportFavorites)

            val loadedViewModel =
                createViewModel(
                    FakeWolStorageRepository(
                        initialSnapshot = AppSnapshot(favorites = listOf(createFavorite("fav-1"))),
                    ),
                )
            advanceUntilIdle()
            assertEquals(1, loadedViewModel.uiState.value.favoriteCount)
            assertTrue(loadedViewModel.uiState.value.canExportFavorites)
            assertTrue(loadedViewModel.uiState.value.canImportFavorites)
        }

    @Test
    fun disablingAdsRequiresConfirmationAndEnablingWritesImmediately() =
        runTest(mainDispatcher) {
            val storage = FakeWolStorageRepository()
            val viewModel = createViewModel(storage)
            advanceUntilIdle()

            viewModel.onIntent(SettingsIntent.ToggleAdEnabled(false))
            assertEquals(SettingsDialog.DisableAdsConfirm, viewModel.uiState.value.activeDialog)
            assertTrue(viewModel.uiState.value.isAdEnabled)

            viewModel.onIntent(SettingsIntent.DismissDialog)
            viewModel.onIntent(SettingsIntent.ConfirmDisableAds)
            advanceUntilIdle()
            assertNull(viewModel.uiState.value.activeDialog)
            assertTrue(viewModel.uiState.value.isAdEnabled)
            assertEquals(0, storage.updateCallCount)

            viewModel.onIntent(SettingsIntent.ToggleAdEnabled(false))
            viewModel.onIntent(SettingsIntent.ConfirmDisableAds)
            viewModel.onIntent(SettingsIntent.ConfirmDisableAds)
            advanceUntilIdle()
            assertNull(viewModel.uiState.value.activeDialog)
            assertFalse(viewModel.uiState.value.isAdEnabled)
            assertFalse(storage.currentSnapshot.isAdEnabled)
            assertEquals(1, storage.updateCallCount)

            viewModel.onIntent(SettingsIntent.ToggleAdEnabled(true))
            advanceUntilIdle()
            assertNull(viewModel.uiState.value.activeDialog)
            assertTrue(viewModel.uiState.value.isAdEnabled)
            assertEquals(2, storage.updateCallCount)
        }

    @Test
    fun enteringTemporaryModeClosesAdsConfirmationAndBlocksWrites() =
        runTest(mainDispatcher) {
            val storage = FakeWolStorageRepository()
            val viewModel = createViewModel(storage)
            advanceUntilIdle()

            viewModel.onIntent(SettingsIntent.ToggleAdEnabled(false))
            storage.enterTemporaryMode()
            advanceUntilIdle()
            assertNull(viewModel.uiState.value.activeDialog)
            assertFalse(viewModel.uiState.value.canModifyStorage)

            viewModel.onIntent(SettingsIntent.ToggleAdEnabled(false))
            viewModel.onIntent(SettingsIntent.ConfirmDisableAds)
            advanceUntilIdle()
            assertEquals(0, storage.updateCallCount)
        }

    @Test
    fun failedAdsWriteRetainsObservedValueAndShowsError() =
        runTest(mainDispatcher) {
            val storage = FakeWolStorageRepository(forcedWriteError = StorageWriteError.StorageIoFailure("disk error"))
            val viewModel = createViewModel(storage)
            val effects = mutableListOf<SettingsEffect>()
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
                viewModel.effect.collect { effects.add(it) }
            }
            advanceUntilIdle()

            viewModel.onIntent(SettingsIntent.ToggleAdEnabled(false))
            viewModel.onIntent(SettingsIntent.ConfirmDisableAds)
            advanceUntilIdle()

            assertTrue(viewModel.uiState.value.isAdEnabled)
            assertNull(viewModel.uiState.value.activeDialog)
            assertEquals(
                listOf(SettingsEffect.ShowSnackbar(UiText.StringResource(R.string.error_storage_io_failure))),
                effects,
            )
        }

    private fun createViewModel(
        storageRepository: FakeWolStorageRepository = FakeWolStorageRepository(),
        languageRepository: FakeAppLanguageRepository = FakeAppLanguageRepository(),
    ): SettingsViewModel =
        SettingsViewModel(
            observeAppSnapshotUseCase = ObserveAppSnapshotUseCase(storageRepository),
            observeStorageModeUseCase = ObserveStorageModeUseCase(storageRepository),
            observeAppLanguageUseCase = ObserveAppLanguageUseCase(languageRepository),
            updateThemeModeUseCase = UpdateThemeModeUseCase(storageRepository),
            updateAdEnabledUseCase = UpdateAdEnabledUseCase(storageRepository),
            updateAppLanguageUseCase = UpdateAppLanguageUseCase(languageRepository),
            clearHistoriesUseCase = ClearHistoriesUseCase(storageRepository),
        )

    private fun createFavorite(id: String): Favorite =
        Favorite(
            id = id,
            target =
                WolTarget(
                    macAddress = "AA:BB:CC:DD:EE:FF",
                    host = TargetHost.Broadcast,
                    port = 9,
                ),
            alias = "Home desktop",
            createdAtEpochMillis = 1_000L,
        )

    private fun createHistory(id: String): SendHistory =
        SendHistory(
            id = id,
            target =
                WolTarget(
                    macAddress = "AA:BB:CC:DD:EE:FF",
                    host = TargetHost.Broadcast,
                    port = 9,
                ),
            alias = "Home desktop",
            sentAtEpochMillis = 2_000L,
        )

    private class FakeWolStorageRepository(
        initialSnapshot: AppSnapshot = AppSnapshot(),
        initialStorageMode: StorageMode = StorageMode.PERSISTENT,
        private val forcedWriteError: StorageWriteError? = null,
        private val updateGate: CompletableDeferred<Unit>? = null,
    ) : WolStorageRepository {
        private val _appSnapshot = MutableStateFlow(initialSnapshot)
        private val _storageMode = MutableStateFlow(initialStorageMode)

        val currentSnapshot: AppSnapshot
            get() = _appSnapshot.value

        var updateCallCount: Int = 0
            private set

        override val storageMode: StateFlow<StorageMode> = _storageMode.asStateFlow()
        override val appSnapshot: Flow<AppSnapshot> = _appSnapshot.asStateFlow()

        override suspend fun readSnapshot(): StorageReadResult = StorageReadResult.Success(_appSnapshot.value)

        override suspend fun resetStorage(): StorageWriteResult<AppSnapshot> {
            _storageMode.value = StorageMode.PERSISTENT
            _appSnapshot.value = AppSnapshot()
            return StorageWriteResult.Success(_appSnapshot.value)
        }

        override suspend fun enterTemporaryMode(): AppSnapshot {
            _storageMode.value = StorageMode.TEMPORARY
            return AppSnapshot()
        }

        override suspend fun <T> updateSnapshot(
            transform: (AppSnapshot) -> SnapshotMutation<T>,
        ): StorageWriteResult<T> {
            updateCallCount += 1
            updateGate?.await()
            if (_storageMode.value == StorageMode.TEMPORARY) {
                return StorageWriteResult.Failure(StorageWriteError.BlockedInTemporaryMode)
            }
            forcedWriteError?.let { error ->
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

    private class FakeAppLanguageRepository(
        initialLanguage: AppLanguage = AppLanguage.SYSTEM,
    ) : AppLanguageRepository {
        private val _appLanguage = MutableStateFlow(initialLanguage)

        var updateCallCount: Int = 0
            private set

        override val appLanguage: StateFlow<AppLanguage> = _appLanguage.asStateFlow()

        override suspend fun updateAppLanguage(language: AppLanguage) {
            updateCallCount += 1
            _appLanguage.value = language
        }

        override fun syncAppLanguage() = Unit
    }
}
