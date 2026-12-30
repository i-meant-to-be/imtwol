package com.imeanttobe.wol.domain.usecase

import com.imeanttobe.wol.domain.model.Favorite
import com.imeanttobe.wol.domain.repository.FavoriteScheduleScheduler
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CanScheduleExactAlarmsUseCaseTest {
    @Test
    fun returnsSchedulerExactAlarmPermissionState() {
        val scheduler = MutableExactAlarmScheduler(allowed = true)
        val useCase = CanScheduleExactAlarmsUseCase(scheduler)

        assertTrue(useCase())

        scheduler.allowed = false
        assertFalse(useCase())
    }

    private class MutableExactAlarmScheduler(
        var allowed: Boolean,
    ) : FavoriteScheduleScheduler {
        override fun canScheduleExactAlarms(): Boolean = allowed

        override suspend fun schedule(favorite: Favorite) = Unit

        override suspend fun cancel(favoriteId: String) = Unit

        override suspend fun syncAll(favorites: List<Favorite>) = Unit

        override suspend fun cancelAll() = Unit
    }
}
