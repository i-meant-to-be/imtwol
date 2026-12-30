package com.imeanttobe.wol.navigation

import androidx.navigation3.runtime.NavKey
import androidx.savedstate.serialization.SavedStateConfiguration
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.modules.SerializersModule
import kotlinx.serialization.modules.polymorphic

sealed interface ImtwolRoute : NavKey {
    @Serializable
    @SerialName("main")
    data object Main : ImtwolRoute

    @Serializable
    @SerialName("favorite_add")
    data class FavoriteAdd(
        val favoriteId: String? = null,
    ) : ImtwolRoute
}

internal val ImtwolNavSavedStateConfiguration =
    SavedStateConfiguration {
        serializersModule =
            SerializersModule {
                polymorphic(NavKey::class) {
                    subclass(ImtwolRoute.Main::class, ImtwolRoute.Main.serializer())
                    subclass(ImtwolRoute.FavoriteAdd::class, ImtwolRoute.FavoriteAdd.serializer())
                }
            }
    }

internal fun MutableList<NavKey>.navigateToFavoriteAdd(favoriteId: String? = null) {
    val destination = ImtwolRoute.FavoriteAdd(favoriteId = favoriteId)
    if (lastOrNull() != destination) {
        add(destination)
    }
}

internal fun MutableList<NavKey>.navigateBack(): Boolean {
    if (size <= 1) {
        return false
    }
    removeAt(lastIndex)
    return true
}

internal fun MutableList<NavKey>.clearToMain() {
    if (size == 1 && firstOrNull() == ImtwolRoute.Main) return

    clear()
    add(ImtwolRoute.Main)
}
