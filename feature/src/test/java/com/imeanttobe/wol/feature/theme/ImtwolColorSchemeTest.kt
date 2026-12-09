package com.imeanttobe.wol.feature.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.imeanttobe.wol.domain.model.ThemeMode
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ImtwolColorSchemeTest {
    @Test
    fun lightColorSchemeMatchesBrandPalette() {
        assertEquals(Indigo, LightColorScheme.primary)
        assertEquals(Cream, LightColorScheme.onPrimary)
        assertEquals(IndigoContainerLight, LightColorScheme.primaryContainer)
        assertEquals(IndigoEnhanced, LightColorScheme.onPrimaryContainer)
        assertEquals(Teal, LightColorScheme.secondary)
        assertEquals(Cream, LightColorScheme.onSecondary)
        assertEquals(TealContainerLight, LightColorScheme.secondaryContainer)
        assertEquals(OnTealContainerLight, LightColorScheme.onSecondaryContainer)
        assertEquals(Amber, LightColorScheme.tertiary)
        assertEquals(Cream, LightColorScheme.onTertiary)
        assertEquals(AmberContainerLight, LightColorScheme.tertiaryContainer)
        assertEquals(OnAmberContainerLight, LightColorScheme.onTertiaryContainer)
        assertEquals(Rose, LightColorScheme.error)
        assertEquals(Cream, LightColorScheme.onError)
        assertEquals(RoseContainerLight, LightColorScheme.errorContainer)
        assertEquals(OnRoseContainerLight, LightColorScheme.onErrorContainer)
        assertEquals(Cream, LightColorScheme.background)
        assertEquals(OnCream, LightColorScheme.onBackground)
        assertEquals(Cream, LightColorScheme.surface)
        assertEquals(OnCream, LightColorScheme.onSurface)
        assertEquals(SurfaceVariantLight, LightColorScheme.surfaceVariant)
        assertEquals(OnSurfaceVariantLight, LightColorScheme.onSurfaceVariant)
        assertEquals(SurfaceContainerLowestLight, LightColorScheme.surfaceContainerLowest)
        assertEquals(SurfaceContainerLowLight, LightColorScheme.surfaceContainerLow)
        assertEquals(SurfaceContainerLight, LightColorScheme.surfaceContainer)
        assertEquals(SurfaceContainerHighLight, LightColorScheme.surfaceContainerHigh)
        assertEquals(SurfaceContainerHighestLight, LightColorScheme.surfaceContainerHighest)
        assertEquals(OutlineLight, LightColorScheme.outline)
        assertEquals(OutlineVariantLight, LightColorScheme.outlineVariant)
        assertEquals(InverseSurfaceLight, LightColorScheme.inverseSurface)
        assertEquals(Cream, LightColorScheme.inverseOnSurface)
        assertEquals(InversePrimaryLight, LightColorScheme.inversePrimary)
        assertEquals(ScrimColor, LightColorScheme.scrim)
    }

    @Test
    fun darkColorSchemeMatchesBrandPalette() {
        assertEquals(IndigoDark, DarkColorScheme.primary)
        assertEquals(IndigoEnhanced, DarkColorScheme.onPrimary)
        assertEquals(IndigoContainerDark, DarkColorScheme.primaryContainer)
        assertEquals(OnIndigoContainerDark, DarkColorScheme.onPrimaryContainer)
        assertEquals(TealDark, DarkColorScheme.secondary)
        assertEquals(OnTealDark, DarkColorScheme.onSecondary)
        assertEquals(TealContainerDark, DarkColorScheme.secondaryContainer)
        assertEquals(OnTealContainerDark, DarkColorScheme.onSecondaryContainer)
        assertEquals(AmberDark, DarkColorScheme.tertiary)
        assertEquals(OnAmberDark, DarkColorScheme.onTertiary)
        assertEquals(AmberContainerDark, DarkColorScheme.tertiaryContainer)
        assertEquals(OnAmberContainerDark, DarkColorScheme.onTertiaryContainer)
        assertEquals(RoseDark, DarkColorScheme.error)
        assertEquals(OnRoseDark, DarkColorScheme.onError)
        assertEquals(RoseContainerDark, DarkColorScheme.errorContainer)
        assertEquals(OnRoseContainerDark, DarkColorScheme.onErrorContainer)
        assertEquals(SurfaceDark, DarkColorScheme.background)
        assertEquals(OnSurfaceDark, DarkColorScheme.onBackground)
        assertEquals(SurfaceDark, DarkColorScheme.surface)
        assertEquals(OnSurfaceDark, DarkColorScheme.onSurface)
        assertEquals(SurfaceVariantDark, DarkColorScheme.surfaceVariant)
        assertEquals(OnSurfaceVariantDark, DarkColorScheme.onSurfaceVariant)
        assertEquals(SurfaceContainerLowestDark, DarkColorScheme.surfaceContainerLowest)
        assertEquals(SurfaceContainerLowDark, DarkColorScheme.surfaceContainerLow)
        assertEquals(SurfaceContainerDark, DarkColorScheme.surfaceContainer)
        assertEquals(SurfaceContainerHighDark, DarkColorScheme.surfaceContainerHigh)
        assertEquals(SurfaceContainerHighestDark, DarkColorScheme.surfaceContainerHighest)
        assertEquals(OutlineDark, DarkColorScheme.outline)
        assertEquals(OutlineVariantDark, DarkColorScheme.outlineVariant)
        assertEquals(InverseSurfaceDark, DarkColorScheme.inverseSurface)
        assertEquals(InverseOnSurfaceDark, DarkColorScheme.inverseOnSurface)
        assertEquals(Indigo, DarkColorScheme.inversePrimary)
        assertEquals(ScrimColor, DarkColorScheme.scrim)
    }

    @Test
    fun typographyMatchesDesignScale() {
        assertEquals(FontFamily.Default, Typography.headlineLarge.fontFamily)
        assertEquals(FontWeight.Bold, Typography.headlineLarge.fontWeight)
        assertEquals(32.sp, Typography.headlineLarge.fontSize)
        assertEquals(40.sp, Typography.headlineLarge.lineHeight)
        assertEquals((-0.5).sp, Typography.headlineLarge.letterSpacing)

        assertEquals(FontWeight.SemiBold, Typography.titleLarge.fontWeight)
        assertEquals(22.sp, Typography.titleLarge.fontSize)
        assertEquals(28.sp, Typography.titleLarge.lineHeight)
        assertEquals(0.sp, Typography.titleLarge.letterSpacing)

        assertEquals(FontWeight.SemiBold, Typography.titleMedium.fontWeight)
        assertEquals(16.sp, Typography.titleMedium.fontSize)
        assertEquals(24.sp, Typography.titleMedium.lineHeight)
        assertEquals(0.15.sp, Typography.titleMedium.letterSpacing)

        assertEquals(FontWeight.Normal, Typography.bodyLarge.fontWeight)
        assertEquals(16.sp, Typography.bodyLarge.fontSize)
        assertEquals(24.sp, Typography.bodyLarge.lineHeight)
        assertEquals(0.25.sp, Typography.bodyLarge.letterSpacing)

        assertEquals(FontWeight.Normal, Typography.bodyMedium.fontWeight)
        assertEquals(14.sp, Typography.bodyMedium.fontSize)
        assertEquals(20.sp, Typography.bodyMedium.lineHeight)
        assertEquals(0.25.sp, Typography.bodyMedium.letterSpacing)

        assertEquals(FontWeight.SemiBold, Typography.labelLarge.fontWeight)
        assertEquals(14.sp, Typography.labelLarge.fontSize)
        assertEquals(20.sp, Typography.labelLarge.lineHeight)
        assertEquals(0.1.sp, Typography.labelLarge.letterSpacing)

        assertEquals(FontWeight.Medium, Typography.labelMedium.fontWeight)
        assertEquals(12.sp, Typography.labelMedium.fontSize)
        assertEquals(16.sp, Typography.labelMedium.lineHeight)
        assertEquals(0.4.sp, Typography.labelMedium.letterSpacing)
    }

    @Test
    fun extendedColorsMatchEnhancedBrandContrastTokens() {
        assertEquals(OnCreamEnhanced, LightExtendedColors.onSurfaceEnhanced)
        assertEquals(Cream, DarkExtendedColors.onSurfaceEnhanced)
    }

    @Test
    fun resolveBrandColorSchemeSelectsExpectedSchemeForThemeMode() {
        assertEquals(
            DarkColorScheme,
            resolveBrandColorScheme(themeMode = ThemeMode.SYSTEM, isSystemInDarkTheme = true),
        )
        assertEquals(
            LightColorScheme,
            resolveBrandColorScheme(themeMode = ThemeMode.SYSTEM, isSystemInDarkTheme = false),
        )
        assertEquals(
            LightColorScheme,
            resolveBrandColorScheme(themeMode = ThemeMode.LIGHT, isSystemInDarkTheme = true),
        )
        assertEquals(
            LightColorScheme,
            resolveBrandColorScheme(themeMode = ThemeMode.LIGHT, isSystemInDarkTheme = false),
        )
        assertEquals(
            DarkColorScheme,
            resolveBrandColorScheme(themeMode = ThemeMode.DARK, isSystemInDarkTheme = true),
        )
        assertEquals(
            DarkColorScheme,
            resolveBrandColorScheme(themeMode = ThemeMode.DARK, isSystemInDarkTheme = false),
        )
    }

    @Test
    fun brandColorPairsMeetWcagAaContrast() {
        val schemes = listOf(
            SchemeCase("Light", LightColorScheme, LightExtendedColors),
            SchemeCase("Dark", DarkColorScheme, DarkExtendedColors),
        )

        for ((label, scheme, extended) in schemes) {
            val textPairs = listOf(
                "primary/onPrimary" to (scheme.primary to scheme.onPrimary),
                "primary/surface" to (scheme.primary to scheme.surface),
                "primaryContainer/onPrimaryContainer" to (scheme.primaryContainer to scheme.onPrimaryContainer),
                "secondary/onSecondary" to (scheme.secondary to scheme.onSecondary),
                "secondary/surface" to (scheme.secondary to scheme.surface),
                "secondaryContainer/onSecondaryContainer" to (scheme.secondaryContainer to scheme.onSecondaryContainer),
                "tertiary/onTertiary" to (scheme.tertiary to scheme.onTertiary),
                "tertiary/surface" to (scheme.tertiary to scheme.surface),
                "tertiaryContainer/onTertiaryContainer" to (scheme.tertiaryContainer to scheme.onTertiaryContainer),
                "error/onError" to (scheme.error to scheme.onError),
                "error/surface" to (scheme.error to scheme.surface),
                "errorContainer/onErrorContainer" to (scheme.errorContainer to scheme.onErrorContainer),
                "onSurface/surface" to (scheme.onSurface to scheme.surface),
                "onSurfaceVariant/surface" to (scheme.onSurfaceVariant to scheme.surface),
                "onSurface/surfaceContainerLow" to (scheme.onSurface to scheme.surfaceContainerLow),
                "onSurfaceVariant/surfaceContainerLow" to (scheme.onSurfaceVariant to scheme.surfaceContainerLow),
                "onSurface/surfaceContainer" to (scheme.onSurface to scheme.surfaceContainer),
                "onSurface/surfaceContainerHigh" to (scheme.onSurface to scheme.surfaceContainerHigh),
                "onSurfaceVariant/surfaceContainerHigh" to (scheme.onSurfaceVariant to scheme.surfaceContainerHigh),
                "inverseOnSurface/inverseSurface" to (scheme.inverseOnSurface to scheme.inverseSurface),
                "inversePrimary/inverseSurface" to (scheme.inversePrimary to scheme.inverseSurface),
                "onSurfaceEnhanced/surface" to (extended.onSurfaceEnhanced to scheme.surface),
            )

            for ((pairName, colors) in textPairs) {
                val ratio = contrastRatio(colors.first, colors.second)
                assertTrue(
                    "$label $pairName contrast ratio $ratio is below WCAG AA 4.5",
                    ratio >= 4.5,
                )
            }

            val uiPairs = listOf(
                "outline/surface" to (scheme.outline to scheme.surface),
                "outline/surfaceContainerLow" to (scheme.outline to scheme.surfaceContainerLow),
            )

            for ((pairName, colors) in uiPairs) {
                val ratio = contrastRatio(colors.first, colors.second)
                assertTrue(
                    "$label $pairName contrast ratio $ratio is below WCAG AA UI 3.0",
                    ratio >= 3.0,
                )
            }
        }
    }

    private data class SchemeCase(
        val label: String,
        val scheme: ColorScheme,
        val extended: ImtwolExtendedColors,
    )

    private fun contrastRatio(first: Color, second: Color): Double {
        val l1 = relativeLuminance(first)
        val l2 = relativeLuminance(second)
        return (max(l1, l2) + 0.05) / (min(l1, l2) + 0.05)
    }

    private fun relativeLuminance(color: Color): Double {
        val r = linearizeChannel(color.red.toDouble())
        val g = linearizeChannel(color.green.toDouble())
        val b = linearizeChannel(color.blue.toDouble())
        return 0.2126 * r + 0.7152 * g + 0.0722 * b
    }

    private fun linearizeChannel(channel: Double): Double =
        if (channel <= 0.04045) channel / 12.92 else ((channel + 0.055) / 1.055).pow(2.4)
}
