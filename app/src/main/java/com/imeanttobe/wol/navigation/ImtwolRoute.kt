package com.imeanttobe.wol.navigation

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

sealed interface ImtwolRoute : NavKey {
    @Serializable
    data object Splash : ImtwolRoute

    @Serializable
    data object Main : ImtwolRoute

    @Serializable
    data class FavoriteAdd(
        val favoriteId: String? = null,
    ) : ImtwolRoute
}

internal fun MutableList<NavKey>.replaceWithMain() {
    clear()
    add(ImtwolRoute.Main)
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
