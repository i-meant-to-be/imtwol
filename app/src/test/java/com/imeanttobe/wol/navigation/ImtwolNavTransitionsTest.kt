package com.imeanttobe.wol.navigation

import org.junit.Assert.assertEquals
import org.junit.Test

class ImtwolNavTransitionsTest {
    @Test
    fun forwardTransitionUsesPositiveIncomingAndNegativeOutgoingOffsetInLtr() {
        assertEquals(
            250,
            calculateSharedAxisOffsetPx(
                fullWidthPx = 1000,
                isForward = true,
                isIncoming = true,
                isRtl = false,
            ),
        )
        assertEquals(
            -250,
            calculateSharedAxisOffsetPx(
                fullWidthPx = 1000,
                isForward = true,
                isIncoming = false,
                isRtl = false,
            ),
        )
    }

    @Test
    fun popTransitionUsesNegativeIncomingAndPositiveOutgoingOffsetInLtr() {
        assertEquals(
            -250,
            calculateSharedAxisOffsetPx(
                fullWidthPx = 1000,
                isForward = false,
                isIncoming = true,
                isRtl = false,
            ),
        )
        assertEquals(
            250,
            calculateSharedAxisOffsetPx(
                fullWidthPx = 1000,
                isForward = false,
                isIncoming = false,
                isRtl = false,
            ),
        )
    }

    @Test
    fun rtlInvertsBothForwardAndPopOffsets() {
        assertEquals(
            -250,
            calculateSharedAxisOffsetPx(
                fullWidthPx = 1000,
                isForward = true,
                isIncoming = true,
                isRtl = true,
            ),
        )
        assertEquals(
            250,
            calculateSharedAxisOffsetPx(
                fullWidthPx = 1000,
                isForward = true,
                isIncoming = false,
                isRtl = true,
            ),
        )
        assertEquals(
            250,
            calculateSharedAxisOffsetPx(
                fullWidthPx = 1000,
                isForward = false,
                isIncoming = true,
                isRtl = true,
            ),
        )
        assertEquals(
            -250,
            calculateSharedAxisOffsetPx(
                fullWidthPx = 1000,
                isForward = false,
                isIncoming = false,
                isRtl = true,
            ),
        )
    }

    @Test
    fun nonPositiveWidthReturnsZeroOffset() {
        assertEquals(
            0,
            calculateSharedAxisOffsetPx(
                fullWidthPx = 0,
                isForward = true,
                isIncoming = true,
                isRtl = false,
            ),
        )
        assertEquals(
            0,
            calculateSharedAxisOffsetPx(
                fullWidthPx = -100,
                isForward = false,
                isIncoming = false,
                isRtl = true,
            ),
        )
    }
}
