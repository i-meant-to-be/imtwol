package com.imeanttobe.wol

import com.imeanttobe.wol.domain.model.AppLanguage
import com.imeanttobe.wol.domain.model.AppSnapshot
import com.imeanttobe.wol.domain.model.SnapshotMutation
import com.imeanttobe.wol.domain.model.StorageMode
import com.imeanttobe.wol.domain.model.StorageReadResult
import com.imeanttobe.wol.domain.model.StorageWriteResult
import com.imeanttobe.wol.domain.model.ThemeMode
import com.imeanttobe.wol.domain.repository.AppLanguageRepository
import com.imeanttobe.wol.domain.repository.WolStorageRepository
import com.imeanttobe.wol.domain.usecase.ObserveAppSnapshotUseCase
import com.imeanttobe.wol.domain.usecase.ObserveStorageModeUseCase
import com.imeanttobe.wol.domain.usecase.SyncAppLanguageUseCase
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
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModelTest {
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
    fun themeModeDefaultsToSystemAndReflectsSnapshotChanges() =
        runTest(mainDispatcher) {
            val storageRepository = FakeWolStorageRepository()
            val languageRepository = FakeAppLanguageRepository()
            val viewModel =
                MainViewModel(
                    observeAppSnapshotUseCase = ObserveAppSnapshotUseCase(storageRepository),
                    observeStorageModeUseCase = ObserveStorageModeUseCase(storageRepository),
                    syncAppLanguageUseCase = SyncAppLanguageUseCase(languageRepository),
                )

            assertEquals(ThemeMode.SYSTEM, viewModel.themeMode.value)

            val collected = mutableListOf<ThemeMode>()
            val collectJob =
                backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
                    viewModel.themeMode.collect { collected.add(it) }
                }
            advanceUntilIdle()

            storageRepository.emitSnapshot(AppSnapshot(themeMode = ThemeMode.DARK))
            advanceUntilIdle()
            assertEquals(ThemeMode.DARK, viewModel.themeMode.value)

            storageRepository.emitSnapshot(AppSnapshot(themeMode = ThemeMode.DARK, selectedFavoriteId = "fav-1"))
            advanceUntilIdle()

            storageRepository.emitSnapshot(AppSnapshot(themeMode = ThemeMode.LIGHT))
            advanceUntilIdle()
            assertEquals(ThemeMode.LIGHT, viewModel.themeMode.value)

            assertEquals(listOf(ThemeMode.SYSTEM, ThemeMode.DARK, ThemeMode.LIGHT), collected)
            collectJob.cancel()
        }

    @Test
    fun isAdsAllowedByAppRequiresAdEnabledAndPersistentStorageMode() =
        runTest(mainDispatcher) {
            val storageRepository = FakeWolStorageRepository()
            val languageRepository = FakeAppLanguageRepository()
            val viewModel =
                MainViewModel(
                    observeAppSnapshotUseCase = ObserveAppSnapshotUseCase(storageRepository),
                    observeStorageModeUseCase = ObserveStorageModeUseCase(storageRepository),
                    syncAppLanguageUseCase = SyncAppLanguageUseCase(languageRepository),
                )

            assertEquals(false, viewModel.isAdsAllowedByApp.value)

            val collected = mutableListOf<Boolean>()
            val collectJob =
                backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
                    viewModel.isAdsAllowedByApp.collect { collected.add(it) }
                }
            advanceUntilIdle()
            assertEquals(true, viewModel.isAdsAllowedByApp.value)

            storageRepository.emitSnapshot(AppSnapshot(isAdEnabled = false))
            advanceUntilIdle()
            assertEquals(false, viewModel.isAdsAllowedByApp.value)

            storageRepository.emitSnapshot(AppSnapshot(isAdEnabled = true))
            advanceUntilIdle()
            assertEquals(true, viewModel.isAdsAllowedByApp.value)

            storageRepository.emitStorageMode(StorageMode.TEMPORARY)
            advanceUntilIdle()
            assertEquals(false, viewModel.isAdsAllowedByApp.value)

            storageRepository.emitStorageMode(StorageMode.PERSISTENT)
            advanceUntilIdle()
            assertEquals(true, viewModel.isAdsAllowedByApp.value)

            assertEquals(listOf(false, true, false, true, false, true), collected)
            collectJob.cancel()
        }

    @Test
    fun syncAppLanguageDelegatesToSyncUseCase() =
        runTest(mainDispatcher) {
            val storageRepository = FakeWolStorageRepository()
            val languageRepository = FakeAppLanguageRepository()
            val viewModel =
                MainViewModel(
                    observeAppSnapshotUseCase = ObserveAppSnapshotUseCase(storageRepository),
                    observeStorageModeUseCase = ObserveStorageModeUseCase(storageRepository),
                    syncAppLanguageUseCase = SyncAppLanguageUseCase(languageRepository),
                )

            viewModel.syncAppLanguage()
            viewModel.syncAppLanguage()

            assertEquals(2, languageRepository.syncCount)
        }

    private class FakeAppLanguageRepository : AppLanguageRepository {
        private val _appLanguage = MutableStateFlow(AppLanguage.SYSTEM)
        override val appLanguage: StateFlow<AppLanguage> = _appLanguage.asStateFlow()

        var syncCount: Int = 0

        override suspend fun updateAppLanguage(language: AppLanguage) {
            _appLanguage.value = language
        }

        override fun syncAppLanguage() {
            syncCount += 1
        }
    }

    private class FakeWolStorageRepository : WolStorageRepository {
        private val snapshots = MutableStateFlow(AppSnapshot())
        private val _storageMode = MutableStateFlow(StorageMode.PERSISTENT)

        override val appSnapshot: Flow<AppSnapshot> = snapshots
        override val storageMode: StateFlow<StorageMode> = _storageMode.asStateFlow()

        fun emitSnapshot(snapshot: AppSnapshot) {
            snapshots.value = snapshot
        }

        fun emitStorageMode(mode: StorageMode) {
            _storageMode.value = mode
        }

        override suspend fun readSnapshot(): StorageReadResult = StorageReadResult.Success(snapshots.value)

        override suspend fun resetStorage(): StorageWriteResult<AppSnapshot> = StorageWriteResult.Success(AppSnapshot())

        override suspend fun enterTemporaryMode(): AppSnapshot = AppSnapshot()

        override suspend fun <T> updateSnapshot(
            transform: (AppSnapshot) -> SnapshotMutation<T>,
        ): StorageWriteResult<T> = throw UnsupportedOperationException("Not needed in MainViewModelTest")
    }
}
