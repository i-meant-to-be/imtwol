package com.imeanttobe.wol.feature.common

import com.imeanttobe.wol.domain.model.TargetHost
import com.imeanttobe.wol.domain.model.WolTarget
import org.junit.Assert.assertEquals
import org.junit.Test

class WolTargetFormatterTest {
    @Test
    fun formatHostReturnsLocalizedBroadcastOrRawAddress() {
        assertEquals("Broadcast", WolTargetFormatter.formatHost(TargetHost.Broadcast, "Broadcast"))
        assertEquals("브로드캐스트", WolTargetFormatter.formatHost(TargetHost.Broadcast, "브로드캐스트"))
        assertEquals("192.168.0.255", WolTargetFormatter.formatHost(TargetHost.Ipv4("192.168.0.255"), "Broadcast"))
        assertEquals(
            "home.example.com",
            WolTargetFormatter.formatHost(TargetHost.Domain("home.example.com"), "Broadcast"),
        )
    }

    @Test
    fun formatHostWithPortCombinesHostAndPort() {
        assertEquals("Broadcast:9", WolTargetFormatter.formatHostWithPort(TargetHost.Broadcast, 9, "Broadcast"))
        assertEquals("브로드캐스트:9", WolTargetFormatter.formatHostWithPort(TargetHost.Broadcast, 9, "브로드캐스트"))
        assertEquals(
            "192.168.0.10:7",
            WolTargetFormatter.formatHostWithPort(TargetHost.Ipv4("192.168.0.10"), 7, "Broadcast"),
        )
        assertEquals(
            "wol.example.com:9000",
            WolTargetFormatter.formatHostWithPort(TargetHost.Domain("wol.example.com"), 9000, "Broadcast"),
        )
    }

    @Test
    fun formatSummaryFormatsMacHostAndPortInSingleLine() {
        val broadcastTarget =
            WolTarget(
                macAddress = "AA:BB:CC:DD:EE:FF",
                host = TargetHost.Broadcast,
                port = WolTarget.DEFAULT_PORT,
            )
        val ipv4Target =
            WolTarget(
                macAddress = "11:22:33:44:55:66",
                host = TargetHost.Ipv4("192.168.1.255"),
                port = 7,
            )
        val domainTarget =
            WolTarget(
                macAddress = "AA:11:BB:22:CC:33",
                host = TargetHost.Domain("home.example.com"),
                port = 9,
            )

        assertEquals(
            "AA:BB:CC:DD:EE:FF · Broadcast:9",
            WolTargetFormatter.formatSummary(broadcastTarget, "Broadcast"),
        )
        assertEquals(
            "AA:BB:CC:DD:EE:FF · 브로드캐스트:9",
            WolTargetFormatter.formatSummary(broadcastTarget, "브로드캐스트"),
        )
        assertEquals(
            "11:22:33:44:55:66 · 192.168.1.255:7",
            WolTargetFormatter.formatSummary(ipv4Target, "Broadcast"),
        )
        assertEquals(
            "AA:11:BB:22:CC:33 · home.example.com:9",
            WolTargetFormatter.formatSummary(domainTarget, "Broadcast"),
        )
    }

    @Test
    fun formatHostInputReturnsBlankForBroadcastAndRawValueOtherwise() {
        assertEquals("", WolTargetFormatter.formatHostInput(TargetHost.Broadcast))
        assertEquals("10.0.0.255", WolTargetFormatter.formatHostInput(TargetHost.Ipv4("10.0.0.255")))
        assertEquals("nas.example.org", WolTargetFormatter.formatHostInput(TargetHost.Domain("nas.example.org")))
    }
}
