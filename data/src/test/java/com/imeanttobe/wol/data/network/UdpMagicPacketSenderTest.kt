package com.imeanttobe.wol.data.network

import com.imeanttobe.wol.domain.model.TargetHost
import com.imeanttobe.wol.domain.model.WolSendFailureReason
import com.imeanttobe.wol.domain.model.WolSendResult
import com.imeanttobe.wol.domain.model.WolTarget
import java.io.IOException
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.UnknownHostException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class UdpMagicPacketSenderTest {
    @Test
    fun sendTransmitsActual102ByteMagicPacketOverLoopbackDatagramSocket() = runTest {
        DatagramSocket(0, InetAddress.getByName("127.0.0.1")).use { receiver ->
            receiver.soTimeout = 3_000
            val sender = UdpMagicPacketSender(
                broadcastAddressResolver = object : BroadcastAddressResolver {
                    override fun resolveBroadcastAddress(): InetAddress =
                        InetAddress.getByName("127.0.0.1")
                },
            )
            val target = WolTarget(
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
    fun sendUsesBroadcastResolverForBroadcastHost() = runTest {
        var sentAddress: InetAddress? = null
        var sentPort: Int? = null
        var sentPacket: ByteArray? = null
        val subnetBroadcast = InetAddress.getByName("192.168.0.255")

        val sender = UdpMagicPacketSender(
            broadcastAddressResolver = object : BroadcastAddressResolver {
                override fun resolveBroadcastAddress(): InetAddress = subnetBroadcast
            },
            hostResolver = { error("Domain resolver should not be called for Broadcast") },
            datagramTransmitter = { packet, address, port ->
                sentPacket = packet
                sentAddress = address
                sentPort = port
            },
            ioDispatcher = Dispatchers.Unconfined,
        )

        val result = sender.send(
            WolTarget(
                macAddress = "11:22:33:44:55:66",
                host = TargetHost.Broadcast,
                port = 9,
            ),
        )

        assertEquals(WolSendResult.Success, result)
        assertEquals(subnetBroadcast, sentAddress)
        assertEquals(9, sentPort)
        assertArrayEquals(WolMagicPacketBuilder.build("11:22:33:44:55:66"), sentPacket)
    }

    @Test
    fun sendMapsUnknownHostExceptionToUnknownHostFailure() = runTest {
        val sender = UdpMagicPacketSender(
            broadcastAddressResolver = fixedBroadcastResolver(),
            hostResolver = { throw UnknownHostException("unresolved.local") },
            datagramTransmitter = { _, _, _ -> error("Should not transmit when DNS fails") },
            ioDispatcher = Dispatchers.Unconfined,
        )

        val result = sender.send(
            WolTarget(
                macAddress = "AA:BB:CC:DD:EE:FF",
                host = TargetHost.Domain("unresolved.local"),
                port = 9,
            ),
        )

        assertEquals(WolSendResult.Failure(WolSendFailureReason.UnknownHost), result)
    }

    @Test
    fun sendMapsInvalidMacPortAndIpv4ToInvalidAddressFailure() = runTest {
        val sender = UdpMagicPacketSender(
            broadcastAddressResolver = fixedBroadcastResolver(),
            hostResolver = { InetAddress.getByName("127.0.0.1") },
            datagramTransmitter = { _, _, _ -> error("Should not transmit invalid target") },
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
    fun sendMapsIoAndSecurityExceptionsToSendFailed() = runTest {
        val ioSender = UdpMagicPacketSender(
            broadcastAddressResolver = fixedBroadcastResolver(),
            hostResolver = { InetAddress.getByName("127.0.0.1") },
            datagramTransmitter = { _, _, _ -> throw IOException("Network unreachable") },
            ioDispatcher = Dispatchers.Unconfined,
        )
        val securitySender = UdpMagicPacketSender(
            broadcastAddressResolver = fixedBroadcastResolver(),
            hostResolver = { InetAddress.getByName("127.0.0.1") },
            datagramTransmitter = { _, _, _ -> throw SecurityException("Permission denied") },
            ioDispatcher = Dispatchers.Unconfined,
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
    fun sendRethrowsCancellationException() = runTest {
        val sender = UdpMagicPacketSender(
            broadcastAddressResolver = fixedBroadcastResolver(),
            hostResolver = { InetAddress.getByName("127.0.0.1") },
            datagramTransmitter = { _, _, _ -> throw CancellationException("cancelled") },
            ioDispatcher = Dispatchers.Unconfined,
        )

        var caughtCancellation = false
        try {
            sender.send(WolTarget(macAddress = "AA:BB:CC:DD:EE:FF"))
        } catch (_: CancellationException) {
            caughtCancellation = true
        }
        assertTrue(caughtCancellation)
    }

    private fun fixedBroadcastResolver(): BroadcastAddressResolver = object : BroadcastAddressResolver {
        override fun resolveBroadcastAddress(): InetAddress =
            SubnetBroadcastCalculator.globalBroadcastAddress()
    }
}
