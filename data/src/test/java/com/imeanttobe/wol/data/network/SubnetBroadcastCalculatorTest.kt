package com.imeanttobe.wol.data.network

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.InetAddress

class SubnetBroadcastCalculatorTest {
    @Test
    fun calculateComputesCorrectSubnetBroadcastForCommonPrefixLengths() {
        assertBroadcast("192.168.0.42", 24, "192.168.0.255")
        assertBroadcast("172.16.10.5", 16, "172.16.255.255")
        assertBroadcast("10.1.2.3", 8, "10.255.255.255")
        assertBroadcast("192.168.1.130", 25, "192.168.1.255")
        assertBroadcast("192.168.1.10", 25, "192.168.1.127")
        assertBroadcast("192.168.1.65", 26, "192.168.1.127")
        assertBroadcast("192.168.1.1", 30, "192.168.1.3")
    }

    @Test
    fun calculateReturnsNullForUnsupportedPrefixesAndNonLanAddresses() {
        assertNull(SubnetBroadcastCalculator.calculate(ipv4Bytes("192.168.0.10"), 0))
        assertNull(SubnetBroadcastCalculator.calculate(ipv4Bytes("192.168.0.10"), 31))
        assertNull(SubnetBroadcastCalculator.calculate(ipv4Bytes("192.168.0.10"), 32))
        assertNull(SubnetBroadcastCalculator.calculate(ipv4Bytes("127.0.0.1"), 8))
        assertNull(SubnetBroadcastCalculator.calculate(ipv4Bytes("169.254.1.10"), 16))
        assertNull(SubnetBroadcastCalculator.calculate(ipv4Bytes("0.0.0.0"), 24))
        assertNull(SubnetBroadcastCalculator.calculate(byteArrayOf(1, 2, 3), 24))
    }

    @Test
    fun resolveFromPrefixesPicksFirstValidSubnetOrFallsBackToGlobalBroadcast() {
        val resolved =
            SubnetBroadcastCalculator.resolveFromPrefixes(
                listOf(
                    Ipv4Prefix(ipv4Bytes("127.0.0.1"), 8),
                    Ipv4Prefix(ipv4Bytes("10.0.0.1"), 32),
                    Ipv4Prefix(ipv4Bytes("192.168.50.12"), 24),
                ),
            )
        assertEquals("192.168.50.255", resolved.hostAddress)

        val fallback =
            SubnetBroadcastCalculator.resolveFromPrefixes(
                listOf(
                    Ipv4Prefix(ipv4Bytes("127.0.0.1"), 8),
                    Ipv4Prefix(ipv4Bytes("10.0.0.1"), 32),
                ),
            )
        assertEquals("255.255.255.255", fallback.hostAddress)
        assertEquals("255.255.255.255", SubnetBroadcastCalculator.resolveFromPrefixes(emptyList()).hostAddress)
    }

    @Test
    fun parseIpv4AddressBytesValidatesNumericIpv4Strictly() {
        assertArrayEquals(
            byteArrayOf(192.toByte(), 168.toByte(), 0.toByte(), 1.toByte()),
            SubnetBroadcastCalculator.parseIpv4AddressBytes("192.168.0.1"),
        )
        assertNull(SubnetBroadcastCalculator.parseIpv4AddressBytes("192.168.01.1"))
        assertNull(SubnetBroadcastCalculator.parseIpv4AddressBytes("256.0.0.1"))
        assertNull(SubnetBroadcastCalculator.parseIpv4AddressBytes("example.com"))
    }

    @Test
    fun isLocalBroadcastIpv4DetectsLimitedAndPrivateDirectedBroadcasts() {
        assertTrue(SubnetBroadcastCalculator.isLocalBroadcastIpv4("255.255.255.255"))
        assertTrue(SubnetBroadcastCalculator.isLocalBroadcastIpv4("192.168.0.255"))
        assertTrue(SubnetBroadcastCalculator.isLocalBroadcastIpv4("10.0.1.255"))
        assertTrue(SubnetBroadcastCalculator.isLocalBroadcastIpv4("172.16.0.255"))
        assertTrue(SubnetBroadcastCalculator.isLocalBroadcastIpv4("169.254.1.255"))

        assertFalse(SubnetBroadcastCalculator.isLocalBroadcastIpv4("192.168.0.10"))
        assertFalse(SubnetBroadcastCalculator.isLocalBroadcastIpv4("8.8.8.255"))
        assertFalse(SubnetBroadcastCalculator.isLocalBroadcastIpv4("172.32.0.255"))
    }

    @Test
    fun isLocalIpv4DetectsPrivateLinkLocalAndGlobalBroadcastAddresses() {
        assertTrue(SubnetBroadcastCalculator.isLocalIpv4("255.255.255.255"))
        assertTrue(SubnetBroadcastCalculator.isLocalIpv4("192.168.0.255"))
        assertTrue(SubnetBroadcastCalculator.isLocalIpv4("192.168.0.208"))
        assertTrue(SubnetBroadcastCalculator.isLocalIpv4("10.0.0.1"))
        assertTrue(SubnetBroadcastCalculator.isLocalIpv4("172.16.0.1"))
        assertTrue(SubnetBroadcastCalculator.isLocalIpv4("172.31.255.254"))
        assertTrue(SubnetBroadcastCalculator.isLocalIpv4("169.254.10.20"))

        assertFalse(SubnetBroadcastCalculator.isLocalIpv4("203.0.113.10"))
        assertFalse(SubnetBroadcastCalculator.isLocalIpv4("8.8.8.8"))
        assertFalse(SubnetBroadcastCalculator.isLocalIpv4("172.15.255.255"))
        assertFalse(SubnetBroadcastCalculator.isLocalIpv4("172.32.0.1"))
        assertFalse(SubnetBroadcastCalculator.isLocalIpv4("invalid"))
    }

    private fun assertBroadcast(
        ip: String,
        prefix: Int,
        expected: String,
    ) {
        val calculated = SubnetBroadcastCalculator.calculate(ipv4Bytes(ip), prefix)
        assertEquals(expected, InetAddress.getByAddress(calculated).hostAddress)
    }

    private fun ipv4Bytes(ip: String): ByteArray = requireNotNull(SubnetBroadcastCalculator.parseIpv4AddressBytes(ip))
}
