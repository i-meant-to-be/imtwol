package com.imeanttobe.wol.data.schedule

import com.imeanttobe.wol.domain.model.Favorite
import com.imeanttobe.wol.domain.repository.FavoriteScheduleScheduler
import com.imeanttobe.wol.domain.validator.NextScheduleTimeCalculator
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AlarmManagerFavoriteScheduleScheduler internal constructor(
    private val platformGateway: ScheduledAlarmPlatformGateway,
    private val registry: ScheduledAlarmRegistry,
    private val nextScheduleTimeCalculator: NextScheduleTimeCalculator,
    private val nowEpochMillis: () -> Long,
    private val zoneId: () -> ZoneId,
    private val ioDispatcher: CoroutineDispatcher,
) : FavoriteScheduleScheduler {
    @Inject
    constructor(
        platformGateway: ScheduledAlarmPlatformGateway,
        registry: ScheduledAlarmRegistry,
        nextScheduleTimeCalculator: NextScheduleTimeCalculator,
    ) : this(
        platformGateway,
        registry,
        nextScheduleTimeCalculator,
        nowEpochMillis = System::currentTimeMillis,
        zoneId = ZoneId::systemDefault,
        ioDispatcher = Dispatchers.IO,
    )

    private val mutex = Mutex()

    override fun canScheduleExactAlarms(): Boolean = platformGateway.canScheduleExactAlarms()

    override suspend fun schedule(favorite: Favorite) {
        withContext(ioDispatcher) {
            mutex.withLock {
                val schedule = favorite.schedule
                if (schedule == null || !schedule.enabled) {
                    cancelLocked(favorite.id)
                    return@withLock
                }

                if (!platformGateway.canScheduleExactAlarms()) {
                    registry.remove(favorite.id)
                    return@withLock
                }

                val nextScheduleTime =
                    nextScheduleTimeCalculator.calculateNextTriggerEpochMillis(
                        schedule = schedule,
                        nowEpochMillis = nowEpochMillis(),
                        zoneId = zoneId(),
                    )

                if (nextScheduleTime == null) {
                    cancelLocked(favorite.id)
                    return@withLock
                }

                if (platformGateway.setExactAllowWhileIdle(
                        favoriteId = favorite.id,
                        triggerAtEpochMillis = nextScheduleTime,
                    )
                ) {
                    registry.recordScheduled(favorite.id)
                } else {
                    registry.remove(favorite.id)
                }
            }
        }
    }

    override suspend fun cancel(favoriteId: String) {
        withContext(ioDispatcher) {
            mutex.withLock {
                cancelLocked(favoriteId)
            }
        }
    }

    override suspend fun syncAll(favorites: List<Favorite>) {
        withContext(ioDispatcher) {
            mutex.withLock {
                if (!platformGateway.canScheduleExactAlarms()) {
                    cancelAllLocked()
                    return@withLock
                }

                val scheduledIds = mutableSetOf<String>()
                val activeFavorites =
                    favorites
                        .filter { it.schedule?.enabled == true }
                        .distinctBy { it.id }
                registry
                    .getRegisteredIds()
                    .subtract(activeFavorites.map { it.id }.toSet())
                    .forEach { platformGateway.cancel(it) }

                for (favorite in activeFavorites) {
                    val schedule = favorite.schedule ?: continue

                    val nextScheduleTime =
                        nextScheduleTimeCalculator.calculateNextTriggerEpochMillis(
                            schedule = schedule,
                            nowEpochMillis = nowEpochMillis(),
                            zoneId = zoneId(),
                        )

                    if (
                        nextScheduleTime != null &&
                        platformGateway.setExactAllowWhileIdle(
                            favoriteId = favorite.id,
                            triggerAtEpochMillis = nextScheduleTime,
                        )
                    ) {
                        scheduledIds.add(favorite.id)
                    } else {
                        platformGateway.cancel(favorite.id)
                    }
                }

                registry.replaceAll(scheduledIds)
            }
        }
    }

    override suspend fun cancelAll() {
        withContext(ioDispatcher) {
            mutex.withLock {
                cancelAllLocked()
            }
        }
    }

    private fun cancelLocked(favoriteId: String) {
        platformGateway.cancel(favoriteId)
        registry.remove(favoriteId)
    }

    private fun cancelAllLocked() {
        registry.getRegisteredIds().forEach { platformGateway.cancel(it) }
        platformGateway.cancelAllNative()
        registry.clear()
    }
}
