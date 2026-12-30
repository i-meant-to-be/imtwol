package com.imeanttobe.wol.navigation

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.ExperimentalSerializationApi
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ImtwolRouteNavigationTest {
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
        val backStack =
            mutableListOf<NavKey>(
                ImtwolRoute.Main,
                ImtwolRoute.FavoriteAdd(favoriteId = "fav-1"),
            )

        assertTrue(backStack.navigateBack())
        assertEquals(listOf<NavKey>(ImtwolRoute.Main), backStack)

        assertFalse(backStack.navigateBack())
        assertEquals(listOf<NavKey>(ImtwolRoute.Main), backStack)
    }

    @Test
    fun clearToMainRemovesStackedEntriesAndKeepsMainRoot() {
        val backStack =
            mutableListOf<NavKey>(
                ImtwolRoute.Main,
                ImtwolRoute.FavoriteAdd(favoriteId = null),
                ImtwolRoute.FavoriteAdd(favoriteId = "fav-1"),
            )

        backStack.clearToMain()

        assertEquals(listOf<NavKey>(ImtwolRoute.Main), backStack)

        backStack.clearToMain()

        assertEquals(listOf<NavKey>(ImtwolRoute.Main), backStack)
    }

    @Test
    fun routesDeclareStableExplicitSerialNames() {
        assertEquals(
            "main",
            ImtwolRoute.Main
                .serializer()
                .descriptor.serialName,
        )
        assertEquals(
            "favorite_add",
            ImtwolRoute.FavoriteAdd
                .serializer()
                .descriptor.serialName,
        )
    }

    @OptIn(ExperimentalSerializationApi::class)
    @Test
    fun savedStateConfigurationRegistersAllRoutesPolymorphically() {
        val serializersModule = ImtwolNavSavedStateConfiguration.serializersModule
        val routes =
            listOf(
                "main" to ImtwolRoute.Main,
                "favorite_add" to ImtwolRoute.FavoriteAdd(favoriteId = null),
                "favorite_add" to ImtwolRoute.FavoriteAdd(favoriteId = "fav-1"),
            )

        routes.forEach { (expectedSerialName, route) ->
            val serializationStrategy =
                serializersModule.getPolymorphic(
                    baseClass = NavKey::class,
                    value = route,
                )
            assertNotNull("Missing serialization strategy for $route", serializationStrategy)
            assertEquals(expectedSerialName, serializationStrategy?.descriptor?.serialName)

            val deserializationStrategy =
                serializersModule.getPolymorphic(
                    baseClass = NavKey::class,
                    serializedClassName = expectedSerialName,
                )
            assertNotNull("Missing deserialization strategy for $expectedSerialName", deserializationStrategy)
            assertEquals(expectedSerialName, deserializationStrategy?.descriptor?.serialName)
        }
    }
}
