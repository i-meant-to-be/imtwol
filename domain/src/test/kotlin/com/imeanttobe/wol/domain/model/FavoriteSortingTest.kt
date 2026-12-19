package com.imeanttobe.wol.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FavoriteSortingTest {
    @Test
    fun `Favorite displayName returns alias when non-blank and macAddress when empty or whitespace`() {
        val withAlias = favorite(id = "1", macAddress = "AA:BB:CC:DD:EE:01", alias = "Workstation")
        val withEmptyAlias = favorite(id = "2", macAddress = "AA:BB:CC:DD:EE:02", alias = "")
        val withBlankAlias = favorite(id = "3", macAddress = "AA:BB:CC:DD:EE:03", alias = "   \t\n  ")

        assertEquals("Workstation", withAlias.displayName)
        assertEquals("AA:BB:CC:DD:EE:02", withEmptyAlias.displayName)
        assertEquals("AA:BB:CC:DD:EE:03", withBlankAlias.displayName)
    }

    @Test
    fun `SendHistory displayName returns alias when non-blank and macAddress when empty or whitespace`() {
        val withAlias =
            history(id = "1", macAddress = "AA:BB:CC:DD:EE:01", alias = "Home NAS", sentAtEpochMillis = 100L)
        val withEmptyAlias = history(id = "2", macAddress = "AA:BB:CC:DD:EE:02", alias = "", sentAtEpochMillis = 100L)
        val withBlankAlias =
            history(id = "3", macAddress = "AA:BB:CC:DD:EE:03", alias = " \t ", sentAtEpochMillis = 100L)

        assertEquals("Home NAS", withAlias.displayName)
        assertEquals("AA:BB:CC:DD:EE:02", withEmptyAlias.displayName)
        assertEquals("AA:BB:CC:DD:EE:03", withBlankAlias.displayName)
    }

    @Test
    fun `RECENTLY_USED places used favorites descending by lastUsedAt before unused favorites`() {
        val unused =
            favorite(
                id = "unused",
                createdAtEpochMillis = 500L,
                updatedAtEpochMillis = 999L,
                lastUsedAtEpochMillis = null,
            )
        val usedOlder =
            favorite(
                id = "used-older",
                createdAtEpochMillis = 100L,
                updatedAtEpochMillis = 200L,
                lastUsedAtEpochMillis = 100L,
            )
        val usedZero =
            favorite(
                id = "used-zero",
                createdAtEpochMillis = 100L,
                updatedAtEpochMillis = 200L,
                lastUsedAtEpochMillis = 0L,
            )
        val usedLatest =
            favorite(
                id = "used-latest",
                createdAtEpochMillis = 50L,
                updatedAtEpochMillis = 50L,
                lastUsedAtEpochMillis = 300L,
            )

        val sorted =
            listOf(unused, usedZero, usedOlder, usedLatest)
                .sortedByOrder(FavoriteSortOrder.RECENTLY_USED)

        assertEquals(
            listOf("used-latest", "used-older", "used-zero", "unused"),
            sorted.map { it.id },
        )
    }

    @Test
    fun `RECENTLY_USED breaks ties by updatedAt descending then createdAt descending then id ascending`() {
        val usedTieUpdatedHigher =
            favorite(
                id = "u-1",
                createdAtEpochMillis = 10L,
                updatedAtEpochMillis = 200L,
                lastUsedAtEpochMillis = 500L,
            )
        val usedTieUpdatedLower =
            favorite(
                id = "u-2",
                createdAtEpochMillis = 999L,
                updatedAtEpochMillis = 100L,
                lastUsedAtEpochMillis = 500L,
            )
        val unusedHigherUpdated =
            favorite(
                id = "n-1",
                createdAtEpochMillis = 10L,
                updatedAtEpochMillis = 300L,
                lastUsedAtEpochMillis = null,
            )
        val unusedSameUpdatedHigherCreated =
            favorite(
                id = "n-2",
                createdAtEpochMillis = 250L,
                updatedAtEpochMillis = 200L,
                lastUsedAtEpochMillis = null,
            )
        val unusedSameUpdatedSameCreatedIdB =
            favorite(
                id = "n-b",
                createdAtEpochMillis = 150L,
                updatedAtEpochMillis = 200L,
                lastUsedAtEpochMillis = null,
            )
        val unusedSameUpdatedSameCreatedIdA =
            favorite(
                id = "n-a",
                createdAtEpochMillis = 150L,
                updatedAtEpochMillis = 200L,
                lastUsedAtEpochMillis = null,
            )

        val sorted =
            listOf(
                unusedSameUpdatedSameCreatedIdB,
                usedTieUpdatedLower,
                unusedSameUpdatedHigherCreated,
                unusedSameUpdatedSameCreatedIdA,
                usedTieUpdatedHigher,
                unusedHigherUpdated,
            ).sortedByOrder(FavoriteSortOrder.RECENTLY_USED)

        assertEquals(
            listOf("u-1", "u-2", "n-1", "n-2", "n-a", "n-b"),
            sorted.map { it.id },
        )
    }

    @Test
    fun `REGISTERED sorts by updatedAt descending then createdAt descending then id ascending ignoring lastUsedAt`() {
        val olderUpdatedMostRecentlyUsed =
            favorite(
                id = "older-updated",
                createdAtEpochMillis = 400L,
                updatedAtEpochMillis = 400L,
                lastUsedAtEpochMillis = 9_999L,
            )
        val newerUpdatedNeverUsed =
            favorite(
                id = "newer-updated",
                createdAtEpochMillis = 100L,
                updatedAtEpochMillis = 600L,
                lastUsedAtEpochMillis = null,
            )
        val tieUpdatedHigherCreated =
            favorite(
                id = "tie-created-high",
                createdAtEpochMillis = 350L,
                updatedAtEpochMillis = 500L,
                lastUsedAtEpochMillis = 10L,
            )
        val tieUpdatedCreatedIdB =
            favorite(
                id = "tie-b",
                createdAtEpochMillis = 200L,
                updatedAtEpochMillis = 500L,
                lastUsedAtEpochMillis = 800L,
            )
        val tieUpdatedCreatedIdA =
            favorite(
                id = "tie-a",
                createdAtEpochMillis = 200L,
                updatedAtEpochMillis = 500L,
                lastUsedAtEpochMillis = 50L,
            )

        val sorted =
            listOf(
                olderUpdatedMostRecentlyUsed,
                tieUpdatedCreatedIdB,
                newerUpdatedNeverUsed,
                tieUpdatedCreatedIdA,
                tieUpdatedHigherCreated,
            ).sortedByOrder(FavoriteSortOrder.REGISTERED)

        assertEquals(
            listOf("newer-updated", "tie-created-high", "tie-a", "tie-b", "older-updated"),
            sorted.map { it.id },
        )
    }

    @Test
    fun `ALIAS places non-blank aliases before blank aliases and sorts case-insensitively with deterministic ties`() {
        val gamma =
            favorite(
                id = "gamma",
                macAddress = "AA:BB:CC:DD:EE:01",
                alias = "gamma",
                updatedAtEpochMillis = 100L,
            )
        val beta =
            favorite(
                id = "beta",
                macAddress = "AA:BB:CC:DD:EE:02",
                alias = "Beta",
                updatedAtEpochMillis = 200L,
            )
        val alphaLowerSecondMac =
            favorite(
                id = "alpha-lower-2",
                macAddress = "AA:BB:CC:DD:EE:04",
                alias = "alpha",
                updatedAtEpochMillis = 300L,
            )
        val alphaLowerFirstMac =
            favorite(
                id = "alpha-lower-1",
                macAddress = "AA:BB:CC:DD:EE:03",
                alias = "alpha",
                updatedAtEpochMillis = 100L,
            )
        val alphaUpper =
            favorite(
                id = "alpha-upper",
                macAddress = "AA:BB:CC:DD:EE:05",
                alias = "Alpha",
                updatedAtEpochMillis = 50L,
            )
        val blankHighMac =
            favorite(
                id = "blank-high-mac",
                macAddress = "AA:BB:CC:DD:EE:99",
                alias = "",
                updatedAtEpochMillis = 999L,
            )
        val whitespaceLowMacNewer =
            favorite(
                id = "ws-low-mac-newer",
                macAddress = "AA:BB:CC:DD:EE:00",
                alias = "   ",
                updatedAtEpochMillis = 500L,
            )
        val emptyLowMacOlderIdB =
            favorite(
                id = "empty-low-mac-b",
                macAddress = "AA:BB:CC:DD:EE:00",
                alias = "",
                updatedAtEpochMillis = 300L,
            )
        val emptyLowMacOlderIdA =
            favorite(
                id = "empty-low-mac-a",
                macAddress = "AA:BB:CC:DD:EE:00",
                alias = "",
                updatedAtEpochMillis = 300L,
            )

        val sorted =
            listOf(
                blankHighMac,
                gamma,
                emptyLowMacOlderIdB,
                alphaLowerSecondMac,
                beta,
                whitespaceLowMacNewer,
                alphaLowerFirstMac,
                emptyLowMacOlderIdA,
                alphaUpper,
            ).sortedByOrder(FavoriteSortOrder.ALIAS)

        assertEquals(
            listOf(
                "alpha-upper",
                "alpha-lower-1",
                "alpha-lower-2",
                "beta",
                "gamma",
                "ws-low-mac-newer",
                "empty-low-mac-a",
                "empty-low-mac-b",
                "blank-high-mac",
            ),
            sorted.map { it.id },
        )
    }

    @Test
    fun `sortedByOrder handles empty list for all sort orders`() {
        val empty = emptyList<Favorite>()

        FavoriteSortOrder.entries.forEach { order ->
            assertEquals(emptyList<Favorite>(), empty.sortedByOrder(order))
        }
    }

    @Test
    fun `AppSnapshot sortedFavorites delegates to favoriteSortOrder`() {
        val favA =
            favorite(
                id = "a",
                alias = "Zulu",
                createdAtEpochMillis = 100L,
                updatedAtEpochMillis = 300L,
                lastUsedAtEpochMillis = 100L,
            )
        val favB =
            favorite(
                id = "b",
                alias = "Alpha",
                createdAtEpochMillis = 200L,
                updatedAtEpochMillis = 200L,
                lastUsedAtEpochMillis = 500L,
            )
        val favC =
            favorite(
                id = "c",
                alias = "Middle",
                createdAtEpochMillis = 150L,
                updatedAtEpochMillis = 400L,
                lastUsedAtEpochMillis = null,
            )
        val favorites = listOf(favA, favB, favC)

        assertEquals(
            listOf("b", "a", "c"),
            AppSnapshot(favorites = favorites, favoriteSortOrder = FavoriteSortOrder.RECENTLY_USED)
                .sortedFavorites
                .map { it.id },
        )
        assertEquals(
            listOf("c", "a", "b"),
            AppSnapshot(favorites = favorites, favoriteSortOrder = FavoriteSortOrder.REGISTERED)
                .sortedFavorites
                .map { it.id },
        )
        assertEquals(
            listOf("b", "c", "a"),
            AppSnapshot(favorites = favorites, favoriteSortOrder = FavoriteSortOrder.ALIAS)
                .sortedFavorites
                .map { it.id },
        )
    }

    @Test
    fun `AppSnapshot sortedHistories sorts by sentAt descending then id ascending`() {
        val oldest = history(id = "h-1", sentAtEpochMillis = 100L)
        val sameTimeB = history(id = "h-b", sentAtEpochMillis = 300L)
        val sameTimeA = history(id = "h-a", sentAtEpochMillis = 300L)
        val newest = history(id = "h-9", sentAtEpochMillis = 500L)

        val snapshot = AppSnapshot(histories = listOf(oldest, sameTimeB, newest, sameTimeA))

        assertEquals(
            listOf("h-9", "h-a", "h-b", "h-1"),
            snapshot.sortedHistories.map { it.id },
        )
        assertEquals(emptyList<SendHistory>(), AppSnapshot().sortedHistories)
    }

    @Test
    fun `AppSnapshot selectedFavorite returns matching favorite or null`() {
        val fav1 = favorite(id = "fav-1", alias = "Desktop")
        val fav2 = favorite(id = "fav-2", alias = "NAS")

        val selected =
            AppSnapshot(
                favorites = listOf(fav1, fav2),
                selectedFavoriteId = "fav-2",
            )
        val missing =
            AppSnapshot(
                favorites = listOf(fav1, fav2),
                selectedFavoriteId = "non-existent",
            )
        val none =
            AppSnapshot(
                favorites = listOf(fav1, fav2),
                selectedFavoriteId = null,
            )

        assertEquals(fav2, selected.selectedFavorite)
        assertNull(missing.selectedFavorite)
        assertNull(none.selectedFavorite)
    }

    private fun favorite(
        id: String,
        macAddress: String = "AA:BB:CC:DD:EE:FF",
        alias: String = "",
        createdAtEpochMillis: Long = 100L,
        updatedAtEpochMillis: Long = createdAtEpochMillis,
        lastUsedAtEpochMillis: Long? = null,
    ): Favorite =
        Favorite(
            id = id,
            target = WolTarget(macAddress = macAddress),
            alias = alias,
            createdAtEpochMillis = createdAtEpochMillis,
            updatedAtEpochMillis = updatedAtEpochMillis,
            lastUsedAtEpochMillis = lastUsedAtEpochMillis,
        )

    private fun history(
        id: String,
        macAddress: String = "AA:BB:CC:DD:EE:FF",
        alias: String = "",
        sentAtEpochMillis: Long,
    ): SendHistory =
        SendHistory(
            id = id,
            target = WolTarget(macAddress = macAddress),
            alias = alias,
            sentAtEpochMillis = sentAtEpochMillis,
        )
}
