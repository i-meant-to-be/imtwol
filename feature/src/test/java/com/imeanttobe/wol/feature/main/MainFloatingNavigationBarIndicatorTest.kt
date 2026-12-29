package com.imeanttobe.wol.feature.main

import org.junit.Assert.assertEquals
import org.junit.Test

class MainFloatingNavigationBarIndicatorTest {
    @Test
    fun calculatesSlotWidthAndLtrIndicatorPositionsAcrossTabsAndMidpoints() {
        val totalWidth = 312f
        val spacing = 6f
        val tabCount = 3

        assertEquals(
            100f,
            calculateFloatingNavItemWidthPx(totalWidthPx = totalWidth, tabCount = tabCount, spacingPx = spacing),
            0.001f,
        )
        assertEquals(
            0f,
            calculateFloatingNavIndicatorLeftPx(0f, tabCount, totalWidth, spacing, isRtl = false),
            0.001f,
        )
        assertEquals(
            53f,
            calculateFloatingNavIndicatorLeftPx(0.5f, tabCount, totalWidth, spacing, isRtl = false),
            0.001f,
        )
        assertEquals(
            106f,
            calculateFloatingNavIndicatorLeftPx(1f, tabCount, totalWidth, spacing, isRtl = false),
            0.001f,
        )
        assertEquals(
            159f,
            calculateFloatingNavIndicatorLeftPx(1.5f, tabCount, totalWidth, spacing, isRtl = false),
            0.001f,
        )
        assertEquals(
            212f,
            calculateFloatingNavIndicatorLeftPx(2f, tabCount, totalWidth, spacing, isRtl = false),
            0.001f,
        )
    }

    @Test
    fun mirrorsIndicatorPositionsInRtlAndClampsOutOfRangeValues() {
        val totalWidth = 312f
        val spacing = 6f
        val tabCount = 3

        assertEquals(
            212f,
            calculateFloatingNavIndicatorLeftPx(0f, tabCount, totalWidth, spacing, isRtl = true),
            0.001f,
        )
        assertEquals(
            106f,
            calculateFloatingNavIndicatorLeftPx(1f, tabCount, totalWidth, spacing, isRtl = true),
            0.001f,
        )
        assertEquals(
            0f,
            calculateFloatingNavIndicatorLeftPx(2f, tabCount, totalWidth, spacing, isRtl = true),
            0.001f,
        )
        // Out-of-bounds clamping
        assertEquals(
            0f,
            calculateFloatingNavIndicatorLeftPx(-0.4f, tabCount, totalWidth, spacing, isRtl = false),
            0.001f,
        )
        assertEquals(
            212f,
            calculateFloatingNavIndicatorLeftPx(2.8f, tabCount, totalWidth, spacing, isRtl = false),
            0.001f,
        )
        // Guard for non-positive geometry
        assertEquals(
            0f,
            calculateFloatingNavIndicatorLeftPx(1f, tabCount = 0, totalWidthPx = 312f, spacingPx = 6f, isRtl = false),
            0.001f,
        )
        assertEquals(
            0f,
            calculateFloatingNavIndicatorLeftPx(1f, tabCount = 3, totalWidthPx = 0f, spacingPx = 6f, isRtl = false),
            0.001f,
        )
    }

    @Test
    fun calculatesSmoothTabSelectionFractionWithinUnitInterval() {
        assertEquals(1f, calculateTabSelectionFraction(indicatorPosition = 0f, tabIndex = 0), 0.001f)
        assertEquals(0f, calculateTabSelectionFraction(indicatorPosition = 0f, tabIndex = 1), 0.001f)
        assertEquals(0.5f, calculateTabSelectionFraction(indicatorPosition = 0.5f, tabIndex = 0), 0.001f)
        assertEquals(0.5f, calculateTabSelectionFraction(indicatorPosition = 0.5f, tabIndex = 1), 0.001f)
        assertEquals(0f, calculateTabSelectionFraction(indicatorPosition = 0.5f, tabIndex = 2), 0.001f)
        assertEquals(0.75f, calculateTabSelectionFraction(indicatorPosition = 1.25f, tabIndex = 1), 0.001f)
        assertEquals(0.25f, calculateTabSelectionFraction(indicatorPosition = 1.25f, tabIndex = 2), 0.001f)
    }
}
