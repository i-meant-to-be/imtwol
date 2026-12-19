package com.imeanttobe.wol.data.network

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class WolMagicPacketBuilderTest {
    @Test
    fun buildCreates102ByteMagicPacketWithSyncStreamAnd16MacRepetitions() {
        val packet = WolMagicPacketBuilder.build("AA:BB:CC:DD:EE:0F")

        assertEquals(102, packet.size)
        for (index in 0 until 6) {
            assertEquals("Sync byte at index $index must be 0xFF", 0xFF.toByte(), packet[index])
        }

        val expectedMac =
            byteArrayOf(
                0xAA.toByte(),
                0xBB.toByte(),
                0xCC.toByte(),
                0xDD.toByte(),
                0xEE.toByte(),
                0x0F.toByte(),
            )
        for (repetition in 0 until 16) {
            val start = 6 + repetition * 6
            val slice = packet.copyOfRange(start, start + 6)
            assertArrayEquals("MAC repetition $repetition mismatch", expectedMac, slice)
        }
    }

    @Test
    fun buildAcceptsLowercaseHexMacAddress() {
        val packet = WolMagicPacketBuilder.build("00:11:22:ab:cd:ef")

        assertEquals(102, packet.size)
        assertEquals(0x00.toByte(), packet[6])
        assertEquals(0xEF.toByte(), packet[101])
    }

    @Test
    fun buildRejectsInvalidMacFormats() {
        val invalidMacs =
            listOf(
                "",
                "AA:BB:CC:DD:EE",
                "AA:BB:CC:DD:EE:FF:00",
                "AA-BB-CC-DD-EE-FF",
                "AA:BB:CC:DD:EE:GG",
                "A:BB:CC:DD:EE:FF",
            )

        invalidMacs.forEach { mac ->
            assertThrows(IllegalArgumentException::class.java) {
                WolMagicPacketBuilder.build(mac)
            }
        }
    }
}
