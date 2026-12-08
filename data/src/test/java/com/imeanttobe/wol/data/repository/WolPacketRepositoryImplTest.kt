package com.imeanttobe.wol.data.repository

import com.imeanttobe.wol.data.network.BroadcastAddressResolver
import com.imeanttobe.wol.data.network.NetworkMonitor
import com.imeanttobe.wol.data.network.NetworkState
import com.imeanttobe.wol.data.network.SubnetBroadcastCalculator
import com.imeanttobe.wol.data.network.UdpMagicPacketSender
import com.imeanttobe.wol.domain.model.TargetHost
import com.imeanttobe.wol.domain.model.WolSendFailureReason
import com.imeanttobe.wol.domain.model.WolSendResult
import com.imeanttobe.wol.domain.model.WolSendWarning
import com.imeanttobe.wol.domain.model.WolTarget
import java.io.IOException
import java.net.InetAddress
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class WolPacketRepositoryImplTest {
    @Test
    fun sendReturnsNoNetworkWithoutAttemptingSocketTransmissionWhenOffline() = runTest {
        var transmitCount = 0
        val repository = createRepository(
            networkState = NetworkState(isConnected = false, isLocalNetworkConnected = false),
            datagramTransmitter = { _, _, _ -> transmitCount += 1 },
        )

        val result = repository.sendMagicPacket(WolTarget(macAddress = "AA:BB:CC:DD:EE:FF"))

        assertEquals(WolSendResult.Failure(WolSendFailureReason.NoNetwork), result)
        assertEquals(0, transmitCount)
    }

    @Test
    fun sendAttemptsTransmissionAndReturnsWarningWhenLocalNetworkUnavailableForBroadcast() = runTest {
        var transmitCount = 0
        val repository = createRepository(
            networkState = NetworkState(isConnected = true, isLocalNetworkConnected = false),
            datagramTransmitter = { _, _, _ -> transmitCount += 1 },
        )

        val blankHostResult = repository.sendMagicPacket(
            WolTarget(macAddress = "AA:BB:CC:DD:EE:FF", host = TargetHost.Broadcast),
        )
        val globalBroadcastResult = repository.sendMagicPacket(
            WolTarget(macAddress = "AA:BB:CC:DD:EE:FF", host = TargetHost.Ipv4("255.255.255.255")),
        )
        val localDirectedBroadcastResult = repository.sendMagicPacket(
            WolTarget(macAddress = "AA:BB:CC:DD:EE:FF", host = TargetHost.Ipv4("192.168.0.255")),
        )

        assertEquals(3, transmitCount)
        assertEquals(
            WolSendResult.SuccessWithWarning(WolSendWarning.LOCAL_NETWORK_UNAVAILABLE_FOR_BROADCAST),
            blankHostResult,
        )
        assertEquals(
            WolSendResult.SuccessWithWarning(WolSendWarning.LOCAL_NETWORK_UNAVAILABLE_FOR_BROADCAST),
            globalBroadcastResult,
        )
        assertEquals(
            WolSendResult.SuccessWithWarning(WolSendWarning.LOCAL_NETWORK_UNAVAILABLE_FOR_BROADCAST),
            localDirectedBroadcastResult,
        )
    }

    @Test
    fun sendReturnsPlainSuccessWhenLocalNetworkConnectedOrNonBroadcastTarget() = runTest {
        val localRepo = createRepository(
            networkState = NetworkState(isConnected = true, isLocalNetworkConnected = true),
            datagramTransmitter = { _, _, _ -> },
        )
        val cellularRepo = createRepository(
            networkState = NetworkState(isConnected = true, isLocalNetworkConnected = false),
            datagramTransmitter = { _, _, _ -> },
        )

        assertEquals(
            WolSendResult.Success,
            localRepo.sendMagicPacket(WolTarget(macAddress = "AA:BB:CC:DD:EE:FF", host = TargetHost.Broadcast)),
        )
        assertEquals(
            WolSendResult.Success,
            cellularRepo.sendMagicPacket(
                WolTarget(macAddress = "AA:BB:CC:DD:EE:FF", host = TargetHost.Domain("home.example.com")),
            ),
        )
        assertEquals(
            WolSendResult.Success,
            cellularRepo.sendMagicPacket(
                WolTarget(macAddress = "AA:BB:CC:DD:EE:FF", host = TargetHost.Ipv4("203.0.113.10")),
            ),
        )
    }

    @Test
    fun sendReturnsFailureWithoutWarningWhenBroadcastTransmitFailsOffLocalNetwork() = runTest {
        val repository = createRepository(
            networkState = NetworkState(isConnected = true, isLocalNetworkConnected = false),
            datagramTransmitter = { _, _, _ -> throw IOException("Socket error") },
        )

        val result = repository.sendMagicPacket(
            WolTarget(macAddress = "AA:BB:CC:DD:EE:FF", host = TargetHost.Broadcast),
        )

        assertEquals(WolSendResult.Failure(WolSendFailureReason.SendFailed("Socket error")), result)
    }

    private fun createRepository(
        networkState: NetworkState,
        datagramTransmitter: (ByteArray, InetAddress, Int) -> Unit,
    ): WolPacketRepositoryImpl {
        val networkMonitor = object : NetworkMonitor {
            override fun getNetworkState(): NetworkState = networkState
        }
        val sender = UdpMagicPacketSender(
            broadcastAddressResolver = object : BroadcastAddressResolver {
                override fun resolveBroadcastAddress(): InetAddress =
                    SubnetBroadcastCalculator.globalBroadcastAddress()
            },
            hostResolver = { InetAddress.getByName("203.0.113.10") },
            datagramTransmitter = datagramTransmitter,
            ioDispatcher = Dispatchers.Unconfined,
        )
        return WolPacketRepositoryImpl(
            networkMonitor = networkMonitor,
            magicPacketSender = sender,
        )
    }
}
