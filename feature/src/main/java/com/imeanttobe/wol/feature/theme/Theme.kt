package com.imeanttobe.wol.feature.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import com.imeanttobe.wol.domain.model.ThemeMode

@Immutable
data class ImtwolExtendedColors(
    val onSurfaceEnhanced: Color,
)

internal val LightExtendedColors = ImtwolExtendedColors(
    onSurfaceEnhanced = OnCreamEnhanced,
)

internal val DarkExtendedColors = ImtwolExtendedColors(
    onSurfaceEnhanced = Cream,
)

private val LocalImtwolExtendedColors = staticCompositionLocalOf { LightExtendedColors }

object ImtwolTheme {
    val extendedColors: ImtwolExtendedColors
        @Composable
        @ReadOnlyComposable
        get() = LocalImtwolExtendedColors.current
}

internal val LightColorScheme = lightColorScheme(
    primary = Indigo,
    onPrimary = Cream,
    primaryContainer = IndigoContainerLight,
    onPrimaryContainer = IndigoEnhanced,
    secondary = Teal,
    onSecondary = Cream,
    secondaryContainer = TealContainerLight,
    onSecondaryContainer = OnTealContainerLight,
    tertiary = Amber,
    onTertiary = Cream,
    tertiaryContainer = AmberContainerLight,
    onTertiaryContainer = OnAmberContainerLight,
    error = Rose,
    onError = Cream,
    errorContainer = RoseContainerLight,
    onErrorContainer = OnRoseContainerLight,
    background = Cream,
    onBackground = OnCream,
    surface = Cream,
    onSurface = OnCream,
    surfaceVariant = SurfaceVariantLight,
    onSurfaceVariant = OnSurfaceVariantLight,
    surfaceContainerLowest = SurfaceContainerLowestLight,
    surfaceContainerLow = SurfaceContainerLowLight,
    surfaceContainer = SurfaceContainerLight,
    surfaceContainerHigh = SurfaceContainerHighLight,
    surfaceContainerHighest = SurfaceContainerHighestLight,
    outline = OutlineLight,
    outlineVariant = OutlineVariantLight,
    inverseSurface = InverseSurfaceLight,
    inverseOnSurface = Cream,
    inversePrimary = InversePrimaryLight,
    scrim = ScrimColor,
)

internal val DarkColorScheme = darkColorScheme(
    primary = IndigoDark,
    onPrimary = IndigoEnhanced,
    primaryContainer = IndigoContainerDark,
    onPrimaryContainer = OnIndigoContainerDark,
    secondary = TealDark,
    onSecondary = OnTealDark,
    secondaryContainer = TealContainerDark,
    onSecondaryContainer = OnTealContainerDark,
    tertiary = AmberDark,
    onTertiary = OnAmberDark,
    tertiaryContainer = AmberContainerDark,
    onTertiaryContainer = OnAmberContainerDark,
    error = RoseDark,
    onError = OnRoseDark,
    errorContainer = RoseContainerDark,
    onErrorContainer = OnRoseContainerDark,
    background = SurfaceDark,
    onBackground = OnSurfaceDark,
    surface = SurfaceDark,
    onSurface = OnSurfaceDark,
    surfaceVariant = SurfaceVariantDark,
    onSurfaceVariant = OnSurfaceVariantDark,
    surfaceContainerLowest = SurfaceContainerLowestDark,
    surfaceContainerLow = SurfaceContainerLowDark,
    surfaceContainer = SurfaceContainerDark,
    surfaceContainerHigh = SurfaceContainerHighDark,
    surfaceContainerHighest = SurfaceContainerHighestDark,
    outline = OutlineDark,
    outlineVariant = OutlineVariantDark,
    inverseSurface = InverseSurfaceDark,
    inverseOnSurface = InverseOnSurfaceDark,
    inversePrimary = Indigo,
    scrim = ScrimColor,
)

internal fun ThemeMode.isDarkTheme(isSystemInDarkTheme: Boolean): Boolean = when (this) {
    ThemeMode.SYSTEM -> isSystemInDarkTheme
    ThemeMode.LIGHT -> false
    ThemeMode.DARK -> true
}

internal fun resolveBrandColorScheme(
    themeMode: ThemeMode,
    isSystemInDarkTheme: Boolean,
): ColorScheme = if (themeMode.isDarkTheme(isSystemInDarkTheme)) DarkColorScheme else LightColorScheme

@Composable
fun ImtwolTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit,
) {
    val systemDarkTheme = isSystemInDarkTheme()
    val darkTheme = themeMode.isDarkTheme(systemDarkTheme)
    val colorScheme = if (dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val context = LocalContext.current
        if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    } else {
        resolveBrandColorScheme(themeMode, systemDarkTheme)
    }
    val extendedColors = if (darkTheme) DarkExtendedColors else LightExtendedColors

    CompositionLocalProvider(LocalImtwolExtendedColors provides extendedColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            content = content,
        )
    }
}
