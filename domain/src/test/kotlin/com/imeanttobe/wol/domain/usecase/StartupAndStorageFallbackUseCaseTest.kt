package com.imeanttobe.wol.domain.usecase

import com.imeanttobe.wol.domain.fake.FakeFavoriteScheduleScheduler
import com.imeanttobe.wol.domain.fake.FakeWolStorageRepository
import com.imeanttobe.wol.domain.model.AppSnapshot
import com.imeanttobe.wol.domain.model.Favorite
import com.imeanttobe.wol.domain.model.StorageLoadResult
import com.imeanttobe.wol.domain.model.StorageMode
import com.imeanttobe.wol.domain.model.StorageReadResult
import com.imeanttobe.wol.domain.model.StorageWriteError
import com.imeanttobe.wol.domain.model.StorageWriteResult
import com.imeanttobe.wol.domain.model.TargetHost
import com.imeanttobe.wol.domain.model.TemporaryFallbackReason
import com.imeanttobe.wol.domain.model.ThemeMode
import com.imeanttobe.wol.domain.model.WolTarget
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class StartupAndStorageFallbackUseCaseTest {
    @Test
    fun `preloadAppSnapshot succeeds on first attempt without retry`() =
        runTest {
            val snapshot = sampleSnapshot()
            val repository = FakeWolStorageRepository(initialSnapshot = snapshot)
            val useCase = PreloadAppSnapshotUseCase(repository)

            val result = useCase()

            assertEquals(StorageLoadResult.Loaded(snapshot), result)
            assertEquals(1, repository.readCount)
            assertEquals(0, repository.enterTemporaryCount)
            assertEquals(StorageMode.PERSISTENT, repository.storageMode.value)
            assertEquals(snapshot, repository.currentActiveSnapshot)
        }

    @Test
    fun `preloadAppSnapshot retries once after delay when first attempt fails with IoFailure`() =
        runTest {
            val snapshot = sampleSnapshot()
            val repository =
                FakeWolStorageRepository(initialSnapshot = snapshot).apply {
                    readHandler = { attempt ->
                        if (attempt == 1) {
                            StorageReadResult.IoFailure("transient read error")
                        } else {
                            StorageReadResult.Success(snapshot)
                        }
                    }
                }
            val useCase = PreloadAppSnapshotUseCase(repository)

            val result = useCase()

            assertEquals(StorageLoadResult.Loaded(snapshot), result)
            assertEquals(2, repository.readCount)
            assertEquals(0, repository.enterTemporaryCount)
            assertEquals(StorageMode.PERSISTENT, repository.storageMode.value)
            assertEquals(PreloadAppSnapshotUseCase.DEFAULT_RETRY_DELAY_MILLIS, testScheduler.currentTime)
        }

    @Test
    fun `preloadAppSnapshot enters temporary mode with READ_FAILED when both attempts fail with IoFailure`() =
        runTest {
            val snapshot = sampleSnapshot()
            val repository =
                FakeWolStorageRepository(initialSnapshot = snapshot).apply {
                    readHandler = { StorageReadResult.IoFailure("persistent io error") }
                }
            val useCase = PreloadAppSnapshotUseCase(repository)

            val result = useCase()

            assertEquals(
                StorageLoadResult.TemporaryFallback(
                    snapshot = AppSnapshot(),
                    reason = TemporaryFallbackReason.READ_FAILED,
                ),
                result,
            )
            assertEquals(2, repository.readCount)
            assertEquals(1, repository.enterTemporaryCount)
            assertEquals(StorageMode.TEMPORARY, repository.storageMode.value)
            assertEquals(snapshot, repository.currentPersistentSnapshot)
            assertEquals(AppSnapshot(), repository.currentActiveSnapshot)
        }

    @Test
    fun `preloadAppSnapshot enters temporary mode with TIMEOUT when read exceeds 3000ms`() =
        runTest {
            val snapshot = sampleSnapshot()
            val repository =
                FakeWolStorageRepository(initialSnapshot = snapshot).apply {
                    readHandler = {
                        delay(5_000L)
                        StorageReadResult.Success(snapshot)
                    }
                }
            val useCase = PreloadAppSnapshotUseCase(repository)

            val result = useCase()

            assertEquals(
                StorageLoadResult.TemporaryFallback(
                    snapshot = AppSnapshot(),
                    reason = TemporaryFallbackReason.TIMEOUT,
                ),
                result,
            )
            assertEquals(1, repository.readCount)
            assertEquals(1, repository.enterTemporaryCount)
            assertEquals(StorageMode.TEMPORARY, repository.storageMode.value)
            assertEquals(snapshot, repository.currentPersistentSnapshot)
            assertEquals(AppSnapshot(), repository.currentActiveSnapshot)
            assertEquals(PreloadAppSnapshotUseCase.DEFAULT_TIMEOUT_MILLIS, testScheduler.currentTime)
        }

    @Test
    fun `preloadAppSnapshot enters temporary mode with TIMEOUT when retry read exceeds timeout`() =
        runTest {
            val snapshot = sampleSnapshot()
            val repository =
                FakeWolStorageRepository(initialSnapshot = snapshot).apply {
                    readHandler = { attempt ->
                        if (attempt == 1) {
                            StorageReadResult.IoFailure("transient io error")
                        } else {
                            delay(5_000L)
                            StorageReadResult.Success(snapshot)
                        }
                    }
                }
            val useCase = PreloadAppSnapshotUseCase(repository)

            val result = useCase()

            assertEquals(
                StorageLoadResult.TemporaryFallback(
                    snapshot = AppSnapshot(),
                    reason = TemporaryFallbackReason.TIMEOUT,
                ),
                result,
            )
            assertEquals(2, repository.readCount)
            assertEquals(1, repository.enterTemporaryCount)
            assertEquals(StorageMode.TEMPORARY, repository.storageMode.value)
            assertEquals(snapshot, repository.currentPersistentSnapshot)
            assertEquals(PreloadAppSnapshotUseCase.DEFAULT_TIMEOUT_MILLIS, testScheduler.currentTime)
        }

    @Test
    fun `preloadAppSnapshot returns Corrupted without retry when first attempt is Corrupted`() =
        runTest {
            val snapshot = sampleSnapshot()
            val repository =
                FakeWolStorageRepository(initialSnapshot = snapshot).apply {
                    readHandler = { StorageReadResult.Corrupted("invalid json") }
                }
            val useCase = PreloadAppSnapshotUseCase(repository)

            val result = useCase()

            assertEquals(StorageLoadResult.Corrupted("invalid json"), result)
            assertEquals(1, repository.readCount)
            assertEquals(0, repository.enterTemporaryCount)
            assertEquals(StorageMode.PERSISTENT, repository.storageMode.value)
            assertEquals(snapshot, repository.currentPersistentSnapshot)
        }

    @Test
    fun `preloadAppSnapshot returns Corrupted when IoFailure is followed by Corrupted on retry`() =
        runTest {
            val snapshot = sampleSnapshot()
            val repository =
                FakeWolStorageRepository(initialSnapshot = snapshot).apply {
                    readHandler = { attempt ->
                        if (attempt == 1) {
                            StorageReadResult.IoFailure("transient io error")
                        } else {
                            StorageReadResult.Corrupted("corrupt payload")
                        }
                    }
                }
            val useCase = PreloadAppSnapshotUseCase(repository)

            val result = useCase()

            assertEquals(StorageLoadResult.Corrupted("corrupt payload"), result)
            assertEquals(2, repository.readCount)
            assertEquals(0, repository.enterTemporaryCount)
            assertEquals(StorageMode.PERSISTENT, repository.storageMode.value)
            assertEquals(snapshot, repository.currentPersistentSnapshot)
        }

    @Test
    fun `preloadAppSnapshot propagates external CancellationException without entering temporary mode`() =
        runTest {
            val snapshot = sampleSnapshot()
            val readStarted = CompletableDeferred<Unit>()
            val repository =
                FakeWolStorageRepository(initialSnapshot = snapshot).apply {
                    readHandler = {
                        readStarted.complete(Unit)
                        awaitCancellation()
                    }
                }
            val useCase = PreloadAppSnapshotUseCase(repository)
            var caughtCancellation: CancellationException? = null

            val job =
                launch {
                    try {
                        useCase()
                    } catch (e: CancellationException) {
                        caughtCancellation = e
                        throw e
                    }
                }

            readStarted.await()
            job.cancelAndJoin()

            assertNotNull(caughtCancellation)
            assertFalse(caughtCancellation is TimeoutCancellationException)
            assertTrue(job.isCancelled)
            assertEquals(1, repository.readCount)
            assertEquals(0, repository.enterTemporaryCount)
            assertEquals(StorageMode.PERSISTENT, repository.storageMode.value)
            assertEquals(snapshot, repository.currentPersistentSnapshot)
        }

    @Test
    fun `resetStorage resets snapshot to default and restores PERSISTENT mode`() =
        runTest {
            val snapshot = sampleSnapshot()
            val repository =
                FakeWolStorageRepository(
                    initialSnapshot = snapshot,
                    initialMode = StorageMode.TEMPORARY,
                )
            val scheduler = FakeFavoriteScheduleScheduler()
            val useCase = ResetStorageUseCase(repository, scheduler)

            val result = useCase()

            assertEquals(StorageWriteResult.Success(AppSnapshot()), result)
            assertEquals(1, repository.resetCount)
            assertEquals(1, scheduler.cancelAllCount)
            assertEquals(StorageMode.PERSISTENT, repository.storageMode.value)
            assertEquals(AppSnapshot(), repository.currentPersistentSnapshot)
            assertEquals(AppSnapshot(), repository.currentActiveSnapshot)
        }

    @Test
    fun `resetStorage returns failure without altering persistent snapshot or mode when reset fails`() =
        runTest {
            val snapshot = sampleSnapshot()
            val error = StorageWriteError.StorageIoFailure("reset failed")
            val repository =
                FakeWolStorageRepository(
                    initialSnapshot = snapshot,
                    initialMode = StorageMode.TEMPORARY,
                ).apply {
                    nextResetFailure = error
                }
            val scheduler = FakeFavoriteScheduleScheduler()
            val useCase = ResetStorageUseCase(repository, scheduler)

            val result = useCase()

            assertEquals(StorageWriteResult.Failure(error), result)
            assertEquals(1, repository.resetCount)
            assertEquals(0, scheduler.cancelAllCount)
            assertEquals(StorageMode.TEMPORARY, repository.storageMode.value)
            assertEquals(snapshot, repository.currentPersistentSnapshot)
        }

    @Test
    fun `enterTemporaryMode switches to TEMPORARY without modifying persistent snapshot and returns empty snapshot`() =
        runTest {
            val snapshot = sampleSnapshot()
            val repository =
                FakeWolStorageRepository(
                    initialSnapshot = snapshot,
                    initialMode = StorageMode.PERSISTENT,
                )
            val useCase = EnterTemporaryModeUseCase(repository)

            val result = useCase()

            assertEquals(AppSnapshot(), result)
            assertEquals(1, repository.enterTemporaryCount)
            assertEquals(StorageMode.TEMPORARY, repository.storageMode.value)
            assertEquals(snapshot, repository.currentPersistentSnapshot)
            assertEquals(AppSnapshot(), repository.currentActiveSnapshot)
        }

    @Test
    fun `observeAppSnapshot emits initial and updated snapshots across mutations and mode changes`() =
        runTest {
            val initialSnapshot = sampleSnapshot()
            val repository = FakeWolStorageRepository(initialSnapshot = initialSnapshot)
            val observeAppSnapshot = ObserveAppSnapshotUseCase(repository)
            val updateThemeMode = UpdateThemeModeUseCase(repository)
            val enterTemporaryMode = EnterTemporaryModeUseCase(repository)
            val resetStorage = ResetStorageUseCase(repository, FakeFavoriteScheduleScheduler())

            val emitted = mutableListOf<AppSnapshot>()
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
                observeAppSnapshot().collect { emitted.add(it) }
            }

            updateThemeMode(ThemeMode.DARK)
            enterTemporaryMode()
            resetStorage()
            updateThemeMode(ThemeMode.LIGHT)

            assertEquals(
                listOf(
                    initialSnapshot,
                    initialSnapshot.copy(themeMode = ThemeMode.DARK),
                    AppSnapshot(),
                    AppSnapshot(themeMode = ThemeMode.LIGHT),
                ),
                emitted,
            )
        }

    @Test
    fun `observeStorageMode emits initial and updated storage modes`() =
        runTest {
            val repository = FakeWolStorageRepository(initialMode = StorageMode.PERSISTENT)
            val observeStorageMode = ObserveStorageModeUseCase(repository)
            val enterTemporaryMode = EnterTemporaryModeUseCase(repository)
            val resetStorage = ResetStorageUseCase(repository, FakeFavoriteScheduleScheduler())

            val emitted = mutableListOf<StorageMode>()
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
                observeStorageMode().collect { emitted.add(it) }
            }

            enterTemporaryMode()
            resetStorage()

            assertEquals(
                listOf(
                    StorageMode.PERSISTENT,
                    StorageMode.TEMPORARY,
                    StorageMode.PERSISTENT,
                ),
                emitted,
            )
        }

    private fun sampleSnapshot(): AppSnapshot =
        AppSnapshot(
            favorites =
                listOf(
                    Favorite(
                        id = "fav-1",
                        target =
                            WolTarget(
                                macAddress = "AA:BB:CC:DD:EE:FF",
                                host = TargetHost.Ipv4("192.168.0.255"),
                                port = 9,
                            ),
                        alias = "Desktop",
                        createdAtEpochMillis = 1_000L,
                    ),
                ),
            selectedFavoriteId = "fav-1",
            themeMode = ThemeMode.SYSTEM,
        )
}
