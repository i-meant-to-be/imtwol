package com.imeanttobe.wol.data.repository

import com.imeanttobe.wol.data.local.LocalFavorite
import com.imeanttobe.wol.data.local.LocalFavoriteSchedule
import com.imeanttobe.wol.data.local.LocalScheduleDayOfWeek
import com.imeanttobe.wol.data.local.LocalWolSnapshot
import com.imeanttobe.wol.data.local.LocalWolTarget
import com.imeanttobe.wol.domain.model.AppSnapshot
import com.imeanttobe.wol.domain.model.Favorite
import com.imeanttobe.wol.domain.model.FavoriteSchedule
import com.imeanttobe.wol.domain.model.WolTarget
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.DayOfWeek

class WolSnapshotMapperTest {
    @Test
    fun snapshotMapperPreservesDisabledAdsInBothDirections() {
        val snapshot = AppSnapshot(isAdEnabled = false)
        assertEquals(false, snapshot.toLocal().isAdEnabled)
        assertEquals(snapshot, snapshot.toLocal().toDomain())
    }

    @Test
    fun scheduleRoundTripSortsDaysDeterministicallyInIsoOrder() {
        val domainSchedule =
            FavoriteSchedule(
                enabled = true,
                hour = 7,
                minute = 45,
                daysOfWeek = setOf(DayOfWeek.SUNDAY, DayOfWeek.WEDNESDAY, DayOfWeek.MONDAY),
            )

        val localSchedule = domainSchedule.toLocal()

        assertEquals(
            LocalFavoriteSchedule(
                enabled = true,
                hour = 7,
                minute = 45,
                daysOfWeek =
                    listOf(
                        LocalScheduleDayOfWeek.MONDAY,
                        LocalScheduleDayOfWeek.WEDNESDAY,
                        LocalScheduleDayOfWeek.SUNDAY,
                    ),
            ),
            localSchedule,
        )
        assertEquals(domainSchedule, localSchedule.toDomain())
    }

    @Test
    fun localScheduleToDomainDeduplicatesDaysOfWeek() {
        val localSchedule =
            LocalFavoriteSchedule(
                enabled = true,
                hour = 6,
                minute = 15,
                daysOfWeek =
                    listOf(
                        LocalScheduleDayOfWeek.FRIDAY,
                        LocalScheduleDayOfWeek.MONDAY,
                        LocalScheduleDayOfWeek.FRIDAY,
                        LocalScheduleDayOfWeek.MONDAY,
                    ),
            )

        assertEquals(
            FavoriteSchedule(
                enabled = true,
                hour = 6,
                minute = 15,
                daysOfWeek = setOf(DayOfWeek.MONDAY, DayOfWeek.FRIDAY),
            ),
            localSchedule.toDomain(),
        )
    }

    @Test
    fun snapshotMapperPreservesNullSchedule() {
        val domainSnapshot =
            AppSnapshot(
                favorites =
                    listOf(
                        Favorite(
                            id = "fav-null",
                            target = WolTarget(macAddress = "AA:BB:CC:DD:EE:01"),
                            alias = "No Schedule",
                            createdAtEpochMillis = 100L,
                            schedule = null,
                        ),
                    ),
            )

        val localSnapshot = domainSnapshot.toLocal()
        assertNull(localSnapshot.favorites.first().schedule)
        assertNull(
            localSnapshot
                .toDomain()
                .favorites
                .first()
                .schedule,
        )

        val decodedFromLocal =
            LocalWolSnapshot(
                favorites =
                    listOf(
                        LocalFavorite(
                            id = "fav-null",
                            target = LocalWolTarget(macAddress = "AA:BB:CC:DD:EE:01"),
                            schedule = null,
                        ),
                    ),
            ).toDomain()
        assertNull(decodedFromLocal.favorites.first().schedule)
    }
}
