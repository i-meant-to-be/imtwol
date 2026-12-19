package com.imeanttobe.wol.feature.component

import org.junit.Assert.assertEquals
import org.junit.Test

class ImtwolSnackbarSwipeTest {
    @Test
    fun dismissesInDraggedDirectionWhenDistanceReachesThreshold() {
        assertEquals(
            1,
            resolveSnackbarSwipeDismissDirection(
                offsetX = 350f,
                velocityX = 0f,
                widthPx = 1000,
                velocityThresholdPx = 2000f,
            ),
        )
        assertEquals(
            -1,
            resolveSnackbarSwipeDismissDirection(
                offsetX = -360f,
                velocityX = 50f,
                widthPx = 1000,
                velocityThresholdPx = 2000f,
            ),
        )
    }

    @Test
    fun dismissesOnFastSameDirectionFlingEvenBelowDistanceThreshold() {
        assertEquals(
            1,
            resolveSnackbarSwipeDismissDirection(
                offsetX = 120f,
                velocityX = 2200f,
                widthPx = 1000,
                velocityThresholdPx = 2000f,
            ),
        )
        assertEquals(
            -1,
            resolveSnackbarSwipeDismissDirection(
                offsetX = -100f,
                velocityX = -2500f,
                widthPx = 1000,
                velocityThresholdPx = 2000f,
            ),
        )
    }

    @Test
    fun snapsBackOnOpposingFlingOrBelowThresholdsOrInvalidWidth() {
        // Dragged right past threshold, then flung sharply left to cancel.
        assertEquals(
            0,
            resolveSnackbarSwipeDismissDirection(
                offsetX = 450f,
                velocityX = -2400f,
                widthPx = 1000,
                velocityThresholdPx = 2000f,
            ),
        )
        // Below both distance and velocity thresholds.
        assertEquals(
            0,
            resolveSnackbarSwipeDismissDirection(
                offsetX = 200f,
                velocityX = 500f,
                widthPx = 1000,
                velocityThresholdPx = 2000f,
            ),
        )
        // Unmeasured width guard.
        assertEquals(
            0,
            resolveSnackbarSwipeDismissDirection(
                offsetX = 500f,
                velocityX = 3000f,
                widthPx = 0,
                velocityThresholdPx = 2000f,
            ),
        )
    }

    @Test
    fun calculatesClampedSwipeAlpha() {
        assertEquals(1f, calculateSnackbarSwipeAlpha(offsetX = 0f, widthPx = 1000), 0.0001f)
        assertEquals(0.65f, calculateSnackbarSwipeAlpha(offsetX = 350f, widthPx = 1000), 0.0001f)
        assertEquals(0.65f, calculateSnackbarSwipeAlpha(offsetX = -350f, widthPx = 1000), 0.0001f)
        assertEquals(0f, calculateSnackbarSwipeAlpha(offsetX = 1000f, widthPx = 1000), 0.0001f)
        assertEquals(0f, calculateSnackbarSwipeAlpha(offsetX = -1400f, widthPx = 1000), 0.0001f)
        assertEquals(1f, calculateSnackbarSwipeAlpha(offsetX = 300f, widthPx = 0), 0.0001f)
    }
}
