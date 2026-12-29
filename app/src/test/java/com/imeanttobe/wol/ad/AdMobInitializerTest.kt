package com.imeanttobe.wol.ad

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AdMobInitializerTest {
    @Test
    fun slotsShareInitializationAndDisposedSlotDoesNotContinue() =
        runTest {
            var calls = 0
            lateinit var onReady: () -> Unit
            val initializer =
                AdMobInitializer(backgroundScope) { complete ->
                    calls++
                    onReady = complete
                }
            assertEquals(0, calls)

            var firstSlotContinued = false
            val firstSlot =
                async {
                    initializer.awaitReady()
                    firstSlotContinued = true
                }
            val secondSlot = async { initializer.awaitReady() }
            runCurrent()
            assertEquals(1, calls)
            assertFalse(secondSlot.isCompleted)

            firstSlot.cancelAndJoin()
            onReady()
            onReady()
            assertTrue(secondSlot.await())
            assertTrue(initializer.awaitReady())

            assertFalse(firstSlotContinued)
            assertEquals(1, calls)
        }

    @Test
    fun initializationFailureReturnsFalseWithoutThrowing() =
        runTest {
            var calls = 0
            val initializer =
                AdMobInitializer(backgroundScope) {
                    calls++
                    error("sdk init failed")
                }

            assertFalse(initializer.awaitReady())
            assertFalse(initializer.awaitReady())
            assertEquals(1, calls)
        }
}
