package com.imeanttobe.wol.data.repository

import com.imeanttobe.wol.data.network.NetworkMonitor
import com.imeanttobe.wol.data.network.SubnetBroadcastCalculator
import com.imeanttobe.wol.data.network.UdpMagicPacketSender
import com.imeanttobe.wol.domain.model.TargetHost
import com.imeanttobe.wol.domain.model.WolSendFailureReason
import com.imeanttobe.wol.domain.model.WolSendResult
import com.imeanttobe.wol.domain.model.WolTarget
import com.imeanttobe.wol.domain.repository.WolPacketRepository
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class WolPacketRepositoryImpl
    @Inject
    constructor(
        private val networkMonitor: NetworkMonitor,
        private val magicPacketSender: UdpMagicPacketSender,
    ) : WolPacketRepository {
        override suspend fun sendMagicPacket(target: WolTarget): WolSendResult {
            val networkState = networkMonitor.getNetworkState()
            if (!networkState.isConnected) {
                return WolSendResult.Failure(WolSendFailureReason.NoNetwork)
            }

            if (isLocalTarget(target) && !networkState.hasLocalNetworkPermission) {
                return WolSendResult.Failure(WolSendFailureReason.LocalNetworkPermissionRequired)
            }

            if (isLocalBroadcastTarget(target) && !networkState.isLocalNetworkConnected) {
                return WolSendResult.Failure(WolSendFailureReason.LocalNetworkUnavailable)
            }

            return magicPacketSender.send(target)
        }

        private fun isLocalTarget(target: WolTarget): Boolean =
            when (val host = target.host) {
                TargetHost.Broadcast -> true
                is TargetHost.Ipv4 -> SubnetBroadcastCalculator.isLocalIpv4(host.address)
                is TargetHost.Domain -> false
            }

        private fun isLocalBroadcastTarget(target: WolTarget): Boolean =
            when (val host = target.host) {
                TargetHost.Broadcast -> true
                is TargetHost.Ipv4 -> SubnetBroadcastCalculator.isLocalBroadcastIpv4(host.address)
                is TargetHost.Domain -> false
            }
    }
