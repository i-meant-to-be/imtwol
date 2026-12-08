package com.imeanttobe.wol.data.repository

import com.imeanttobe.wol.data.network.NetworkMonitor
import com.imeanttobe.wol.data.network.SubnetBroadcastCalculator
import com.imeanttobe.wol.data.network.UdpMagicPacketSender
import com.imeanttobe.wol.domain.model.TargetHost
import com.imeanttobe.wol.domain.model.WolSendFailureReason
import com.imeanttobe.wol.domain.model.WolSendResult
import com.imeanttobe.wol.domain.model.WolSendWarning
import com.imeanttobe.wol.domain.model.WolTarget
import com.imeanttobe.wol.domain.repository.WolPacketRepository
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class WolPacketRepositoryImpl @Inject constructor(
    private val networkMonitor: NetworkMonitor,
    private val magicPacketSender: UdpMagicPacketSender,
) : WolPacketRepository {
    override suspend fun sendMagicPacket(target: WolTarget): WolSendResult {
        val networkState = networkMonitor.getNetworkState()
        if (!networkState.isConnected) {
            return WolSendResult.Failure(WolSendFailureReason.NoNetwork)
        }

        val sendResult = magicPacketSender.send(target)
        if (sendResult !is WolSendResult.Success) {
            return sendResult
        }

        return if (isLocalBroadcastTarget(target) && !networkState.isLocalNetworkConnected) {
            WolSendResult.SuccessWithWarning(WolSendWarning.LOCAL_NETWORK_UNAVAILABLE_FOR_BROADCAST)
        } else {
            WolSendResult.Success
        }
    }

    private fun isLocalBroadcastTarget(target: WolTarget): Boolean = when (val host = target.host) {
        TargetHost.Broadcast -> true
        is TargetHost.Ipv4 -> SubnetBroadcastCalculator.isLocalBroadcastIpv4(host.address)
        is TargetHost.Domain -> false
    }
}
