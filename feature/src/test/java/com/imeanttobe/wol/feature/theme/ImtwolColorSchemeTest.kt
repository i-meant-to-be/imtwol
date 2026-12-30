package com.imeanttobe.wol.feature.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.imeanttobe.wol.domain.model.ThemeMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

class ImtwolColorSchemeTest {
    @Test
    fun lightColorsMatchProjectPalette() {
        assertEquals(Cream, LightImtwolColors.background)
        assertEquals(OnCream, LightImtwolColors.onBackground)
        assertEquals(SurfaceLight, LightImtwolColors.surface)
        assertEquals(SurfaceElevatedLight, LightImtwolColors.surfaceElevated)
        assertEquals(OnBackgroundMutedLight, LightImtwolColors.onBackgroundMuted)
        assertEquals(BorderLight, LightImtwolColors.border)
        assertEquals(DividerLight, LightImtwolColors.divider)
        assertEquals(Indigo, LightImtwolColors.brand)
        assertEquals(Cream, LightImtwolColors.onBrand)
        assertEquals(Teal, LightImtwolColors.success)
        assertEquals(Cream, LightImtwolColors.onSuccess)
        assertEquals(SuccessSurfaceLight, LightImtwolColors.successSurface)
        assertEquals(OnSuccessSurfaceLight, LightImtwolColors.onSuccessSurface)
        assertEquals(Amber, LightImtwolColors.warning)
        assertEquals(Cream, LightImtwolColors.onWarning)
        assertEquals(WarningSurfaceLight, LightImtwolColors.warningSurface)
        assertEquals(OnWarningSurfaceLight, LightImtwolColors.onWarningSurface)
        assertEquals(Rose, LightImtwolColors.error)
        assertEquals(Cream, LightImtwolColors.onError)
        assertEquals(ErrorSurfaceLight, LightImtwolColors.errorSurface)
        assertEquals(OnErrorSurfaceLight, LightImtwolColors.onErrorSurface)
        assertEquals(OnCream, LightImtwolColors.inverseSurface)
        assertEquals(Cream, LightImtwolColors.onInverseSurface)
        assertEquals(BrandDark, LightImtwolColors.inverseBrand)
        assertEquals(ScrimColor, LightImtwolColors.scrim)
    }

    @Test
    fun darkColorsMatchProjectPalette() {
        assertEquals(BackgroundDark, DarkImtwolColors.background)
        assertEquals(OnBackgroundDark, DarkImtwolColors.onBackground)
        assertEquals(SurfaceDark, DarkImtwolColors.surface)
        assertEquals(SurfaceElevatedDark, DarkImtwolColors.surfaceElevated)
        assertEquals(OnBackgroundMutedDark, DarkImtwolColors.onBackgroundMuted)
        assertEquals(BorderDark, DarkImtwolColors.border)
        assertEquals(DividerDark, DarkImtwolColors.divider)
        assertEquals(BrandDark, DarkImtwolColors.brand)
        assertEquals(IndigoDeep, DarkImtwolColors.onBrand)
        assertEquals(SuccessDark, DarkImtwolColors.success)
        assertEquals(OnSuccessDark, DarkImtwolColors.onSuccess)
        assertEquals(SuccessSurfaceDark, DarkImtwolColors.successSurface)
        assertEquals(OnSuccessSurfaceDark, DarkImtwolColors.onSuccessSurface)
        assertEquals(WarningDark, DarkImtwolColors.warning)
        assertEquals(OnWarningDark, DarkImtwolColors.onWarning)
        assertEquals(WarningSurfaceDark, DarkImtwolColors.warningSurface)
        assertEquals(OnWarningSurfaceDark, DarkImtwolColors.onWarningSurface)
        assertEquals(ErrorDark, DarkImtwolColors.error)
        assertEquals(OnErrorDark, DarkImtwolColors.onError)
        assertEquals(ErrorSurfaceDark, DarkImtwolColors.errorSurface)
        assertEquals(OnErrorSurfaceDark, DarkImtwolColors.onErrorSurface)
        assertEquals(OnBackgroundDark, DarkImtwolColors.inverseSurface)
        assertEquals(OnCream, DarkImtwolColors.onInverseSurface)
        assertEquals(Indigo, DarkImtwolColors.inverseBrand)
        assertEquals(ScrimColor, DarkImtwolColors.scrim)
    }

    @Test
    fun materialBridgeKeepsSecondaryAndTertiaryNeutral() {
        val cases =
            listOf(
                LightImtwolColors to false,
                DarkImtwolColors to true,
            )

        for ((colors, isDark) in cases) {
            val bridged = colors.toMaterialColorScheme(isDark = isDark)
            assertEquals(colors.brand, bridged.primary)
            assertEquals(colors.onBrand, bridged.onPrimary)
            assertEquals(colors.brand, bridged.primaryContainer)
            assertEquals(colors.onBrand, bridged.onPrimaryContainer)
            assertEquals(colors.onBackground, bridged.secondary)
            assertEquals(colors.surfaceElevated, bridged.secondaryContainer)
            assertEquals(colors.onBackground, bridged.onSecondaryContainer)
            assertEquals(colors.onBackground, bridged.tertiary)
            assertEquals(colors.surfaceElevated, bridged.tertiaryContainer)
            assertEquals(colors.onBackground, bridged.onTertiaryContainer)
            assertEquals(colors.error, bridged.error)
            assertEquals(colors.onError, bridged.onError)
            assertEquals(colors.errorSurface, bridged.errorContainer)
            assertEquals(colors.onErrorSurface, bridged.onErrorContainer)
            assertEquals(colors.background, bridged.background)
            assertEquals(colors.onBackground, bridged.onBackground)
            assertEquals(colors.surface, bridged.surfaceContainerLow)
            assertEquals(colors.surface, bridged.surfaceContainer)
            assertEquals(colors.surfaceElevated, bridged.surfaceContainerHigh)
            assertEquals(colors.surfaceElevated, bridged.surfaceContainerHighest)
            assertEquals(colors.border, bridged.outline)
            assertEquals(colors.divider, bridged.outlineVariant)
            assertEquals(colors.inverseSurface, bridged.inverseSurface)
            assertEquals(colors.onInverseSurface, bridged.inverseOnSurface)
            assertEquals(colors.inverseBrand, bridged.inversePrimary)
            assertEquals(colors.scrim, bridged.scrim)
        }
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
    fun resolveImtwolColorsSelectsExpectedPaletteForThemeMode() {
        assertEquals(
            DarkImtwolColors,
            resolveImtwolColors(themeMode = ThemeMode.SYSTEM, isSystemInDarkTheme = true),
        )
        assertEquals(
            LightImtwolColors,
            resolveImtwolColors(themeMode = ThemeMode.SYSTEM, isSystemInDarkTheme = false),
        )
        assertEquals(
            LightImtwolColors,
            resolveImtwolColors(themeMode = ThemeMode.LIGHT, isSystemInDarkTheme = true),
        )
        assertEquals(
            LightImtwolColors,
            resolveImtwolColors(themeMode = ThemeMode.LIGHT, isSystemInDarkTheme = false),
        )
        assertEquals(
            DarkImtwolColors,
            resolveImtwolColors(themeMode = ThemeMode.DARK, isSystemInDarkTheme = true),
        )
        assertEquals(
            DarkImtwolColors,
            resolveImtwolColors(themeMode = ThemeMode.DARK, isSystemInDarkTheme = false),
        )
    }

    @Test
    fun projectColorPairsMeetWcagAaContrast() {
        val palettes =
            listOf(
                "Light" to LightImtwolColors,
                "Dark" to DarkImtwolColors,
            )

        for ((label, colors) in palettes) {
            val textPairs =
                listOf(
                    "onBackground/background" to (colors.onBackground to colors.background),
                    "onBackground/surface" to (colors.onBackground to colors.surface),
                    "onBackground/surfaceElevated" to (colors.onBackground to colors.surfaceElevated),
                    "onBackgroundMuted/background" to (colors.onBackgroundMuted to colors.background),
                    "onBackgroundMuted/surface" to (colors.onBackgroundMuted to colors.surface),
                    "onBackgroundMuted/surfaceElevated" to (colors.onBackgroundMuted to colors.surfaceElevated),
                    "brand/background" to (colors.brand to colors.background),
                    "brand/surface" to (colors.brand to colors.surface),
                    "brand/surfaceElevated" to (colors.brand to colors.surfaceElevated),
                    "onBrand/brand" to (colors.onBrand to colors.brand),
                    "success/background" to (colors.success to colors.background),
                    "success/surface" to (colors.success to colors.surface),
                    "success/surfaceElevated" to (colors.success to colors.surfaceElevated),
                    "onSuccess/success" to (colors.onSuccess to colors.success),
                    "onSuccessSurface/successSurface" to (colors.onSuccessSurface to colors.successSurface),
                    "warning/background" to (colors.warning to colors.background),
                    "warning/surface" to (colors.warning to colors.surface),
                    "warning/surfaceElevated" to (colors.warning to colors.surfaceElevated),
                    "warning/warningSurface" to (colors.warning to colors.warningSurface),
                    "onWarning/warning" to (colors.onWarning to colors.warning),
                    "onWarningSurface/warningSurface" to (colors.onWarningSurface to colors.warningSurface),
                    "error/background" to (colors.error to colors.background),
                    "error/surface" to (colors.error to colors.surface),
                    "error/surfaceElevated" to (colors.error to colors.surfaceElevated),
                    "onError/error" to (colors.onError to colors.error),
                    "onErrorSurface/errorSurface" to (colors.onErrorSurface to colors.errorSurface),
                    "onInverseSurface/inverseSurface" to (colors.onInverseSurface to colors.inverseSurface),
                    "inverseBrand/inverseSurface" to (colors.inverseBrand to colors.inverseSurface),
                )

            for ((pairName, pair) in textPairs) {
                val ratio = contrastRatio(pair.first, pair.second)
                assertTrue(
                    "$label $pairName contrast ratio $ratio is below WCAG AA 4.5",
                    ratio >= 4.5,
                )
            }

            val uiPairs =
                listOf(
                    "border/background" to (colors.border to colors.background),
                    "border/surface" to (colors.border to colors.surface),
                )

            for ((pairName, pair) in uiPairs) {
                val ratio = contrastRatio(pair.first, pair.second)
                assertTrue(
                    "$label $pairName contrast ratio $ratio is below WCAG AA UI 3.0",
                    ratio >= 3.0,
                )
            }
        }
    }

    private fun contrastRatio(
        first: Color,
        second: Color,
    ): Double {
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
