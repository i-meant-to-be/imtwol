package com.imeanttobe.wol.feature.theme

import com.imeanttobe.wol.domain.model.ThemeMode
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemeModeResolutionTest {
    @Test
    fun systemThemeReturnsTrueWhenSystemInDarkTheme() {
        assertTrue(ThemeMode.SYSTEM.isDarkTheme(isSystemInDarkTheme = true))
    }

    @Test
    fun systemThemeReturnsFalseWhenSystemNotInDarkTheme() {
        assertFalse(ThemeMode.SYSTEM.isDarkTheme(isSystemInDarkTheme = false))
    }

    @Test
    fun lightThemeReturnsFalseWhenSystemInDarkTheme() {
        assertFalse(ThemeMode.LIGHT.isDarkTheme(isSystemInDarkTheme = true))
    }

    @Test
    fun lightThemeReturnsFalseWhenSystemNotInDarkTheme() {
        assertFalse(ThemeMode.LIGHT.isDarkTheme(isSystemInDarkTheme = false))
    }

    @Test
    fun darkThemeReturnsTrueWhenSystemInDarkTheme() {
        assertTrue(ThemeMode.DARK.isDarkTheme(isSystemInDarkTheme = true))
    }

    @Test
    fun darkThemeReturnsTrueWhenSystemNotInDarkTheme() {
        assertTrue(ThemeMode.DARK.isDarkTheme(isSystemInDarkTheme = false))
    }
}
