package com.imeanttobe.wol.data.schedule

import com.imeanttobe.wol.domain.model.Favorite
import com.imeanttobe.wol.domain.model.FavoriteSchedule
import com.imeanttobe.wol.domain.model.WolTarget
import com.imeanttobe.wol.domain.validator.NextScheduleTimeCalculator
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.ZoneId
import java.time.ZonedDateTime

@OptIn(ExperimentalCoroutinesApi::class)
class AlarmManagerFavoriteScheduleSchedulerTest {
    private val seoulZone = ZoneId.of("Asia/Seoul")
    private val fixedNow =
        ZonedDateTime
            .of(2026, 12, 28, 8, 0, 0, 0, seoulZone) // Monday 08:00 KST
            .toInstant()
            .toEpochMilli()

    @Test
    fun canScheduleExactAlarmsDelegatesToPlatformGateway() {
        val allowedGateway = FakeScheduledAlarmPlatformGateway(canScheduleExactAlarms = true)
        val deniedGateway = FakeScheduledAlarmPlatformGateway(canScheduleExactAlarms = false)

        val allowedScheduler = createScheduler(platformGateway = allowedGateway)
        val deniedScheduler = createScheduler(platformGateway = deniedGateway)

        assertTrue(allowedScheduler.canScheduleExactAlarms())
        assertFalse(deniedScheduler.canScheduleExactAlarms())
    }

    @Test
    fun scheduleRegistersExactAlarmAndRecordsIdInRegistryWhenEnabledAndPermitted() =
        runTest {
            val gateway = FakeScheduledAlarmPlatformGateway(canScheduleExactAlarms = true)
            val registry = FakeScheduledAlarmRegistry()
            val scheduler =
                createScheduler(
                    platformGateway = gateway,
                    registry = registry,
                    ioDispatcher = StandardTestDispatcher(testScheduler),
                )
            val favorite =
                createFavorite(
                    id = "fav-1",
                    schedule =
                        FavoriteSchedule(
                            enabled = true,
                            hour = 9,
                            minute = 30,
                            daysOfWeek = setOf(DayOfWeek.MONDAY),
                        ),
                )
            val expectedTriggerAt =
                ZonedDateTime
                    .of(2026, 12, 28, 9, 30, 0, 0, seoulZone)
                    .toInstant()
                    .toEpochMilli()

            scheduler.schedule(favorite)

            assertEquals(mapOf("fav-1" to expectedTriggerAt), gateway.scheduledAlarms)
            assertEquals(setOf("fav-1"), registry.getRegisteredIds())
        }

    @Test
    fun scheduleCancelsExistingAlarmWhenScheduleIsNullOrDisabled() =
        runTest {
            val gateway = FakeScheduledAlarmPlatformGateway(canScheduleExactAlarms = true)
            val registry = FakeScheduledAlarmRegistry(initialIds = setOf("fav-null", "fav-off"))
            val scheduler =
                createScheduler(
                    platformGateway = gateway,
                    registry = registry,
                    ioDispatcher = StandardTestDispatcher(testScheduler),
                )

            scheduler.schedule(createFavorite(id = "fav-null", schedule = null))
            scheduler.schedule(
                createFavorite(
                    id = "fav-off",
                    schedule =
                        FavoriteSchedule(
                            enabled = false,
                            hour = 9,
                            minute = 0,
                            daysOfWeek = setOf(DayOfWeek.MONDAY),
                        ),
                ),
            )

            assertTrue(gateway.scheduledAlarms.isEmpty())
            assertEquals(listOf("fav-null", "fav-off"), gateway.canceledIds)
            assertTrue(registry.getRegisteredIds().isEmpty())
        }

    @Test
    fun scheduleDoesNotAttemptRegistrationWhenExactAlarmPermissionIsDenied() =
        runTest {
            val gateway = FakeScheduledAlarmPlatformGateway(canScheduleExactAlarms = false)
            val registry = FakeScheduledAlarmRegistry(initialIds = setOf("fav-1"))
            val scheduler =
                createScheduler(
                    platformGateway = gateway,
                    registry = registry,
                    ioDispatcher = StandardTestDispatcher(testScheduler),
                )

            scheduler.schedule(
                createFavorite(
                    id = "fav-1",
                    schedule = FavoriteSchedule.defaultEnabled(),
                ),
            )

            assertTrue(gateway.scheduledAlarms.isEmpty())
            assertTrue(registry.getRegisteredIds().isEmpty())
        }

    @Test
    fun scheduleRemovesIdFromRegistryWhenPlatformRejectsWithSecurityFailure() =
        runTest {
            val gateway =
                FakeScheduledAlarmPlatformGateway(
                    canScheduleExactAlarms = true,
                    scheduleResult = false,
                )
            val registry = FakeScheduledAlarmRegistry(initialIds = setOf("fav-1"))
            val scheduler =
                createScheduler(
                    platformGateway = gateway,
                    registry = registry,
                    ioDispatcher = StandardTestDispatcher(testScheduler),
                )

            scheduler.schedule(
                createFavorite(
                    id = "fav-1",
                    schedule = FavoriteSchedule.defaultEnabled(),
                ),
            )

            assertTrue(gateway.scheduledAlarms.isEmpty())
            assertTrue(registry.getRegisteredIds().isEmpty())
        }

    @Test
    fun cancelCancelsPlatformAlarmAndRemovesFromRegistry() =
        runTest {
            val gateway = FakeScheduledAlarmPlatformGateway(canScheduleExactAlarms = true)
            val registry = FakeScheduledAlarmRegistry(initialIds = setOf("fav-1", "fav-2"))
            val scheduler =
                createScheduler(
                    platformGateway = gateway,
                    registry = registry,
                    ioDispatcher = StandardTestDispatcher(testScheduler),
                )

            scheduler.cancel("fav-1")

            assertEquals(listOf("fav-1"), gateway.canceledIds)
            assertEquals(setOf("fav-2"), registry.getRegisteredIds())
        }

    @Test
    fun syncAllCancelsStaleAlarmsAndSchedulesOnlyEnabledFavorites() =
        runTest {
            val gateway = FakeScheduledAlarmPlatformGateway(canScheduleExactAlarms = true)
            val registry = FakeScheduledAlarmRegistry(initialIds = setOf("fav-stale", "fav-off", "fav-active"))
            val scheduler =
                createScheduler(
                    platformGateway = gateway,
                    registry = registry,
                    ioDispatcher = StandardTestDispatcher(testScheduler),
                )
            val favorites =
                listOf(
                    createFavorite(
                        id = "fav-active",
                        schedule =
                            FavoriteSchedule(
                                enabled = true,
                                hour = 10,
                                minute = 0,
                                daysOfWeek = setOf(DayOfWeek.MONDAY),
                            ),
                    ),
                    createFavorite(
                        id = "fav-new",
                        schedule =
                            FavoriteSchedule(
                                enabled = true,
                                hour = 11,
                                minute = 15,
                                daysOfWeek = setOf(DayOfWeek.TUESDAY),
                            ),
                    ),
                    createFavorite(
                        id = "fav-off",
                        schedule =
                            FavoriteSchedule(
                                enabled = false,
                                hour = 9,
                                minute = 0,
                                daysOfWeek = setOf(DayOfWeek.MONDAY),
                            ),
                    ),
                )

            scheduler.syncAll(favorites)

            assertEquals(setOf("fav-stale", "fav-off"), gateway.canceledIds.toSet())
            assertEquals(setOf("fav-active", "fav-new"), gateway.scheduledAlarms.keys)
            assertEquals(setOf("fav-active", "fav-new"), registry.getRegisteredIds())
        }

    @Test
    fun syncAllCancelsAllRegisteredAlarmsWhenPermissionIsRevoked() =
        runTest {
            val gateway =
                FakeScheduledAlarmPlatformGateway(
                    canScheduleExactAlarms = false,
                    nativeCancelAllSupported = true,
                )
            val registry = FakeScheduledAlarmRegistry(initialIds = setOf("fav-1", "fav-2"))
            val scheduler =
                createScheduler(
                    platformGateway = gateway,
                    registry = registry,
                    ioDispatcher = StandardTestDispatcher(testScheduler),
                )

            scheduler.syncAll(
                listOf(
                    createFavorite(id = "fav-1", schedule = FavoriteSchedule.defaultEnabled()),
                    createFavorite(id = "fav-2", schedule = FavoriteSchedule.defaultEnabled()),
                ),
            )

            assertTrue(gateway.scheduledAlarms.isEmpty())
            assertEquals(setOf("fav-1", "fav-2"), gateway.canceledIds.toSet())
            assertEquals(1, gateway.cancelAllNativeCallCount)
            assertTrue(registry.getRegisteredIds().isEmpty())
        }

    @Test
    fun syncAllCancelsFailedEntryAndDeduplicatesDuplicateIds() =
        runTest {
            val gateway =
                FakeScheduledAlarmPlatformGateway(
                    canScheduleExactAlarms = true,
                    failingScheduleIds = setOf("fav-fail"),
                )
            val registry = FakeScheduledAlarmRegistry(initialIds = setOf("fav-fail", "fav-dup"))
            val scheduler =
                createScheduler(
                    platformGateway = gateway,
                    registry = registry,
                    ioDispatcher = StandardTestDispatcher(testScheduler),
                )

            scheduler.syncAll(
                listOf(
                    createFavorite(id = "fav-ok", schedule = FavoriteSchedule.defaultEnabled()),
                    createFavorite(id = "fav-fail", schedule = FavoriteSchedule.defaultEnabled()),
                    createFavorite(id = "fav-dup", schedule = FavoriteSchedule.defaultEnabled()),
                    createFavorite(
                        id = "fav-dup",
                        schedule =
                            FavoriteSchedule(
                                enabled = true,
                                hour = 10,
                                minute = 0,
                                daysOfWeek = setOf(DayOfWeek.MONDAY),
                            ),
                    ),
                ),
            )

            assertEquals(listOf("fav-fail"), gateway.canceledIds)
            assertEquals(setOf("fav-ok", "fav-dup"), gateway.scheduledAlarms.keys)
            assertEquals(setOf("fav-ok", "fav-dup"), registry.getRegisteredIds())
            assertEquals(1, gateway.scheduleAttemptCounts["fav-dup"])
        }

    @Test
    fun syncAllWithEmptyListCancelsAllExistingAlarmsAndClearsRegistry() =
        runTest {
            val gateway = FakeScheduledAlarmPlatformGateway(canScheduleExactAlarms = true)
            val registry = FakeScheduledAlarmRegistry(initialIds = setOf("fav-1", "fav-2"))
            val scheduler =
                createScheduler(
                    platformGateway = gateway,
                    registry = registry,
                    ioDispatcher = StandardTestDispatcher(testScheduler),
                )

            scheduler.syncAll(emptyList())

            assertTrue(gateway.scheduledAlarms.isEmpty())
            assertEquals(setOf("fav-1", "fav-2"), gateway.canceledIds.toSet())
            assertTrue(registry.getRegisteredIds().isEmpty())
        }

    @Test
    fun cancelAllCancelsEveryRegisteredIdOnPreApi34AndClearsRegistry() =
        runTest {
            val gateway =
                FakeScheduledAlarmPlatformGateway(
                    canScheduleExactAlarms = true,
                    nativeCancelAllSupported = false,
                )
            val registry = FakeScheduledAlarmRegistry(initialIds = setOf("fav-1", "fav-2", "fav-3"))
            val scheduler =
                createScheduler(
                    platformGateway = gateway,
                    registry = registry,
                    ioDispatcher = StandardTestDispatcher(testScheduler),
                )

            scheduler.cancelAll()

            assertEquals(setOf("fav-1", "fav-2", "fav-3"), gateway.canceledIds.toSet())
            assertEquals(1, gateway.cancelAllNativeCallCount)
            assertTrue(registry.getRegisteredIds().isEmpty())
        }

    @Test
    fun cancelAllAlsoCallsNativeCancelAllOnApi34PlusAndClearsRegistry() =
        runTest {
            val gateway =
                FakeScheduledAlarmPlatformGateway(
                    canScheduleExactAlarms = true,
                    nativeCancelAllSupported = true,
                )
            val registry = FakeScheduledAlarmRegistry(initialIds = setOf("fav-1"))
            val scheduler =
                createScheduler(
                    platformGateway = gateway,
                    registry = registry,
                    ioDispatcher = StandardTestDispatcher(testScheduler),
                )

            scheduler.cancelAll()

            assertEquals(listOf("fav-1"), gateway.canceledIds)
            assertEquals(1, gateway.cancelAllNativeCallCount)
            assertTrue(registry.getRegisteredIds().isEmpty())
        }

    private fun createScheduler(
        platformGateway: ScheduledAlarmPlatformGateway = FakeScheduledAlarmPlatformGateway(),
        registry: ScheduledAlarmRegistry = FakeScheduledAlarmRegistry(),
        ioDispatcher: kotlinx.coroutines.CoroutineDispatcher = StandardTestDispatcher(),
    ): AlarmManagerFavoriteScheduleScheduler =
        AlarmManagerFavoriteScheduleScheduler(
            platformGateway = platformGateway,
            registry = registry,
            nextScheduleTimeCalculator = NextScheduleTimeCalculator(),
            nowEpochMillis = { fixedNow },
            zoneId = { seoulZone },
            ioDispatcher = ioDispatcher,
        )

    private fun createFavorite(
        id: String,
        schedule: FavoriteSchedule?,
    ): Favorite =
        Favorite(
            id = id,
            target = WolTarget(macAddress = "AA:BB:CC:DD:EE:FF"),
            alias = "Desktop-$id",
            createdAtEpochMillis = fixedNow,
            schedule = schedule,
        )

    private class FakeScheduledAlarmPlatformGateway(
        private val canScheduleExactAlarms: Boolean = true,
        private val scheduleResult: Boolean = true,
        private val failingScheduleIds: Set<String> = emptySet(),
        private val nativeCancelAllSupported: Boolean = false,
    ) : ScheduledAlarmPlatformGateway {
        val scheduledAlarms = linkedMapOf<String, Long>()
        val canceledIds = mutableListOf<String>()
        val scheduleAttemptCounts = mutableMapOf<String, Int>()
        var cancelAllNativeCallCount = 0

        override fun canScheduleExactAlarms(): Boolean = canScheduleExactAlarms

        override fun setExactAllowWhileIdle(
            favoriteId: String,
            triggerAtEpochMillis: Long,
        ): Boolean {
            scheduleAttemptCounts[favoriteId] = (scheduleAttemptCounts[favoriteId] ?: 0) + 1
            if (!scheduleResult || favoriteId in failingScheduleIds) {
                return false
            }
            scheduledAlarms[favoriteId] = triggerAtEpochMillis
            return true
        }

        override fun cancel(favoriteId: String) {
            canceledIds += favoriteId
            scheduledAlarms.remove(favoriteId)
        }

        override fun cancelAllNative(): Boolean {
            cancelAllNativeCallCount += 1
            if (nativeCancelAllSupported) {
                scheduledAlarms.clear()
                return true
            }
            return false
        }
    }

    private class FakeScheduledAlarmRegistry(
        initialIds: Set<String> = emptySet(),
    ) : ScheduledAlarmRegistry {
        private val ids = initialIds.toMutableSet()

        override fun getRegisteredIds(): Set<String> = ids.toSet()

        override fun recordScheduled(favoriteId: String) {
            ids += favoriteId
        }

        override fun remove(favoriteId: String) {
            ids -= favoriteId
        }

        override fun replaceAll(favoriteIds: Set<String>) {
            ids.clear()
            ids.addAll(favoriteIds)
        }

        override fun clear() {
            ids.clear()
        }
    }
}
