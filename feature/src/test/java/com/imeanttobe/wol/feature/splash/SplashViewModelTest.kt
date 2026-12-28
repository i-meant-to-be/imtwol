package com.imeanttobe.wol.feature.splash

import com.imeanttobe.wol.domain.model.AppSnapshot
import com.imeanttobe.wol.domain.model.Favorite
import com.imeanttobe.wol.domain.model.SnapshotMutation
import com.imeanttobe.wol.domain.model.StorageMode
import com.imeanttobe.wol.domain.model.StorageReadResult
import com.imeanttobe.wol.domain.model.StorageWriteError
import com.imeanttobe.wol.domain.model.StorageWriteResult
import com.imeanttobe.wol.domain.repository.FavoriteScheduleScheduler
import com.imeanttobe.wol.domain.repository.WolStorageRepository
import com.imeanttobe.wol.domain.usecase.EnterTemporaryModeUseCase
import com.imeanttobe.wol.domain.usecase.PreloadAppSnapshotUseCase
import com.imeanttobe.wol.domain.usecase.ResetStorageUseCase
import com.imeanttobe.wol.feature.R
import com.imeanttobe.wol.feature.common.UiText
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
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
class SplashViewModelTest {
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
    fun preloadSucceededFastWaitsAtLeastMinSplashDurationBeforeNavigating() =
        runTest(mainDispatcher) {
            val repository =
                FakeWolStorageRepository(
                    readHandler = {
                        delay(100L)
                        StorageReadResult.Success(AppSnapshot())
                    },
                )
            val viewModel = createViewModel(repository)
            val effects = mutableListOf<SplashEffect>()
            val collectJob =
                backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
                    viewModel.effect.collect { effects.add(it) }
                }

            runCurrent()
            assertTrue(viewModel.uiState.value.isLoading)
            assertFalse(viewModel.uiState.value.isReadyForMain)

            advanceTimeBy(SplashViewModel.MIN_SPLASH_DURATION_MILLIS - 1L)
            runCurrent()
            assertTrue(viewModel.uiState.value.isLoading)
            assertFalse(viewModel.uiState.value.isReadyForMain)
            assertTrue(effects.isEmpty())

            advanceTimeBy(1L)
            runCurrent()

            assertFalse(viewModel.uiState.value.isLoading)
            assertTrue(viewModel.uiState.value.isReadyForMain)
            assertFalse(viewModel.uiState.value.isCorruptionDialogVisible)
            assertEquals(listOf(SplashEffect.NavigateToMain(initialSnackbarMessage = null)), effects)

            collectJob.cancel()
        }

    @Test
    fun preloadLongerThanMinSplashDurationNavigatesImmediatelyAfterLoadCompletes() =
        runTest(mainDispatcher) {
            val repository =
                FakeWolStorageRepository(
                    readHandler = {
                        delay(1_500L)
                        StorageReadResult.Success(AppSnapshot())
                    },
                )
            val viewModel = createViewModel(repository)
            val effects = mutableListOf<SplashEffect>()
            val collectJob =
                backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
                    viewModel.effect.collect { effects.add(it) }
                }

            advanceTimeBy(SplashViewModel.MIN_SPLASH_DURATION_MILLIS)
            runCurrent()
            assertTrue(viewModel.uiState.value.isLoading)
            assertFalse(viewModel.uiState.value.isReadyForMain)
            assertTrue(effects.isEmpty())

            advanceTimeBy(500L)
            runCurrent()
            assertFalse(viewModel.uiState.value.isLoading)
            assertTrue(viewModel.uiState.value.isReadyForMain)
            assertEquals(listOf(SplashEffect.NavigateToMain(initialSnackbarMessage = null)), effects)

            collectJob.cancel()
        }

    @Test
    fun preloadTimeoutEntersTemporaryModeAndNavigatesWithTimeoutNotice() =
        runTest(mainDispatcher) {
            val repository =
                FakeWolStorageRepository(
                    readHandler = {
                        delay(5_000L)
                        StorageReadResult.Success(AppSnapshot())
                    },
                )
            val viewModel = createViewModel(repository)
            val effects = mutableListOf<SplashEffect>()
            val collectJob =
                backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
                    viewModel.effect.collect { effects.add(it) }
                }

            runCurrent()
            assertTrue(viewModel.uiState.value.isLoading)
            assertFalse(viewModel.uiState.value.isReadyForMain)

            advanceTimeBy(PreloadAppSnapshotUseCase.DEFAULT_TIMEOUT_MILLIS - 1L)
            runCurrent()
            assertTrue(viewModel.uiState.value.isLoading)
            assertFalse(viewModel.uiState.value.isReadyForMain)
            assertTrue(effects.isEmpty())

            advanceTimeBy(1L)
            runCurrent()

            assertEquals(StorageMode.TEMPORARY, repository.storageMode.value)
            assertEquals(1, repository.enterTemporaryCount)
            assertFalse(viewModel.uiState.value.isLoading)
            assertTrue(viewModel.uiState.value.isReadyForMain)
            assertFalse(viewModel.uiState.value.isCorruptionDialogVisible)
            assertEquals(
                listOf(
                    SplashEffect.NavigateToMain(
                        initialSnackbarMessage = UiText.StringResource(R.string.fallback_temporary_mode_timeout),
                    ),
                ),
                effects,
            )

            collectJob.cancel()
        }

    @Test
    fun preloadRepeatedIoFailureEntersTemporaryModeAndNavigatesWithReadFailedNotice() =
        runTest(mainDispatcher) {
            val repository =
                FakeWolStorageRepository(
                    readHandler = { StorageReadResult.IoFailure("disk unavailable") },
                )
            val viewModel = createViewModel(repository)
            val effects = mutableListOf<SplashEffect>()
            val collectJob =
                backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
                    viewModel.effect.collect { effects.add(it) }
                }

            advanceUntilIdle()

            assertEquals(2, repository.readCount)
            assertEquals(StorageMode.TEMPORARY, repository.storageMode.value)
            assertEquals(1, repository.enterTemporaryCount)
            assertFalse(viewModel.uiState.value.isLoading)
            assertTrue(viewModel.uiState.value.isReadyForMain)
            assertEquals(
                listOf(
                    SplashEffect.NavigateToMain(
                        initialSnackbarMessage = UiText.StringResource(R.string.fallback_temporary_mode_read_failed),
                    ),
                ),
                effects,
            )

            collectJob.cancel()
        }

    @Test
    fun preloadCorruptedShowsRecoveryDialogWithoutNavigating() =
        runTest(mainDispatcher) {
            val repository =
                FakeWolStorageRepository(
                    readHandler = { StorageReadResult.Corrupted("invalid json") },
                )
            val viewModel = createViewModel(repository)
            val effects = mutableListOf<SplashEffect>()
            val collectJob =
                backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
                    viewModel.effect.collect { effects.add(it) }
                }

            advanceUntilIdle()

            assertFalse(viewModel.uiState.value.isLoading)
            assertFalse(viewModel.uiState.value.isReadyForMain)
            assertTrue(viewModel.uiState.value.isCorruptionDialogVisible)
            assertFalse(viewModel.uiState.value.isProcessingRecovery)
            assertNull(viewModel.uiState.value.recoveryErrorMessage)
            assertTrue(effects.isEmpty())

            collectJob.cancel()
        }

    @Test
    fun clickResetStorageOnCorruptedResetsAndNavigatesToMain() =
        runTest(mainDispatcher) {
            val repository =
                FakeWolStorageRepository(
                    readHandler = { StorageReadResult.Corrupted("invalid json") },
                )
            val viewModel = createViewModel(repository)
            val effects = mutableListOf<SplashEffect>()
            val collectJob =
                backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
                    viewModel.effect.collect { effects.add(it) }
                }

            advanceUntilIdle()
            viewModel.onIntent(SplashIntent.ClickResetStorage)
            advanceUntilIdle()

            assertEquals(1, repository.resetCount)
            assertEquals(StorageMode.PERSISTENT, repository.storageMode.value)
            assertTrue(viewModel.uiState.value.isReadyForMain)
            assertFalse(viewModel.uiState.value.isCorruptionDialogVisible)
            assertFalse(viewModel.uiState.value.isProcessingRecovery)
            assertNull(viewModel.uiState.value.recoveryErrorMessage)
            assertEquals(listOf(SplashEffect.NavigateToMain(initialSnackbarMessage = null)), effects)

            collectJob.cancel()
        }

    @Test
    fun clickResetStorageFailureKeepsDialogOpenWithErrorMessage() =
        runTest(mainDispatcher) {
            val repository =
                FakeWolStorageRepository(
                    readHandler = { StorageReadResult.Corrupted("invalid json") },
                    resetHandler = {
                        StorageWriteResult.Failure(StorageWriteError.StorageIoFailure("cannot delete file"))
                    },
                )
            val viewModel = createViewModel(repository)
            val effects = mutableListOf<SplashEffect>()
            val collectJob =
                backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
                    viewModel.effect.collect { effects.add(it) }
                }

            advanceUntilIdle()
            viewModel.onIntent(SplashIntent.ClickResetStorage)
            advanceUntilIdle()

            assertEquals(1, repository.resetCount)
            assertFalse(viewModel.uiState.value.isReadyForMain)
            assertTrue(viewModel.uiState.value.isCorruptionDialogVisible)
            assertFalse(viewModel.uiState.value.isProcessingRecovery)
            assertEquals(
                UiText.StringResource(R.string.splash_error_reset_failed),
                viewModel.uiState.value.recoveryErrorMessage,
            )
            assertTrue(effects.isEmpty())

            collectJob.cancel()
        }

    @Test
    fun clickContinueTemporaryModeEntersTemporaryModeAndNavigatesWithCorruptedNotice() =
        runTest(mainDispatcher) {
            val repository =
                FakeWolStorageRepository(
                    readHandler = { StorageReadResult.Corrupted("invalid json") },
                )
            val viewModel = createViewModel(repository)
            val effects = mutableListOf<SplashEffect>()
            val collectJob =
                backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
                    viewModel.effect.collect { effects.add(it) }
                }

            advanceUntilIdle()
            viewModel.onIntent(SplashIntent.ClickContinueTemporaryMode)
            advanceUntilIdle()

            assertEquals(1, repository.enterTemporaryCount)
            assertEquals(StorageMode.TEMPORARY, repository.storageMode.value)
            assertTrue(viewModel.uiState.value.isReadyForMain)
            assertFalse(viewModel.uiState.value.isCorruptionDialogVisible)
            assertFalse(viewModel.uiState.value.isProcessingRecovery)
            assertEquals(
                listOf(
                    SplashEffect.NavigateToMain(
                        initialSnackbarMessage = UiText.StringResource(R.string.fallback_temporary_mode_corrupted),
                    ),
                ),
                effects,
            )

            collectJob.cancel()
        }

    @Test
    fun recoveryActionsIgnoreDuplicateClicksWhileProcessing() =
        runTest(mainDispatcher) {
            val pendingReset = CompletableDeferred<StorageWriteResult<AppSnapshot>>()
            val repository =
                FakeWolStorageRepository(
                    readHandler = { StorageReadResult.Corrupted("invalid json") },
                    resetHandler = { pendingReset.await() },
                )
            val viewModel = createViewModel(repository)
            val effects = mutableListOf<SplashEffect>()
            val collectJob =
                backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
                    viewModel.effect.collect { effects.add(it) }
                }

            advanceUntilIdle()
            viewModel.onIntent(SplashIntent.ClickResetStorage)
            assertTrue(viewModel.uiState.value.isProcessingRecovery)

            viewModel.onIntent(SplashIntent.ClickResetStorage)
            viewModel.onIntent(SplashIntent.ClickContinueTemporaryMode)
            runCurrent()

            assertEquals(1, repository.resetCount)
            assertEquals(0, repository.enterTemporaryCount)
            assertTrue(effects.isEmpty())

            pendingReset.complete(StorageWriteResult.Success(AppSnapshot()))
            advanceUntilIdle()

            assertEquals(1, repository.resetCount)
            assertEquals(0, repository.enterTemporaryCount)
            assertTrue(viewModel.uiState.value.isReadyForMain)
            assertEquals(listOf(SplashEffect.NavigateToMain(initialSnackbarMessage = null)), effects)

            collectJob.cancel()
        }

    private fun createViewModel(repository: WolStorageRepository): SplashViewModel =
        SplashViewModel(
            preloadAppSnapshotUseCase = PreloadAppSnapshotUseCase(repository),
            resetStorageUseCase = ResetStorageUseCase(repository, NoOpFavoriteScheduleScheduler),
            enterTemporaryModeUseCase = EnterTemporaryModeUseCase(repository),
        )

    private object NoOpFavoriteScheduleScheduler : FavoriteScheduleScheduler {
        override fun canScheduleExactAlarms(): Boolean = false

        override suspend fun schedule(favorite: Favorite) = Unit

        override suspend fun cancel(favoriteId: String) = Unit

        override suspend fun syncAll(favorites: List<Favorite>) = Unit

        override suspend fun cancelAll() = Unit
    }

    private class FakeWolStorageRepository(
        private val readHandler: suspend (attempt: Int) -> StorageReadResult = {
            StorageReadResult.Success(AppSnapshot())
        },
        private val resetHandler: suspend () -> StorageWriteResult<AppSnapshot> = {
            StorageWriteResult.Success(AppSnapshot())
        },
    ) : WolStorageRepository {
        private val _appSnapshot = MutableStateFlow(AppSnapshot())
        private val _storageMode = MutableStateFlow(StorageMode.PERSISTENT)

        override val appSnapshot: Flow<AppSnapshot> = _appSnapshot
        override val storageMode: StateFlow<StorageMode> = _storageMode.asStateFlow()

        var readCount: Int = 0
            private set
        var resetCount: Int = 0
            private set
        var enterTemporaryCount: Int = 0
            private set

        override suspend fun readSnapshot(): StorageReadResult {
            readCount += 1
            return readHandler(readCount)
        }

        override suspend fun resetStorage(): StorageWriteResult<AppSnapshot> {
            resetCount += 1
            val result = resetHandler()
            if (result is StorageWriteResult.Success) {
                _storageMode.value = StorageMode.PERSISTENT
                _appSnapshot.value = result.value
            }
            return result
        }

        override suspend fun enterTemporaryMode(): AppSnapshot {
            enterTemporaryCount += 1
            _storageMode.value = StorageMode.TEMPORARY
            _appSnapshot.value = AppSnapshot()
            return AppSnapshot()
        }

        override suspend fun <T> updateSnapshot(
            transform: (AppSnapshot) -> SnapshotMutation<T>,
        ): StorageWriteResult<T> = throw UnsupportedOperationException("Not used in SplashViewModelTest")
    }
}
