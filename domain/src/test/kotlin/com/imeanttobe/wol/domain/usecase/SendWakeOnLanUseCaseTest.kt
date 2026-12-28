package com.imeanttobe.wol.domain.usecase

import com.imeanttobe.wol.domain.fake.FakeWolPacketRepository
import com.imeanttobe.wol.domain.fake.FakeWolStorageRepository
import com.imeanttobe.wol.domain.model.AppSnapshot
import com.imeanttobe.wol.domain.model.Favorite
import com.imeanttobe.wol.domain.model.FavoriteSchedule
import com.imeanttobe.wol.domain.model.HostValidationError
import com.imeanttobe.wol.domain.model.MacValidationError
import com.imeanttobe.wol.domain.model.PortValidationError
import com.imeanttobe.wol.domain.model.SendHistory
import com.imeanttobe.wol.domain.model.StorageMode
import com.imeanttobe.wol.domain.model.StorageWriteError
import com.imeanttobe.wol.domain.model.TargetHost
import com.imeanttobe.wol.domain.model.WolInputErrors
import com.imeanttobe.wol.domain.model.WolSendFailureReason
import com.imeanttobe.wol.domain.model.WolSendResult
import com.imeanttobe.wol.domain.model.WolTarget
import com.imeanttobe.wol.domain.model.WolTargetInput
import com.imeanttobe.wol.domain.validator.WolTargetValidator
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SendWakeOnLanUseCaseTest {
    @Test
    fun `invalid input returns ValidationFailed without calling packet or storage repositories`() =
        runTest {
            val packetRepository = FakeWolPacketRepository()
            val storageRepository = FakeWolStorageRepository()
            val useCase = createUseCase(packetRepository, storageRepository)

            val result =
                useCase(
                    input =
                        WolTargetInput(
                            macAddress = "invalid-mac",
                            host = "http://invalid host",
                            port = "70000",
                            alias = "My PC",
                        ),
                    saveToFavorite = true,
                )

            assertEquals(
                SendWakeOnLanResult.ValidationFailed(
                    WolInputErrors(
                        macError = MacValidationError.INVALID_FORMAT,
                        hostError = HostValidationError.INVALID_FORMAT,
                        portError = PortValidationError.OUT_OF_RANGE,
                    ),
                ),
                result,
            )
            assertTrue(packetRepository.sentTargets.isEmpty())
            assertEquals(0, storageRepository.updateCount)
        }

    @Test
    fun `packet send failure returns SendFailed without updating histories or favorites`() =
        runTest {
            val initialTarget = target(mac = "AA:BB:CC:DD:EE:01")
            val initialSnapshot =
                AppSnapshot(
                    favorites = listOf(favorite(id = "fav-1", target = initialTarget, alias = "Existing")),
                    histories =
                        listOf(
                            history(id = "hist-1", target = initialTarget, alias = "Existing", sentAt = 100L),
                        ),
                    selectedFavoriteId = "fav-1",
                )
            val reasons =
                listOf(
                    WolSendFailureReason.NoNetwork,
                    WolSendFailureReason.LocalNetworkUnavailable,
                    WolSendFailureReason.LocalNetworkPermissionRequired,
                    WolSendFailureReason.BroadcastPermissionDenied,
                    WolSendFailureReason.InvalidAddress,
                    WolSendFailureReason.UnknownHost,
                    WolSendFailureReason.SendFailed("socket failure"),
                )

            reasons.forEach { reason ->
                val packetRepository =
                    FakeWolPacketRepository(
                        nextResult = WolSendResult.Failure(reason),
                    )
                val storageRepository = FakeWolStorageRepository(initialSnapshot = initialSnapshot)
                val useCase = createUseCase(packetRepository, storageRepository)

                val directResult =
                    useCase(
                        input = WolTargetInput(macAddress = initialTarget.macAddress, alias = "Updated"),
                        saveToFavorite = true,
                    )
                val resendResult = useCase(target = initialTarget, alias = "Updated")

                assertEquals(SendWakeOnLanResult.SendFailed(reason), directResult)
                assertEquals(SendWakeOnLanResult.SendFailed(reason), resendResult)
                assertEquals(0, storageRepository.updateCount)
                assertEquals(initialSnapshot, storageRepository.currentPersistentSnapshot)
            }
        }

    @Test
    fun `direct send success records history with normalized target, trimmed alias, and timestamp`() =
        runTest {
            val packetRepository = FakeWolPacketRepository(nextResult = WolSendResult.Success)
            val storageRepository = FakeWolStorageRepository()
            val useCase =
                createUseCase(
                    packetRepository = packetRepository,
                    storageRepository = storageRepository,
                    nowEpochMillis = { 1_000L },
                    generateId = { "hist-1" },
                )

            val result =
                useCase(
                    input =
                        WolTargetInput(
                            macAddress = "aa-bb-cc-dd-ee-ff",
                            host = "  MyPC.DuckDNS.ORG ",
                            port = " 7 ",
                            alias = "  Office Desktop  ",
                        ),
                )

            val expectedTarget =
                WolTarget(
                    macAddress = "AA:BB:CC:DD:EE:FF",
                    host = TargetHost.Domain("mypc.duckdns.org"),
                    port = 7,
                )
            assertEquals(
                SendWakeOnLanResult.Sent(target = expectedTarget),
                result,
            )
            assertEquals(listOf(expectedTarget), packetRepository.sentTargets)
            assertEquals(
                listOf(
                    SendHistory(
                        id = "hist-1",
                        target = expectedTarget,
                        alias = "Office Desktop",
                        sentAtEpochMillis = 1_000L,
                    ),
                ),
                storageRepository.currentPersistentSnapshot.histories,
            )
        }

    @Test
    fun `direct send merges same target in histories to top and preserves alias when blank`() =
        runTest {
            val targetA = target(mac = "AA:BB:CC:DD:EE:01")
            val targetB = target(mac = "AA:BB:CC:DD:EE:02")
            val initialSnapshot =
                AppSnapshot(
                    histories =
                        listOf(
                            history(id = "hist-b", target = targetB, alias = "Second PC", sentAt = 200L),
                            history(id = "hist-a", target = targetA, alias = "First PC", sentAt = 100L),
                        ),
                )
            val packetRepository = FakeWolPacketRepository()
            val storageRepository = FakeWolStorageRepository(initialSnapshot = initialSnapshot)
            var now = 300L
            val useCase =
                createUseCase(
                    packetRepository = packetRepository,
                    storageRepository = storageRepository,
                    nowEpochMillis = { now },
                )

            useCase(
                input = WolTargetInput(macAddress = "aa-bb-cc-dd-ee-01", alias = "   "),
            )

            assertEquals(
                listOf(
                    history(id = "hist-a", target = targetA, alias = "First PC", sentAt = 300L),
                    history(id = "hist-b", target = targetB, alias = "Second PC", sentAt = 200L),
                ),
                storageRepository.currentPersistentSnapshot.histories,
            )

            now = 400L
            useCase(
                input = WolTargetInput(macAddress = "aa:bb:cc:dd:ee:02", alias = "  Renamed Second PC  "),
            )

            assertEquals(
                listOf(
                    history(id = "hist-b", target = targetB, alias = "Renamed Second PC", sentAt = 400L),
                    history(id = "hist-a", target = targetA, alias = "First PC", sentAt = 300L),
                ),
                storageRepository.currentPersistentSnapshot.histories,
            )
        }

    @Test
    fun `direct send drops oldest history when exceeding 100 distinct targets`() =
        runTest {
            val existingHistories =
                (1..AppSnapshot.MAX_HISTORIES)
                    .map { index ->
                        history(
                            id = "hist-$index",
                            target = indexedTarget(index),
                            alias = "PC $index",
                            sentAt = index.toLong(),
                        )
                    }.reversed()
            val packetRepository = FakeWolPacketRepository()
            val storageRepository =
                FakeWolStorageRepository(
                    initialSnapshot = AppSnapshot(histories = existingHistories),
                )
            val useCase =
                createUseCase(
                    packetRepository = packetRepository,
                    storageRepository = storageRepository,
                    nowEpochMillis = { 101L },
                    generateId = { "hist-101" },
                )

            val newTarget = indexedTarget(101)
            useCase(
                input =
                    WolTargetInput(
                        macAddress = newTarget.macAddress,
                        alias = "PC 101",
                    ),
            )

            val histories = storageRepository.currentPersistentSnapshot.histories
            assertEquals(AppSnapshot.MAX_HISTORIES, histories.size)
            assertEquals("hist-101", histories.first().id)
            assertEquals(101L, histories.first().sentAtEpochMillis)
            assertFalse(histories.any { it.id == "hist-1" })
            assertEquals("hist-2", histories.last().id)
        }

    @Test
    fun `direct send without saveToFavorite updates matching favorite lastUsedAtEpochMillis only`() =
        runTest {
            val target = target(mac = "AA:BB:CC:DD:EE:10")
            val existingFavorite =
                favorite(
                    id = "fav-1",
                    target = target,
                    alias = "Home Desktop",
                    createdAt = 100L,
                    updatedAt = 200L,
                    lastUsedAt = 250L,
                )
            val packetRepository = FakeWolPacketRepository()
            val storageRepository =
                FakeWolStorageRepository(
                    initialSnapshot =
                        AppSnapshot(
                            favorites = listOf(existingFavorite),
                            selectedFavoriteId = "fav-1",
                        ),
                )
            val useCase =
                createUseCase(
                    packetRepository = packetRepository,
                    storageRepository = storageRepository,
                    nowEpochMillis = { 500L },
                    generateId = { "hist-1" },
                )

            val result =
                useCase(
                    input = WolTargetInput(macAddress = "aa-bb-cc-dd-ee-10", alias = "Changed Alias"),
                    saveToFavorite = false,
                )

            val sentResult = result as SendWakeOnLanResult.Sent
            assertNull(sentResult.savedFavorite)
            assertNull(sentResult.favoriteSaveError)

            val updatedFavorite = storageRepository.currentPersistentSnapshot.favorites.single()
            assertEquals("Home Desktop", updatedFavorite.alias)
            assertEquals(100L, updatedFavorite.createdAtEpochMillis)
            assertEquals(200L, updatedFavorite.updatedAtEpochMillis)
            assertEquals(500L, updatedFavorite.lastUsedAtEpochMillis)
        }

    @Test
    fun `one-tap resend overload updates history and matching favorite lastUsedAtEpochMillis`() =
        runTest {
            val target = target(mac = "AA:BB:CC:DD:EE:20", host = TargetHost.Ipv4("192.168.0.20"), port = 7)
            val initialFavorite =
                favorite(
                    id = "fav-20",
                    target = target,
                    alias = "Favorite Alias",
                    createdAt = 100L,
                    updatedAt = 200L,
                    lastUsedAt = null,
                )
            val initialHistory =
                history(
                    id = "hist-20",
                    target = target,
                    alias = "History Alias",
                    sentAt = 150L,
                )
            val packetRepository = FakeWolPacketRepository()
            val storageRepository =
                FakeWolStorageRepository(
                    initialSnapshot =
                        AppSnapshot(
                            favorites = listOf(initialFavorite),
                            histories = listOf(initialHistory),
                            selectedFavoriteId = "fav-20",
                        ),
                )
            var now = 600L
            val useCase =
                createUseCase(
                    packetRepository = packetRepository,
                    storageRepository = storageRepository,
                    nowEpochMillis = { now },
                )

            val blankResend = useCase(target = target, alias = "   ")
            assertEquals(SendWakeOnLanResult.Sent(target = target), blankResend)
            assertEquals(
                "History Alias",
                storageRepository.currentPersistentSnapshot.histories
                    .single()
                    .alias,
            )
            assertEquals(
                600L,
                storageRepository.currentPersistentSnapshot.favorites
                    .single()
                    .lastUsedAtEpochMillis,
            )

            now = 700L
            val namedResend = useCase(target = target, alias = "  Updated History  ")
            assertEquals(SendWakeOnLanResult.Sent(target = target), namedResend)

            val snapshot = storageRepository.currentPersistentSnapshot
            assertEquals(
                history(id = "hist-20", target = target, alias = "Updated History", sentAt = 700L),
                snapshot.histories.single(),
            )
            val favoriteAfter = snapshot.favorites.single()
            assertEquals("Favorite Alias", favoriteAfter.alias)
            assertEquals(200L, favoriteAfter.updatedAtEpochMillis)
            assertEquals(700L, favoriteAfter.lastUsedAtEpochMillis)
        }

    @Test
    fun `direct send with saveToFavorite true adds new favorite and selects it`() =
        runTest {
            val existingFavorite =
                favorite(
                    id = "fav-existing",
                    target = target(mac = "AA:BB:CC:DD:EE:01"),
                    alias = "Old",
                    createdAt = 10L,
                    updatedAt = 10L,
                    lastUsedAt = 10L,
                )
            val packetRepository = FakeWolPacketRepository()
            val storageRepository =
                FakeWolStorageRepository(
                    initialSnapshot =
                        AppSnapshot(
                            favorites = listOf(existingFavorite),
                            selectedFavoriteId = "fav-existing",
                        ),
                )
            val generatedIds = ArrayDeque(listOf("hist-new", "fav-new"))
            val useCase =
                createUseCase(
                    packetRepository = packetRepository,
                    storageRepository = storageRepository,
                    nowEpochMillis = { 1_000L },
                    generateId = { generatedIds.removeFirst() },
                )

            val result =
                useCase(
                    input = WolTargetInput(macAddress = "AA:BB:CC:DD:EE:02", alias = "  New Server  "),
                    saveToFavorite = true,
                )

            val newTarget = target(mac = "AA:BB:CC:DD:EE:02")
            val expectedFavorite =
                Favorite(
                    id = "fav-new",
                    target = newTarget,
                    alias = "New Server",
                    createdAtEpochMillis = 1_000L,
                    updatedAtEpochMillis = 1_000L,
                    lastUsedAtEpochMillis = 1_000L,
                )
            assertEquals(
                SendWakeOnLanResult.Sent(
                    target = newTarget,
                    savedFavorite = expectedFavorite,
                ),
                result,
            )
            val snapshot = storageRepository.currentPersistentSnapshot
            assertEquals("fav-new", snapshot.selectedFavoriteId)
            assertEquals(2, snapshot.favorites.size)
            assertEquals(expectedFavorite, snapshot.favorites.last())
        }

    @Test
    fun `direct send with saveToFavorite true updates existing favorite even when at max favorites`() =
        runTest {
            val maxFavorites =
                (1..AppSnapshot.MAX_FAVORITES).map { index ->
                    favorite(
                        id = "fav-$index",
                        target = indexedTarget(index),
                        alias = "Favorite $index",
                        createdAt = 10L,
                        updatedAt = 20L,
                        lastUsedAt = 30L,
                    )
                }
            val target30 = indexedTarget(30)
            val packetRepository = FakeWolPacketRepository()
            val storageRepository =
                FakeWolStorageRepository(
                    initialSnapshot =
                        AppSnapshot(
                            favorites = maxFavorites,
                            selectedFavoriteId = "fav-1",
                        ),
                )
            var now = 500L
            val useCase =
                createUseCase(
                    packetRepository = packetRepository,
                    storageRepository = storageRepository,
                    nowEpochMillis = { now },
                    generateId = { "hist-30" },
                )

            val blankUpdateResult =
                useCase(
                    input = WolTargetInput(macAddress = target30.macAddress, alias = "   "),
                    saveToFavorite = true,
                )
            val expectedAfterBlank =
                Favorite(
                    id = "fav-30",
                    target = target30,
                    alias = "Favorite 30",
                    createdAtEpochMillis = 10L,
                    updatedAtEpochMillis = 500L,
                    lastUsedAtEpochMillis = 500L,
                )
            assertEquals(
                SendWakeOnLanResult.Sent(
                    target = target30,
                    savedFavorite = expectedAfterBlank,
                ),
                blankUpdateResult,
            )
            assertEquals("fav-30", storageRepository.currentPersistentSnapshot.selectedFavoriteId)

            now = 600L
            val renamedUpdateResult =
                useCase(
                    input = WolTargetInput(macAddress = target30.macAddress, alias = "  Renamed 30  "),
                    saveToFavorite = true,
                )
            val expectedAfterRename =
                expectedAfterBlank.copy(
                    alias = "Renamed 30",
                    updatedAtEpochMillis = 600L,
                    lastUsedAtEpochMillis = 600L,
                )
            assertEquals(
                SendWakeOnLanResult.Sent(
                    target = target30,
                    savedFavorite = expectedAfterRename,
                ),
                renamedUpdateResult,
            )
            assertEquals(AppSnapshot.MAX_FAVORITES, storageRepository.currentPersistentSnapshot.favorites.size)
            assertEquals("fav-30", storageRepository.currentPersistentSnapshot.selectedFavoriteId)
            assertEquals(
                expectedAfterRename,
                storageRepository.currentPersistentSnapshot.favorites.last(),
            )
        }

    @Test
    fun `direct send with saveToFavorite at max favorites saves history and returns FavoriteLimitExceeded`() =
        runTest {
            val maxFavorites =
                (1..AppSnapshot.MAX_FAVORITES).map { index ->
                    favorite(
                        id = "fav-$index",
                        target = indexedTarget(index),
                        alias = "Favorite $index",
                    )
                }
            val packetRepository = FakeWolPacketRepository()
            val storageRepository =
                FakeWolStorageRepository(
                    initialSnapshot =
                        AppSnapshot(
                            favorites = maxFavorites,
                            selectedFavoriteId = "fav-1",
                        ),
                )
            val useCase =
                createUseCase(
                    packetRepository = packetRepository,
                    storageRepository = storageRepository,
                    nowEpochMillis = { 900L },
                    generateId = { "hist-31" },
                )

            val newTarget = indexedTarget(31)
            val result =
                useCase(
                    input = WolTargetInput(macAddress = newTarget.macAddress, alias = "Overflow PC"),
                    saveToFavorite = true,
                )

            assertEquals(
                SendWakeOnLanResult.Sent(
                    target = newTarget,
                    savedFavorite = null,
                    favoriteSaveError = StorageWriteError.FavoriteLimitExceeded,
                ),
                result,
            )
            assertEquals(listOf(newTarget), packetRepository.sentTargets)
            val snapshot = storageRepository.currentPersistentSnapshot
            assertEquals(AppSnapshot.MAX_FAVORITES, snapshot.favorites.size)
            assertEquals("fav-1", snapshot.selectedFavoriteId)
            assertEquals(
                listOf(
                    SendHistory(
                        id = "hist-31",
                        target = newTarget,
                        alias = "Overflow PC",
                        sentAtEpochMillis = 900L,
                    ),
                ),
                snapshot.histories,
            )
        }

    @Test
    fun `temporary mode skips persistence for direct send and one-tap resend`() =
        runTest {
            val persistedTarget = target(mac = "AA:BB:CC:DD:EE:01")
            val initialSnapshot =
                AppSnapshot(
                    favorites = listOf(favorite(id = "fav-1", target = persistedTarget, alias = "Persisted")),
                    histories =
                        listOf(
                            history(id = "hist-1", target = persistedTarget, alias = "Persisted", sentAt = 100L),
                        ),
                    selectedFavoriteId = "fav-1",
                )
            val packetRepository = FakeWolPacketRepository()
            val storageRepository =
                FakeWolStorageRepository(
                    initialSnapshot = initialSnapshot,
                    initialMode = StorageMode.TEMPORARY,
                )
            val useCase = createUseCase(packetRepository, storageRepository)

            val directTarget = target(mac = "AA:BB:CC:DD:EE:02")
            val directResult =
                useCase(
                    input = WolTargetInput(macAddress = directTarget.macAddress, alias = "Temp PC"),
                    saveToFavorite = true,
                )

            assertEquals(
                SendWakeOnLanResult.Sent(
                    target = directTarget,
                    skippedPersistenceInTemporaryMode = true,
                ),
                directResult,
            )

            val resendResult = useCase(target = persistedTarget, alias = "Resent")

            assertEquals(
                SendWakeOnLanResult.Sent(
                    target = persistedTarget,
                    skippedPersistenceInTemporaryMode = true,
                ),
                resendResult,
            )
            assertEquals(listOf(directTarget, persistedTarget), packetRepository.sentTargets)
            assertEquals(0, storageRepository.updateCount)
            assertEquals(initialSnapshot, storageRepository.currentPersistentSnapshot)
        }

    @Test
    fun `storage io failure after successful packet send returns Sent with historySaveError`() =
        runTest {
            val ioError = StorageWriteError.StorageIoFailure("disk full")
            val initialSnapshot = AppSnapshot()
            val packetRepository = FakeWolPacketRepository()
            val storageRepository =
                FakeWolStorageRepository(initialSnapshot = initialSnapshot).apply {
                    nextWriteFailure = ioError
                }
            val useCase = createUseCase(packetRepository, storageRepository)

            val target = target(mac = "AA:BB:CC:DD:EE:99")
            val result =
                useCase(
                    input = WolTargetInput(macAddress = target.macAddress, alias = "My PC"),
                    saveToFavorite = true,
                )

            assertEquals(
                SendWakeOnLanResult.Sent(
                    target = target,
                    historySaveError = ioError,
                ),
                result,
            )
            assertEquals(listOf(target), packetRepository.sentTargets)
            assertEquals(1, storageRepository.updateCount)
            assertEquals(initialSnapshot, storageRepository.currentPersistentSnapshot)
        }

    @Test
    fun `direct send merges existing target at max 100 histories without dropping other entries`() =
        runTest {
            val existingHistories =
                (1..AppSnapshot.MAX_HISTORIES)
                    .map { index ->
                        history(
                            id = "hist-$index",
                            target = indexedTarget(index),
                            alias = "PC $index",
                            sentAt = index.toLong(),
                        )
                    }.reversed()
            val packetRepository = FakeWolPacketRepository()
            val storageRepository =
                FakeWolStorageRepository(
                    initialSnapshot = AppSnapshot(histories = existingHistories),
                )
            val useCase =
                createUseCase(
                    packetRepository = packetRepository,
                    storageRepository = storageRepository,
                    nowEpochMillis = { 500L },
                )

            val oldestTarget = indexedTarget(1)
            useCase(
                input = WolTargetInput(macAddress = oldestTarget.macAddress, alias = "   "),
            )

            val histories = storageRepository.currentPersistentSnapshot.histories
            assertEquals(AppSnapshot.MAX_HISTORIES, histories.size)
            assertEquals("hist-1", histories.first().id)
            assertEquals("PC 1", histories.first().alias)
            assertEquals(500L, histories.first().sentAtEpochMillis)
            assertEquals("hist-2", histories.last().id)
            assertTrue(histories.any { it.id == "hist-100" })
        }

    @Test
    fun `direct send with blank alias and saveToFavorite stores empty aliases for history and favorite`() =
        runTest {
            val packetRepository = FakeWolPacketRepository()
            val storageRepository = FakeWolStorageRepository()
            val generatedIds = ArrayDeque(listOf("hist-blank", "fav-blank"))
            val useCase =
                createUseCase(
                    packetRepository = packetRepository,
                    storageRepository = storageRepository,
                    nowEpochMillis = { 300L },
                    generateId = { generatedIds.removeFirst() },
                )

            val result =
                useCase(
                    input = WolTargetInput(macAddress = "aa:bb:cc:dd:ee:77", alias = "   "),
                    saveToFavorite = true,
                )

            val expectedTarget = target(mac = "AA:BB:CC:DD:EE:77")
            val expectedFavorite =
                Favorite(
                    id = "fav-blank",
                    target = expectedTarget,
                    alias = "",
                    createdAtEpochMillis = 300L,
                    updatedAtEpochMillis = 300L,
                    lastUsedAtEpochMillis = 300L,
                )
            assertEquals(
                SendWakeOnLanResult.Sent(
                    target = expectedTarget,
                    savedFavorite = expectedFavorite,
                ),
                result,
            )
            val snapshot = storageRepository.currentPersistentSnapshot
            assertEquals("", snapshot.histories.single().alias)
            assertEquals("", snapshot.favorites.single().alias)
            assertEquals("AA:BB:CC:DD:EE:77", snapshot.favorites.single().displayName)
        }

    @Test
    fun `blocked in temporary mode returned during updateSnapshot skips persistence gracefully`() =
        runTest {
            val initialSnapshot = AppSnapshot()
            val packetRepository = FakeWolPacketRepository()
            val storageRepository =
                FakeWolStorageRepository(initialSnapshot = initialSnapshot).apply {
                    nextWriteFailure = StorageWriteError.BlockedInTemporaryMode
                }
            val useCase = createUseCase(packetRepository, storageRepository)

            val target = target(mac = "AA:BB:CC:DD:EE:88")
            val result =
                useCase(
                    input = WolTargetInput(macAddress = target.macAddress, alias = "Race Temp"),
                    saveToFavorite = true,
                )

            assertEquals(
                SendWakeOnLanResult.Sent(
                    target = target,
                    skippedPersistenceInTemporaryMode = true,
                ),
                result,
            )
            assertEquals(1, storageRepository.updateCount)
            assertEquals(initialSnapshot, storageRepository.currentPersistentSnapshot)
        }

    @Test
    fun `direct send with saveToFavorite preserves existing favorite schedule`() =
        runTest {
            val schedule = FavoriteSchedule.defaultEnabled()
            val existingTarget = target(mac = "AA:BB:CC:DD:EE:01")
            val existingFavorite =
                favorite(
                    id = "fav-1",
                    target = existingTarget,
                    alias = "Old",
                ).copy(schedule = schedule)
            val storageRepository =
                FakeWolStorageRepository(
                    initialSnapshot = AppSnapshot(favorites = listOf(existingFavorite), selectedFavoriteId = "fav-1"),
                )
            val packetRepository = FakeWolPacketRepository(nextResult = WolSendResult.Success)
            val useCase =
                createUseCase(
                    packetRepository = packetRepository,
                    storageRepository = storageRepository,
                    nowEpochMillis = { 5_000L },
                )

            val result =
                useCase(
                    input = WolTargetInput(macAddress = existingTarget.macAddress, alias = "Updated"),
                    saveToFavorite = true,
                )

            assertTrue(result is SendWakeOnLanResult.Sent)
            assertEquals(
                schedule,
                storageRepository.currentPersistentSnapshot.favorites
                    .first()
                    .schedule,
            )
            assertEquals(
                "Updated",
                storageRepository.currentPersistentSnapshot.favorites
                    .first()
                    .alias,
            )
        }

    private fun createUseCase(
        packetRepository: FakeWolPacketRepository,
        storageRepository: FakeWolStorageRepository,
        nowEpochMillis: () -> Long = { 1_000L },
        generateId: () -> String = { "generated-id" },
    ): SendWakeOnLanUseCase =
        SendWakeOnLanUseCase(
            packetRepository = packetRepository,
            storageRepository = storageRepository,
            validator = WolTargetValidator(),
            nowEpochMillis = nowEpochMillis,
            generateId = generateId,
        )

    private fun target(
        mac: String,
        host: TargetHost = TargetHost.Broadcast,
        port: Int = WolTarget.DEFAULT_PORT,
    ): WolTarget =
        WolTarget(
            macAddress = mac,
            host = host,
            port = port,
        )

    private fun indexedTarget(index: Int): WolTarget {
        val hex = index.toString(16).uppercase().padStart(2, '0')
        return target(mac = "00:11:22:33:44:$hex")
    }

    private fun favorite(
        id: String,
        target: WolTarget,
        alias: String = "",
        createdAt: Long = 100L,
        updatedAt: Long = createdAt,
        lastUsedAt: Long? = null,
    ): Favorite =
        Favorite(
            id = id,
            target = target,
            alias = alias,
            createdAtEpochMillis = createdAt,
            updatedAtEpochMillis = updatedAt,
            lastUsedAtEpochMillis = lastUsedAt,
        )

    private fun history(
        id: String,
        target: WolTarget,
        alias: String = "",
        sentAt: Long = 100L,
    ): SendHistory =
        SendHistory(
            id = id,
            target = target,
            alias = alias,
            sentAtEpochMillis = sentAt,
        )
}
