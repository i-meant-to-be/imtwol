package com.imeanttobe.wol.feature.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import com.imeanttobe.wol.domain.model.ThemeMode

@Immutable
data class ImtwolColors(
    val background: Color,
    val onBackground: Color,
    val surface: Color,
    val surfaceElevated: Color,
    val onBackgroundMuted: Color,
    val border: Color,
    val divider: Color,
    val brand: Color,
    val onBrand: Color,
    val success: Color,
    val onSuccess: Color,
    val successSurface: Color,
    val onSuccessSurface: Color,
    val warning: Color,
    val onWarning: Color,
    val warningSurface: Color,
    val onWarningSurface: Color,
    val error: Color,
    val onError: Color,
    val errorSurface: Color,
    val onErrorSurface: Color,
    val inverseSurface: Color,
    val onInverseSurface: Color,
    val inverseBrand: Color,
    val scrim: Color,
)

internal val LightImtwolColors =
    ImtwolColors(
        background = Cream,
        onBackground = OnCream,
        surface = SurfaceLight,
        surfaceElevated = SurfaceElevatedLight,
        onBackgroundMuted = OnBackgroundMutedLight,
        border = BorderLight,
        divider = DividerLight,
        brand = Indigo,
        onBrand = Cream,
        success = Teal,
        onSuccess = Cream,
        successSurface = SuccessSurfaceLight,
        onSuccessSurface = OnSuccessSurfaceLight,
        warning = Amber,
        onWarning = Cream,
        warningSurface = WarningSurfaceLight,
        onWarningSurface = OnWarningSurfaceLight,
        error = Rose,
        onError = Cream,
        errorSurface = ErrorSurfaceLight,
        onErrorSurface = OnErrorSurfaceLight,
        inverseSurface = OnCream,
        onInverseSurface = Cream,
        inverseBrand = BrandDark,
        scrim = ScrimColor,
    )

internal val DarkImtwolColors =
    ImtwolColors(
        background = BackgroundDark,
        onBackground = OnBackgroundDark,
        surface = SurfaceDark,
        surfaceElevated = SurfaceElevatedDark,
        onBackgroundMuted = OnBackgroundMutedDark,
        border = BorderDark,
        divider = DividerDark,
        brand = BrandDark,
        onBrand = IndigoDeep,
        success = SuccessDark,
        onSuccess = OnSuccessDark,
        successSurface = SuccessSurfaceDark,
        onSuccessSurface = OnSuccessSurfaceDark,
        warning = WarningDark,
        onWarning = OnWarningDark,
        warningSurface = WarningSurfaceDark,
        onWarningSurface = OnWarningSurfaceDark,
        error = ErrorDark,
        onError = OnErrorDark,
        errorSurface = ErrorSurfaceDark,
        onErrorSurface = OnErrorSurfaceDark,
        inverseSurface = OnBackgroundDark,
        onInverseSurface = OnCream,
        inverseBrand = Indigo,
        scrim = ScrimColor,
    )

private val LocalImtwolColors = staticCompositionLocalOf { LightImtwolColors }

object ImtwolTheme {
    val colors: ImtwolColors
        @Composable
        @ReadOnlyComposable
        get() = LocalImtwolColors.current
}

fun ThemeMode.isDarkTheme(isSystemInDarkTheme: Boolean): Boolean =
    when (this) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

internal fun resolveImtwolColors(
    themeMode: ThemeMode,
    isSystemInDarkTheme: Boolean,
): ImtwolColors = if (themeMode.isDarkTheme(isSystemInDarkTheme)) DarkImtwolColors else LightImtwolColors

internal fun ImtwolColors.toMaterialColorScheme(isDark: Boolean): ColorScheme =
    if (isDark) {
        darkColorScheme(
            primary = brand,
            onPrimary = onBrand,
            primaryContainer = brand,
            onPrimaryContainer = onBrand,
            secondary = onBackground,
            onSecondary = background,
            secondaryContainer = surfaceElevated,
            onSecondaryContainer = onBackground,
            tertiary = onBackground,
            onTertiary = background,
            tertiaryContainer = surfaceElevated,
            onTertiaryContainer = onBackground,
            error = error,
            onError = onError,
            errorContainer = errorSurface,
            onErrorContainer = onErrorSurface,
            background = background,
            onBackground = onBackground,
            surface = background,
            onSurface = onBackground,
            surfaceVariant = surfaceElevated,
            onSurfaceVariant = onBackgroundMuted,
            surfaceContainerLowest = background,
            surfaceContainerLow = surface,
            surfaceContainer = surface,
            surfaceContainerHigh = surfaceElevated,
            surfaceContainerHighest = surfaceElevated,
            outline = border,
            outlineVariant = divider,
            inverseSurface = inverseSurface,
            inverseOnSurface = onInverseSurface,
            inversePrimary = inverseBrand,
            scrim = scrim,
        )
    } else {
        lightColorScheme(
            primary = brand,
            onPrimary = onBrand,
            primaryContainer = brand,
            onPrimaryContainer = onBrand,
            secondary = onBackground,
            onSecondary = background,
            secondaryContainer = surfaceElevated,
            onSecondaryContainer = onBackground,
            tertiary = onBackground,
            onTertiary = background,
            tertiaryContainer = surfaceElevated,
            onTertiaryContainer = onBackground,
            error = error,
            onError = onError,
            errorContainer = errorSurface,
            onErrorContainer = onErrorSurface,
            background = background,
            onBackground = onBackground,
            surface = background,
            onSurface = onBackground,
            surfaceVariant = surfaceElevated,
            onSurfaceVariant = onBackgroundMuted,
            surfaceContainerLowest = background,
            surfaceContainerLow = surface,
            surfaceContainer = surface,
            surfaceContainerHigh = surfaceElevated,
            surfaceContainerHighest = surfaceElevated,
            outline = border,
            outlineVariant = divider,
            inverseSurface = inverseSurface,
            inverseOnSurface = onInverseSurface,
            inversePrimary = inverseBrand,
            scrim = scrim,
        )
    }

@Composable
fun ImtwolTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    content: @Composable () -> Unit,
) {
    val systemDarkTheme = isSystemInDarkTheme()
    val darkTheme = themeMode.isDarkTheme(systemDarkTheme)
    val colors = resolveImtwolColors(themeMode, systemDarkTheme)

    CompositionLocalProvider(LocalImtwolColors provides colors) {
        MaterialTheme(
            colorScheme = colors.toMaterialColorScheme(isDark = darkTheme),
            typography = Typography,
            content = content,
        )
    }
}
