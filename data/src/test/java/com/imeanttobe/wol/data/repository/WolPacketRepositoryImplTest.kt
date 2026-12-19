package com.imeanttobe.wol.data.repository

import com.imeanttobe.wol.data.network.BroadcastAddressResolver
import com.imeanttobe.wol.data.network.NetworkMonitor
import com.imeanttobe.wol.data.network.NetworkState
import com.imeanttobe.wol.data.network.SubnetBroadcastCalculator
import com.imeanttobe.wol.data.network.UdpMagicPacketSender
import com.imeanttobe.wol.domain.model.TargetHost
import com.imeanttobe.wol.domain.model.WolSendFailureReason
import com.imeanttobe.wol.domain.model.WolSendResult
import com.imeanttobe.wol.domain.model.WolTarget
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.IOException
import java.net.InetAddress

class WolPacketRepositoryImplTest {
    @Test
    fun sendReturnsNoNetworkWithoutAttemptingSocketTransmissionWhenOffline() =
        runTest {
            var transmitCount = 0
            val repository =
                createRepository(
                    networkState =
                        NetworkState(
                            isConnected = false,
                            isLocalNetworkConnected = false,
                            hasLocalNetworkPermission = false,
                        ),
                    datagramTransmitter = { _, _, _, _ -> transmitCount += 1 },
                )

            val result = repository.sendMagicPacket(WolTarget(macAddress = "AA:BB:CC:DD:EE:FF"))

            assertEquals(WolSendResult.Failure(WolSendFailureReason.NoNetwork), result)
            assertEquals(0, transmitCount)
        }

    @Test
    fun sendBlocksLocalBroadcastWithoutSocketTransmissionWhenLocalNetworkUnavailable() =
        runTest {
            var transmitCount = 0
            val repository =
                createRepository(
                    networkState =
                        NetworkState(
                            isConnected = true,
                            isLocalNetworkConnected = false,
                            hasLocalNetworkPermission = true,
                        ),
                    datagramTransmitter = { _, _, _, _ -> transmitCount += 1 },
                )

            val blankHostResult =
                repository.sendMagicPacket(
                    WolTarget(macAddress = "AA:BB:CC:DD:EE:FF", host = TargetHost.Broadcast),
                )
            val globalBroadcastResult =
                repository.sendMagicPacket(
                    WolTarget(macAddress = "AA:BB:CC:DD:EE:FF", host = TargetHost.Ipv4("255.255.255.255")),
                )
            val localDirectedBroadcastResult =
                repository.sendMagicPacket(
                    WolTarget(macAddress = "AA:BB:CC:DD:EE:FF", host = TargetHost.Ipv4("192.168.0.255")),
                )

            assertEquals(0, transmitCount)
            assertEquals(
                WolSendResult.Failure(WolSendFailureReason.LocalNetworkUnavailable),
                blankHostResult,
            )
            assertEquals(
                WolSendResult.Failure(WolSendFailureReason.LocalNetworkUnavailable),
                globalBroadcastResult,
            )
            assertEquals(
                WolSendResult.Failure(WolSendFailureReason.LocalNetworkUnavailable),
                localDirectedBroadcastResult,
            )
        }

    @Test
    fun sendRequiresLocalNetworkPermissionForLocalTargetsButNotForExternalTargets() =
        runTest {
            var transmitCount = 0
            val repository =
                createRepository(
                    networkState =
                        NetworkState(
                            isConnected = true,
                            isLocalNetworkConnected = true,
                            hasLocalNetworkPermission = false,
                        ),
                    datagramTransmitter = { _, _, _, _ -> transmitCount += 1 },
                )

            assertEquals(
                WolSendResult.Failure(WolSendFailureReason.LocalNetworkPermissionRequired),
                repository.sendMagicPacket(WolTarget(macAddress = "AA:BB:CC:DD:EE:FF", host = TargetHost.Broadcast)),
            )
            assertEquals(
                WolSendResult.Failure(WolSendFailureReason.LocalNetworkPermissionRequired),
                repository.sendMagicPacket(
                    WolTarget(macAddress = "AA:BB:CC:DD:EE:FF", host = TargetHost.Ipv4("192.168.0.255")),
                ),
            )
            assertEquals(
                WolSendResult.Failure(WolSendFailureReason.LocalNetworkPermissionRequired),
                repository.sendMagicPacket(
                    WolTarget(macAddress = "AA:BB:CC:DD:EE:FF", host = TargetHost.Ipv4("192.168.0.208")),
                ),
            )
            assertEquals(0, transmitCount)

            assertEquals(
                WolSendResult.Success,
                repository.sendMagicPacket(
                    WolTarget(macAddress = "AA:BB:CC:DD:EE:FF", host = TargetHost.Ipv4("203.0.113.10")),
                ),
            )
            assertEquals(
                WolSendResult.Success,
                repository.sendMagicPacket(
                    WolTarget(macAddress = "AA:BB:CC:DD:EE:FF", host = TargetHost.Domain("home.example.com")),
                ),
            )
            assertEquals(2, transmitCount)
        }

    @Test
    fun sendReturnsSuccessForLocalBroadcastOnLocalNetworkAndUnicastOrDomainOffLocalNetwork() =
        runTest {
            val localRepo =
                createRepository(
                    networkState = NetworkState(isConnected = true, isLocalNetworkConnected = true),
                    datagramTransmitter = { _, _, _, _ -> },
                )
            val cellularOrVpnRepo =
                createRepository(
                    networkState = NetworkState(isConnected = true, isLocalNetworkConnected = false),
                    datagramTransmitter = { _, _, _, _ -> },
                )

            assertEquals(
                WolSendResult.Success,
                localRepo.sendMagicPacket(WolTarget(macAddress = "AA:BB:CC:DD:EE:FF", host = TargetHost.Broadcast)),
            )
            assertEquals(
                WolSendResult.Success,
                cellularOrVpnRepo.sendMagicPacket(
                    WolTarget(macAddress = "AA:BB:CC:DD:EE:FF", host = TargetHost.Ipv4("192.168.0.208")),
                ),
            )
            assertEquals(
                WolSendResult.Success,
                cellularOrVpnRepo.sendMagicPacket(
                    WolTarget(macAddress = "AA:BB:CC:DD:EE:FF", host = TargetHost.Domain("home.example.com")),
                ),
            )
            assertEquals(
                WolSendResult.Success,
                cellularOrVpnRepo.sendMagicPacket(
                    WolTarget(macAddress = "AA:BB:CC:DD:EE:FF", host = TargetHost.Ipv4("203.0.113.10")),
                ),
            )
        }

    @Test
    fun sendPropagatesBroadcastPermissionDeniedWhenLocalNetworkBroadcastHitsEperm() =
        runTest {
            val repository =
                createRepository(
                    networkState = NetworkState(isConnected = true, isLocalNetworkConnected = true),
                    datagramTransmitter = { _, _, _, _ ->
                        throw IOException("sendto failed: EPERM (Operation not permitted)")
                    },
                )

            val result =
                repository.sendMagicPacket(
                    WolTarget(macAddress = "AA:BB:CC:DD:EE:FF", host = TargetHost.Broadcast),
                )

            assertEquals(WolSendResult.Failure(WolSendFailureReason.BroadcastPermissionDenied), result)
        }

    private fun createRepository(
        networkState: NetworkState,
        datagramTransmitter: (ByteArray, InetAddress, Int, Boolean) -> Unit,
    ): WolPacketRepositoryImpl {
        val networkMonitor =
            object : NetworkMonitor {
                override fun getNetworkState(): NetworkState = networkState
            }
        val broadcastAddressResolver =
            object : BroadcastAddressResolver {
                override fun resolveBroadcastAddress(): InetAddress = SubnetBroadcastCalculator.globalBroadcastAddress()
            }
        val sender =
            UdpMagicPacketSender(
                broadcastAddressResolver = broadcastAddressResolver,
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
