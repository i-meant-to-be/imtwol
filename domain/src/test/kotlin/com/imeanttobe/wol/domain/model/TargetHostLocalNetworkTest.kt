package com.imeanttobe.wol.domain.model

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TargetHostLocalNetworkTest {
    @Test
    fun broadcastAndPrivateOrLinkLocalIpv4ReturnTrue() {
        assertTrue(TargetHost.Broadcast.isLocalNetworkTarget())
        assertTrue(TargetHost.Ipv4("255.255.255.255").isLocalNetworkTarget())
        assertTrue(TargetHost.Ipv4("10.0.0.1").isLocalNetworkTarget())
        assertTrue(TargetHost.Ipv4("10.255.255.254").isLocalNetworkTarget())
        assertTrue(TargetHost.Ipv4("172.16.0.1").isLocalNetworkTarget())
        assertTrue(TargetHost.Ipv4("172.31.255.255").isLocalNetworkTarget())
        assertTrue(TargetHost.Ipv4("192.168.0.10").isLocalNetworkTarget())
        assertTrue(TargetHost.Ipv4("192.168.1.255").isLocalNetworkTarget())
        assertTrue(TargetHost.Ipv4("169.254.1.2").isLocalNetworkTarget())
    }

    @Test
    fun publicIpv4InvalidIpv4AndDomainReturnFalse() {
        assertFalse(TargetHost.Domain("home.example.com").isLocalNetworkTarget())
        assertFalse(TargetHost.Ipv4("8.8.8.8").isLocalNetworkTarget())
        assertFalse(TargetHost.Ipv4("172.15.255.255").isLocalNetworkTarget())
        assertFalse(TargetHost.Ipv4("172.32.0.1").isLocalNetworkTarget())
        assertFalse(TargetHost.Ipv4("192.169.0.1").isLocalNetworkTarget())
        assertFalse(TargetHost.Ipv4("11.0.0.1").isLocalNetworkTarget())
        assertFalse(TargetHost.Ipv4("169.255.0.1").isLocalNetworkTarget())
        assertFalse(TargetHost.Ipv4("192.168.01.1").isLocalNetworkTarget())
        assertFalse(TargetHost.Ipv4("999.168.0.1").isLocalNetworkTarget())
    }
}
