package com.imeanttobe.wol.data.network

import com.imeanttobe.wol.domain.model.TargetHost
import com.imeanttobe.wol.domain.model.WolSendFailureReason
import com.imeanttobe.wol.domain.model.WolSendResult
import com.imeanttobe.wol.domain.model.WolTarget
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.UnknownHostException
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

class UdpMagicPacketSenderTest {
    @Test
    fun sendTransmitsActual102ByteMagicPacketOverLoopbackDatagramSocket() =
        runTest {
            DatagramSocket(0, InetAddress.getByName("127.0.0.1")).use { receiver ->
                receiver.soTimeout = 3_000
                val sender =
                    UdpMagicPacketSender(
                        broadcastAddressResolver =
                            object : BroadcastAddressResolver {
                                override fun resolveBroadcastAddress(): InetAddress = InetAddress.getByName("127.0.0.1")
                            },
                    )
                val target =
                    WolTarget(
                        macAddress = "AA:BB:CC:DD:EE:FF",
                        host = TargetHost.Ipv4("127.0.0.1"),
                        port = receiver.localPort,
                    )

                val result = sender.send(target)

                assertEquals(WolSendResult.Success, result)
                val buffer = ByteArray(256)
                val receivedPacket = DatagramPacket(buffer, buffer.size)
                receiver.receive(receivedPacket)
                assertEquals(WolMagicPacketBuilder.MAGIC_PACKET_SIZE, receivedPacket.length)
                assertArrayEquals(
                    WolMagicPacketBuilder.build("AA:BB:CC:DD:EE:FF"),
                    receivedPacket.data.copyOf(receivedPacket.length),
                )
            }
        }

    @Test
    fun sendUsesBroadcastResolverForBroadcastHost() =
        runTest {
            var sentAddress: InetAddress? = null
            var sentPort: Int? = null
            var sentPacket: ByteArray? = null
            var sentPreferLocalNetwork: Boolean? = null
            val subnetBroadcast = InetAddress.getByName("192.168.0.255")

            val sender =
                UdpMagicPacketSender(
                    broadcastAddressResolver =
                        object : BroadcastAddressResolver {
                            override fun resolveBroadcastAddress(): InetAddress = subnetBroadcast
                        },
                    hostResolver = { error("Domain resolver should not be called for Broadcast") },
                    datagramTransmitter = { packet, address, port, preferLocalNetwork ->
                        sentPacket = packet
                        sentAddress = address
                        sentPort = port
                        sentPreferLocalNetwork = preferLocalNetwork
                    },
                    ioDispatcher = Dispatchers.Unconfined,
                )

            val result =
                sender.send(
                    WolTarget(
                        macAddress = "11:22:33:44:55:66",
                        host = TargetHost.Broadcast,
                        port = 9,
                    ),
                )

            assertEquals(WolSendResult.Success, result)
            assertEquals(subnetBroadcast, sentAddress)
            assertEquals(9, sentPort)
            assertEquals(true, sentPreferLocalNetwork)
            assertArrayEquals(WolMagicPacketBuilder.build("11:22:33:44:55:66"), sentPacket)
        }

    @Test
    fun sendSetsPreferLocalNetworkOnlyForLocalBroadcastTargets() =
        runTest {
            val observedFlags = mutableListOf<Boolean>()
            val sender =
                UdpMagicPacketSender(
                    broadcastAddressResolver = fixedBroadcastResolver(),
                    hostResolver = { InetAddress.getByName("203.0.113.10") },
                    datagramTransmitter = { _, _, _, preferLocalNetwork ->
                        observedFlags.add(preferLocalNetwork)
                    },
                    ioDispatcher = Dispatchers.Unconfined,
                )

            sender.send(WolTarget(macAddress = "AA:BB:CC:DD:EE:FF", host = TargetHost.Broadcast, port = 9))
            sender.send(
                WolTarget(macAddress = "AA:BB:CC:DD:EE:FF", host = TargetHost.Ipv4("192.168.0.255"), port = 9),
            )
            sender.send(
                WolTarget(macAddress = "AA:BB:CC:DD:EE:FF", host = TargetHost.Ipv4("192.168.0.208"), port = 9),
            )
            sender.send(
                WolTarget(macAddress = "AA:BB:CC:DD:EE:FF", host = TargetHost.Ipv4("203.0.113.10"), port = 9),
            )
            sender.send(
                WolTarget(macAddress = "AA:BB:CC:DD:EE:FF", host = TargetHost.Domain("home.example.com"), port = 9),
            )

            assertEquals(listOf(true, true, false, false, false), observedFlags)
        }

    @Test
    fun sendMapsUnknownHostExceptionToUnknownHostFailure() =
        runTest {
            val sender =
                UdpMagicPacketSender(
                    broadcastAddressResolver = fixedBroadcastResolver(),
                    hostResolver = { throw UnknownHostException("unresolved.local") },
                    datagramTransmitter = { _, _, _, _ -> error("Should not transmit when DNS fails") },
                    ioDispatcher = Dispatchers.Unconfined,
                )

            val result =
                sender.send(
                    WolTarget(
                        macAddress = "AA:BB:CC:DD:EE:FF",
                        host = TargetHost.Domain("unresolved.local"),
                        port = 9,
                    ),
                )

            assertEquals(WolSendResult.Failure(WolSendFailureReason.UnknownHost), result)
        }

    @Test
    fun sendMapsInvalidMacPortAndIpv4ToInvalidAddressFailure() =
        runTest {
            val sender =
                UdpMagicPacketSender(
                    broadcastAddressResolver = fixedBroadcastResolver(),
                    hostResolver = { InetAddress.getByName("127.0.0.1") },
                    datagramTransmitter = { _, _, _, _ -> error("Should not transmit invalid target") },
                    ioDispatcher = Dispatchers.Unconfined,
                )

            assertEquals(
                WolSendResult.Failure(WolSendFailureReason.InvalidAddress),
                sender.send(WolTarget(macAddress = "INVALID", host = TargetHost.Broadcast, port = 9)),
            )
            assertEquals(
                WolSendResult.Failure(WolSendFailureReason.InvalidAddress),
                sender.send(WolTarget(macAddress = "AA:BB:CC:DD:EE:FF", host = TargetHost.Broadcast, port = 0)),
            )
            assertEquals(
                WolSendResult.Failure(WolSendFailureReason.InvalidAddress),
                sender.send(
                    WolTarget(
                        macAddress = "AA:BB:CC:DD:EE:FF",
                        host = TargetHost.Ipv4("999.0.0.1"),
                        port = 9,
                    ),
                ),
            )
        }

    @Test
    fun sendMapsBroadcastEpermToBroadcastPermissionDeniedAndPreservesOtherErrors() =
        runTest {
            val epermSender =
                UdpMagicPacketSender(
                    broadcastAddressResolver = fixedBroadcastResolver(),
                    hostResolver = { InetAddress.getByName("203.0.113.10") },
                    datagramTransmitter = { _, _, _, _ ->
                        throw IOException("sendto failed: EPERM (Operation not permitted)")
                    },
                    ioDispatcher = Dispatchers.Unconfined,
                )
            val ioSender =
                UdpMagicPacketSender(
                    broadcastAddressResolver = fixedBroadcastResolver(),
                    hostResolver = { InetAddress.getByName("127.0.0.1") },
                    datagramTransmitter = { _, _, _, _ -> throw IOException("Network unreachable") },
                    ioDispatcher = Dispatchers.Unconfined,
                )
            val securitySender =
                UdpMagicPacketSender(
                    broadcastAddressResolver = fixedBroadcastResolver(),
                    hostResolver = { InetAddress.getByName("127.0.0.1") },
                    datagramTransmitter = { _, _, _, _ -> throw SecurityException("Permission denied") },
                    ioDispatcher = Dispatchers.Unconfined,
                )

            assertEquals(
                WolSendResult.Failure(WolSendFailureReason.BroadcastPermissionDenied),
                epermSender.send(WolTarget(macAddress = "AA:BB:CC:DD:EE:FF", host = TargetHost.Broadcast)),
            )
            assertEquals(
                WolSendResult.Failure(WolSendFailureReason.BroadcastPermissionDenied),
                epermSender.send(WolTarget(macAddress = "AA:BB:CC:DD:EE:FF", host = TargetHost.Ipv4("192.168.0.255"))),
            )
            assertEquals(
                WolSendResult.Failure(
                    WolSendFailureReason.SendFailed("sendto failed: EPERM (Operation not permitted)"),
                ),
                epermSender.send(
                    WolTarget(macAddress = "AA:BB:CC:DD:EE:FF", host = TargetHost.Ipv4("203.0.113.10")),
                ),
            )
            assertEquals(
                WolSendResult.Failure(WolSendFailureReason.SendFailed("Network unreachable")),
                ioSender.send(WolTarget(macAddress = "AA:BB:CC:DD:EE:FF")),
            )
            assertEquals(
                WolSendResult.Failure(WolSendFailureReason.SendFailed("Permission denied")),
                securitySender.send(WolTarget(macAddress = "AA:BB:CC:DD:EE:FF")),
            )
        }

    @Test
    fun sendViaDatagramSocketFallsBackToUnboundSocketWhenBoundBroadcastFails() {
        var bindCalls = 0
        var sendAttempts = 0
        var fallbackCalls = 0

        UdpMagicPacketSender.sendViaDatagramSocket(
            packet = WolMagicPacketBuilder.build("AA:BB:CC:DD:EE:FF"),
            address = InetAddress.getByName("192.168.0.255"),
            port = 9,
            preferLocalNetwork = true,
            bindSocketToLocalNetwork = {
                bindCalls += 1
                true
            },
            socketSender = { socket, _ ->
                assertTrue(socket.broadcast)
                sendAttempts += 1
                if (sendAttempts == 1) {
                    throw IOException("sendto failed: EPERM (Operation not permitted)")
                }
            },
            onBoundFallback = { fallbackCalls += 1 },
        )

        assertEquals(1, bindCalls)
        assertEquals(2, sendAttempts)
        assertEquals(1, fallbackCalls)
    }

    @Test
    fun sendViaDatagramSocketPreservesBoundEpermWhenUnboundFallbackFailsWithOtherIoError() {
        var sendAttempts = 0
        var caught: IOException? = null

        try {
            UdpMagicPacketSender.sendViaDatagramSocket(
                packet = WolMagicPacketBuilder.build("AA:BB:CC:DD:EE:FF"),
                address = InetAddress.getByName("192.168.0.255"),
                port = 9,
                preferLocalNetwork = true,
                bindSocketToLocalNetwork = { true },
                socketSender = { _, _ ->
                    sendAttempts += 1
                    if (sendAttempts == 1) {
                        throw IOException("sendto failed: EPERM (Operation not permitted)")
                    }
                    throw IOException("Network unreachable")
                },
            )
        } catch (exception: IOException) {
            caught = exception
        }

        assertEquals(2, sendAttempts)
        assertTrue(caught != null && UdpMagicPacketSender.isPermissionDeniedError(caught))
        assertEquals(1, caught?.suppressed?.size)
        assertEquals("Network unreachable", caught?.suppressed?.first()?.message)
    }

    @Test
    fun sendViaDatagramSocketDoesNotDoubleSendWhenNoLocalNetworkToBind() {
        var sendAttempts = 0
        var fallbackCalls = 0
        var caughtError = false

        try {
            UdpMagicPacketSender.sendViaDatagramSocket(
                packet = WolMagicPacketBuilder.build("AA:BB:CC:DD:EE:FF"),
                address = InetAddress.getByName("192.168.0.255"),
                port = 9,
                preferLocalNetwork = true,
                bindSocketToLocalNetwork = { false },
                socketSender = { _, _ ->
                    sendAttempts += 1
                    throw IOException("Network unreachable")
                },
                onBoundFallback = { fallbackCalls += 1 },
            )
        } catch (_: IOException) {
            caughtError = true
        }

        assertTrue(caughtError)
        assertEquals(1, sendAttempts)
        assertEquals(0, fallbackCalls)
    }

    @Test
    fun sendViaDatagramSocketFallsBackWhenBindItselfThrowsIoException() {
        var sendAttempts = 0
        var fallbackCalls = 0

        UdpMagicPacketSender.sendViaDatagramSocket(
            packet = WolMagicPacketBuilder.build("AA:BB:CC:DD:EE:FF"),
            address = InetAddress.getByName("192.168.0.255"),
            port = 9,
            preferLocalNetwork = true,
            bindSocketToLocalNetwork = { throw IOException("bindSocket blocked by VPN lockdown") },
            socketSender = { socket, _ ->
                assertTrue(socket.broadcast)
                sendAttempts += 1
            },
            onBoundFallback = { fallbackCalls += 1 },
        )

        assertEquals(1, sendAttempts)
        assertEquals(1, fallbackCalls)
    }

    @Test
    fun sendRethrowsCancellationException() =
        runTest {
            val sender =
                UdpMagicPacketSender(
                    broadcastAddressResolver = fixedBroadcastResolver(),
                    hostResolver = { InetAddress.getByName("127.0.0.1") },
                    datagramTransmitter = { _, _, _, _ -> throw CancellationException("cancelled") },
                    ioDispatcher = Dispatchers.Unconfined,
                )

            var caughtCancellation = false
            try {
                sender.send(WolTarget(macAddress = "AA:BB:CC:DD:EE:FF"))
            } catch (_: CancellationException) {
                caughtCancellation = true
            }
            assertTrue(caughtCancellation)
            assertFalse(UdpMagicPacketSender.isPermissionDeniedError(IOException("Network unreachable")))
        }

    @Test
    fun sendMapsDnsLookupTimeoutToUnknownHostFailure() =
        runTest {
            val blockDnsLookup = CountDownLatch(1)
            val sender =
                UdpMagicPacketSender(
                    broadcastAddressResolver = fixedBroadcastResolver(),
                    hostResolver = {
                        blockDnsLookup.await(500L, TimeUnit.MILLISECONDS)
                        InetAddress.getByName("203.0.113.10")
                    },
                    datagramTransmitter = { _, _, _, _ -> error("Should not transmit when DNS times out") },
                    ioDispatcher = Dispatchers.Unconfined,
                    dnsTimeoutMillis = 50L,
                )

            val result =
                sender.send(
                    WolTarget(
                        macAddress = "AA:BB:CC:DD:EE:FF",
                        host = TargetHost.Domain("slow.example.com"),
                        port = 9,
                    ),
                )

            assertEquals(WolSendResult.Failure(WolSendFailureReason.UnknownHost), result)
        }

    private fun fixedBroadcastResolver(): BroadcastAddressResolver =
        object : BroadcastAddressResolver {
            override fun resolveBroadcastAddress(): InetAddress = SubnetBroadcastCalculator.globalBroadcastAddress()
        }
}
