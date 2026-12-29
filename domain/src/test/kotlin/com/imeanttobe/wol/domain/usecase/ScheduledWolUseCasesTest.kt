package com.imeanttobe.wol.domain.usecase

import com.imeanttobe.wol.domain.fake.FakeFavoriteScheduleScheduler
import com.imeanttobe.wol.domain.fake.FakeScheduleNotificationGateway
import com.imeanttobe.wol.domain.fake.FakeWolPacketRepository
import com.imeanttobe.wol.domain.fake.FakeWolStorageRepository
import com.imeanttobe.wol.domain.model.AppSnapshot
import com.imeanttobe.wol.domain.model.Favorite
import com.imeanttobe.wol.domain.model.FavoriteSchedule
import com.imeanttobe.wol.domain.model.ScheduledWolExecutionResult
import com.imeanttobe.wol.domain.model.ScheduledWolSkipReason
import com.imeanttobe.wol.domain.model.StorageMode
import com.imeanttobe.wol.domain.model.StorageReadResult
import com.imeanttobe.wol.domain.model.TargetHost
import com.imeanttobe.wol.domain.model.WolSendFailureReason
import com.imeanttobe.wol.domain.model.WolSendResult
import com.imeanttobe.wol.domain.model.WolTarget
import com.imeanttobe.wol.domain.validator.WolTargetValidator
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek

class ScheduledWolUseCasesTest {
    @Test
    fun `execute skips and cancels alarm on corrupted storage but preserves alarm on transient IO failure`() =
        runTest {
            val corruptedStorage =
                FakeWolStorageRepository().apply {
                    readHandler = { StorageReadResult.Corrupted("bad json") }
                }
            val corruptedPackets = FakeWolPacketRepository()
            val corruptedScheduler = FakeFavoriteScheduleScheduler()
            val corruptedNotifier = FakeScheduleNotificationGateway()

            val corruptedResult =
                createExecuteUseCase(corruptedStorage, corruptedPackets, corruptedScheduler, corruptedNotifier)("fav-1")

            assertEquals(
                ScheduledWolExecutionResult.Skipped(ScheduledWolSkipReason.STORAGE_UNAVAILABLE),
                corruptedResult,
            )
            assertEquals(listOf("fav-1"), corruptedScheduler.cancelledFavoriteIds)
            assertTrue(corruptedScheduler.scheduledFavorites.isEmpty())
            assertTrue(corruptedPackets.sentTargets.isEmpty())
            assertTrue(corruptedNotifier.notifications.isEmpty())

            val ioStorage =
                FakeWolStorageRepository().apply {
                    readHandler = { StorageReadResult.IoFailure("disk error") }
                }
            val ioPackets = FakeWolPacketRepository()
            val ioScheduler = FakeFavoriteScheduleScheduler()
            val ioNotifier = FakeScheduleNotificationGateway()

            val ioResult = createExecuteUseCase(ioStorage, ioPackets, ioScheduler, ioNotifier)("fav-1")

            assertEquals(
                ScheduledWolExecutionResult.Skipped(ScheduledWolSkipReason.STORAGE_UNAVAILABLE),
                ioResult,
            )
            assertTrue(ioScheduler.cancelledFavoriteIds.isEmpty())
            assertTrue(ioScheduler.scheduledFavorites.isEmpty())
            assertTrue(ioPackets.sentTargets.isEmpty())
            assertTrue(ioNotifier.notifications.isEmpty())
        }

    @Test
    fun `execute skips and cancels alarm when favorite is missing`() =
        runTest {
            val storage = FakeWolStorageRepository()
            val packets = FakeWolPacketRepository()
            val scheduler = FakeFavoriteScheduleScheduler()
            val notifier = FakeScheduleNotificationGateway()
            val useCase = createExecuteUseCase(storage, packets, scheduler, notifier)

            val result = useCase("missing-fav")

            assertEquals(
                ScheduledWolExecutionResult.Skipped(ScheduledWolSkipReason.FAVORITE_NOT_FOUND),
                result,
            )
            assertEquals(listOf("missing-fav"), scheduler.cancelledFavoriteIds)
            assertTrue(packets.sentTargets.isEmpty())
            assertTrue(notifier.notifications.isEmpty())
        }

    @Test
    fun `execute skips and cancels alarm when schedule is null or disabled`() =
        runTest {
            listOf(
                scheduledFavorite(schedule = null),
                scheduledFavorite(
                    schedule =
                        FavoriteSchedule(
                            enabled = false,
                            hour = 8,
                            minute = 0,
                            daysOfWeek = setOf(DayOfWeek.MONDAY),
                        ),
                ),
            ).forEach { fav ->
                val storage = FakeWolStorageRepository(initialSnapshot = AppSnapshot(favorites = listOf(fav)))
                val packets = FakeWolPacketRepository()
                val scheduler = FakeFavoriteScheduleScheduler()
                val notifier = FakeScheduleNotificationGateway()
                val useCase = createExecuteUseCase(storage, packets, scheduler, notifier)

                val result = useCase(fav.id)

                assertEquals(
                    ScheduledWolExecutionResult.Skipped(ScheduledWolSkipReason.SCHEDULE_DISABLED),
                    result,
                )
                assertEquals(listOf(fav.id), scheduler.cancelledFavoriteIds)
                assertTrue(packets.sentTargets.isEmpty())
                assertTrue(notifier.notifications.isEmpty())
            }
        }

    @Test
    fun `execute sends packet, records history, updates lastUsedAt, notifies, and reschedules`() =
        runTest {
            val fav = scheduledFavorite()
            val storage = FakeWolStorageRepository(initialSnapshot = AppSnapshot(favorites = listOf(fav)))
            val packets = FakeWolPacketRepository(nextResult = WolSendResult.Success)
            val scheduler = FakeFavoriteScheduleScheduler()
            val notifier = FakeScheduleNotificationGateway()
            val useCase = createExecuteUseCase(storage, packets, scheduler, notifier, nowEpochMillis = { 5_000L })

            val result = useCase(fav.id)

            assertEquals(ScheduledWolExecutionResult.Executed(fav, WolSendResult.Success), result)
            assertEquals(listOf(fav.target), packets.sentTargets)
            assertEquals(1, storage.currentPersistentSnapshot.histories.size)
            assertEquals(
                5_000L,
                storage.currentPersistentSnapshot.favorites
                    .first()
                    .lastUsedAtEpochMillis,
            )
            assertEquals(listOf(fav to WolSendResult.Success), notifier.notifications)
            assertEquals(listOf(fav), scheduler.scheduledFavorites)
        }

    @Test
    fun `execute notifies failure and reschedules when send fails`() =
        runTest {
            val fav = scheduledFavorite()
            val storage = FakeWolStorageRepository(initialSnapshot = AppSnapshot(favorites = listOf(fav)))
            val packets = FakeWolPacketRepository(nextResult = WolSendResult.Failure(WolSendFailureReason.NoNetwork))
            val scheduler = FakeFavoriteScheduleScheduler()
            val notifier = FakeScheduleNotificationGateway()
            val useCase = createExecuteUseCase(storage, packets, scheduler, notifier)

            val result = useCase(fav.id)

            val expectedSendResult = WolSendResult.Failure(WolSendFailureReason.NoNetwork)
            assertEquals(ScheduledWolExecutionResult.Executed(fav, expectedSendResult), result)
            assertTrue(storage.currentPersistentSnapshot.histories.isEmpty())
            assertEquals(listOf(fav to expectedSendResult), notifier.notifications)
            assertEquals(listOf(fav), scheduler.scheduledFavorites)
        }

    @Test
    fun `execute catches unexpected send exception, notifies failure, and reschedules`() =
        runTest {
            val fav = scheduledFavorite()
            val storage = FakeWolStorageRepository(initialSnapshot = AppSnapshot(favorites = listOf(fav)))
            val packets =
                FakeWolPacketRepository().apply {
                    onSend = { throw IllegalStateException("socket boom") }
                }
            val scheduler = FakeFavoriteScheduleScheduler()
            val notifier = FakeScheduleNotificationGateway()
            val useCase = createExecuteUseCase(storage, packets, scheduler, notifier)

            val result = useCase(fav.id)

            val expectedSendResult = WolSendResult.Failure(WolSendFailureReason.SendFailed("socket boom"))
            assertEquals(ScheduledWolExecutionResult.Executed(fav, expectedSendResult), result)
            assertEquals(listOf(fav to expectedSendResult), notifier.notifications)
            assertEquals(listOf(fav), scheduler.scheduledFavorites)
        }

    @Test
    fun `execute still reschedules when notification throws`() =
        runTest {
            val fav = scheduledFavorite()
            val storage = FakeWolStorageRepository(initialSnapshot = AppSnapshot(favorites = listOf(fav)))
            val packets = FakeWolPacketRepository(nextResult = WolSendResult.Success)
            val scheduler = FakeFavoriteScheduleScheduler()
            val notifier =
                FakeScheduleNotificationGateway().apply {
                    onNotify = { _, _ -> throw IllegalStateException("notification failed") }
                }
            val useCase = createExecuteUseCase(storage, packets, scheduler, notifier)

            val result = useCase(fav.id)

            assertEquals(ScheduledWolExecutionResult.Executed(fav, WolSendResult.Success), result)
            assertEquals(listOf(fav), scheduler.scheduledFavorites)
        }

    @Test
    fun `execute skips rescheduling when exact alarm permission is denied`() =
        runTest {
            val fav = scheduledFavorite()
            val storage = FakeWolStorageRepository(initialSnapshot = AppSnapshot(favorites = listOf(fav)))
            val packets = FakeWolPacketRepository(nextResult = WolSendResult.Success)
            val scheduler = FakeFavoriteScheduleScheduler(canScheduleExactAlarmsValue = false)
            val notifier = FakeScheduleNotificationGateway()
            val useCase = createExecuteUseCase(storage, packets, scheduler, notifier)

            val result = useCase(fav.id)

            assertEquals(ScheduledWolExecutionResult.Executed(fav, WolSendResult.Success), result)
            assertEquals(listOf(fav to WolSendResult.Success), notifier.notifications)
            assertTrue(scheduler.scheduledFavorites.isEmpty())
        }

    @Test
    fun `execute propagates CancellationException from send and notification`() =
        runTest {
            val fav = scheduledFavorite()
            val storage = FakeWolStorageRepository(initialSnapshot = AppSnapshot(favorites = listOf(fav)))

            val sendScheduler = FakeFavoriteScheduleScheduler()
            val cancelDuringSend =
                createExecuteUseCase(
                    storage = storage,
                    packets =
                        FakeWolPacketRepository().apply {
                            onSend = { throw CancellationException("send cancelled") }
                        },
                    scheduler = sendScheduler,
                    notifier = FakeScheduleNotificationGateway(),
                )
            var sendCancellation: CancellationException? = null
            try {
                cancelDuringSend(fav.id)
            } catch (e: CancellationException) {
                sendCancellation = e
            }
            assertNotNull(sendCancellation)
            assertEquals(listOf(fav), sendScheduler.scheduledFavorites)

            val notifyScheduler = FakeFavoriteScheduleScheduler()
            val cancelDuringNotify =
                createExecuteUseCase(
                    storage = storage,
                    packets = FakeWolPacketRepository(nextResult = WolSendResult.Success),
                    scheduler = notifyScheduler,
                    notifier =
                        FakeScheduleNotificationGateway().apply {
                            onNotify = { _, _ -> throw CancellationException("notify cancelled") }
                        },
                )
            var notifyCancellation: CancellationException? = null
            try {
                cancelDuringNotify(fav.id)
            } catch (e: CancellationException) {
                notifyCancellation = e
            }
            assertNotNull(notifyCancellation)
            assertEquals(listOf(fav), notifyScheduler.scheduledFavorites)
        }

    @Test
    fun `syncFavoriteSchedules syncs all favorites when storage is healthy`() =
        runTest {
            val favorites = listOf(scheduledFavorite(id = "fav-1"), scheduledFavorite(id = "fav-2", schedule = null))
            val storage = FakeWolStorageRepository(initialSnapshot = AppSnapshot(favorites = favorites))
            val scheduler = FakeFavoriteScheduleScheduler()
            val useCase = SyncFavoriteSchedulesUseCase(storage, scheduler)

            val synced = useCase()

            assertTrue(synced)
            assertEquals(listOf(favorites), scheduler.syncedSnapshots)
        }

    @Test
    fun `syncFavoriteSchedules returns false in temporary mode or on read failure`() =
        runTest {
            val tempStorage = FakeWolStorageRepository(initialMode = StorageMode.TEMPORARY)
            val tempScheduler = FakeFavoriteScheduleScheduler()
            assertEquals(false, SyncFavoriteSchedulesUseCase(tempStorage, tempScheduler)())
            assertEquals(0, tempStorage.readCount)
            assertTrue(tempScheduler.syncedSnapshots.isEmpty())

            listOf(
                StorageReadResult.Corrupted("bad"),
                StorageReadResult.IoFailure("io"),
            ).forEach { errorResult ->
                val storage = FakeWolStorageRepository().apply { readHandler = { errorResult } }
                val scheduler = FakeFavoriteScheduleScheduler()
                assertEquals(false, SyncFavoriteSchedulesUseCase(storage, scheduler)())
                assertTrue(scheduler.syncedSnapshots.isEmpty())
            }
        }

    private fun createExecuteUseCase(
        storage: FakeWolStorageRepository,
        packets: FakeWolPacketRepository,
        scheduler: FakeFavoriteScheduleScheduler,
        notifier: FakeScheduleNotificationGateway,
        nowEpochMillis: () -> Long = { 2_000L },
    ): ExecuteScheduledWakeOnLanUseCase =
        ExecuteScheduledWakeOnLanUseCase(
            storageRepository = storage,
            sendWakeOnLanUseCase =
                SendWakeOnLanUseCase(
                    packetRepository = packets,
                    storageRepository = storage,
                    validator = WolTargetValidator(),
                    nowEpochMillis = nowEpochMillis,
                    generateId = { "hist-scheduled" },
                ),
            scheduleScheduler = scheduler,
            notificationGateway = notifier,
        )

    private fun scheduledFavorite(
        id: String = "fav-1",
        schedule: FavoriteSchedule? = FavoriteSchedule.defaultEnabled(),
    ): Favorite =
        Favorite(
            id = id,
            target =
                WolTarget(
                    macAddress = "AA:BB:CC:DD:EE:01",
                    host = TargetHost.Ipv4("192.168.0.10"),
                    port = 9,
                ),
            alias = "Desktop",
            createdAtEpochMillis = 1_000L,
            updatedAtEpochMillis = 1_000L,
            schedule = schedule,
        )
}
