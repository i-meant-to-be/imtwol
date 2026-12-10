package com.imeanttobe.wol.navigation

import androidx.navigation3.runtime.NavKey
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ImtwolRouteNavigationTest {
    @Test
    fun replaceWithMainRemovesSplashFromBackStack() {
        val backStack = mutableListOf<NavKey>(ImtwolRoute.Splash)

        backStack.replaceWithMain()

        assertEquals(listOf<NavKey>(ImtwolRoute.Main), backStack)
    }

    @Test
    fun navigateToFavoriteAddPushesNewAndEditRoutesWithoutImmediateDuplicate() {
        val backStack = mutableListOf<NavKey>(ImtwolRoute.Main)

        backStack.navigateToFavoriteAdd(null)
        backStack.navigateToFavoriteAdd(null)

        assertEquals(
            listOf<NavKey>(ImtwolRoute.Main, ImtwolRoute.FavoriteAdd(favoriteId = null)),
            backStack,
        )

        backStack.navigateToFavoriteAdd("fav-1")
        backStack.navigateToFavoriteAdd("fav-1")

        assertEquals(
            listOf<NavKey>(
                ImtwolRoute.Main,
                ImtwolRoute.FavoriteAdd(favoriteId = null),
                ImtwolRoute.FavoriteAdd(favoriteId = "fav-1"),
            ),
            backStack,
        )
    }

    @Test
    fun navigateBackPopsTopEntryOnlyWhenMoreThanOneEntryRemains() {
        val backStack = mutableListOf<NavKey>(
            ImtwolRoute.Main,
            ImtwolRoute.FavoriteAdd(favoriteId = "fav-1"),
        )

        assertTrue(backStack.navigateBack())
        assertEquals(listOf<NavKey>(ImtwolRoute.Main), backStack)

        assertFalse(backStack.navigateBack())
        assertEquals(listOf<NavKey>(ImtwolRoute.Main), backStack)
    }
}
