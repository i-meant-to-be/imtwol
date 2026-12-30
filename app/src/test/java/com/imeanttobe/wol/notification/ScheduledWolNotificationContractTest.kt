package com.imeanttobe.wol.notification

import android.content.Intent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ScheduledWolNotificationContractTest {
    @Test
    fun notificationTagIsStableAndUniquePerFavoriteId() {
        val firstTag = ScheduledWolNotificationContract.notificationTag("fav-1")
        val sameFirstTag = ScheduledWolNotificationContract.notificationTag("fav-1")
        val secondTag = ScheduledWolNotificationContract.notificationTag("fav-2")

        assertEquals(firstTag, sameFirstTag)
        assertNotEquals(firstTag, secondTag)
        assertEquals("scheduled_wol:fav-1", firstTag)
    }

    @Test
    fun shouldOpenRecentHistoryMatchesActionOrExtraAndIgnoresRecentsLaunch() {
        assertTrue(
            ScheduledWolNotificationContract.shouldOpenRecentHistory(
                action = ScheduledWolNotificationContract.ACTION_OPEN_RECENT_HISTORY,
                hasOpenExtra = false,
                flags = 0,
            ),
        )
        assertTrue(
            ScheduledWolNotificationContract.shouldOpenRecentHistory(
                action = null,
                hasOpenExtra = true,
                flags = 0,
            ),
        )
        assertFalse(
            ScheduledWolNotificationContract.shouldOpenRecentHistory(
                action = Intent.ACTION_MAIN,
                hasOpenExtra = false,
                flags = 0,
            ),
        )
        assertFalse(
            ScheduledWolNotificationContract.shouldOpenRecentHistory(
                action = ScheduledWolNotificationContract.ACTION_OPEN_RECENT_HISTORY,
                hasOpenExtra = true,
                flags = Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY,
            ),
        )
    }
}
