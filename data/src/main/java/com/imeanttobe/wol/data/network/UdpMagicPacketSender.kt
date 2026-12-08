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
import javax.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class UdpMagicPacketSender internal constructor(
    private val broadcastAddressResolver: BroadcastAddressResolver,
    private val hostResolver: (String) -> InetAddress,
    private val datagramTransmitter: (packet: ByteArray, address: InetAddress, port: Int) -> Unit,
    private val ioDispatcher: CoroutineDispatcher,
) {
    @Inject
    constructor(
        broadcastAddressResolver: BroadcastAddressResolver,
    ) : this(
        broadcastAddressResolver = broadcastAddressResolver,
        hostResolver = InetAddress::getByName,
        datagramTransmitter = ::sendViaDatagramSocket,
        ioDispatcher = Dispatchers.IO,
    )

    suspend fun send(target: WolTarget): WolSendResult = withContext(ioDispatcher) {
        if (target.port !in WolTarget.MIN_PORT..WolTarget.MAX_PORT) {
            return@withContext WolSendResult.Failure(WolSendFailureReason.InvalidAddress)
        }

        val packet = try {
            WolMagicPacketBuilder.build(target.macAddress)
        } catch (_: IllegalArgumentException) {
            return@withContext WolSendResult.Failure(WolSendFailureReason.InvalidAddress)
        }

        try {
            val destinationAddress = resolveDestinationAddress(target.host)
                ?: return@withContext WolSendResult.Failure(WolSendFailureReason.InvalidAddress)
            datagramTransmitter(packet, destinationAddress, target.port)
            WolSendResult.Success
        } catch (_: UnknownHostException) {
            WolSendResult.Failure(WolSendFailureReason.UnknownHost)
        } catch (_: IllegalArgumentException) {
            WolSendResult.Failure(WolSendFailureReason.InvalidAddress)
        } catch (exception: SecurityException) {
            WolSendResult.Failure(WolSendFailureReason.SendFailed(exception.message))
        } catch (exception: IOException) {
            WolSendResult.Failure(WolSendFailureReason.SendFailed(exception.message))
        }
    }

    private fun resolveDestinationAddress(host: TargetHost): InetAddress? = when (host) {
        TargetHost.Broadcast -> broadcastAddressResolver.resolveBroadcastAddress()
        is TargetHost.Ipv4 -> SubnetBroadcastCalculator.parseIpv4AddressBytes(host.address)
            ?.let(InetAddress::getByAddress)
        is TargetHost.Domain -> {
            val hostname = host.hostname.trim()
            if (hostname.isEmpty()) null else hostResolver(hostname)
        }
    }

    private companion object {
        fun sendViaDatagramSocket(
            packet: ByteArray,
            address: InetAddress,
            port: Int,
        ) {
            DatagramSocket().use { socket ->
                socket.broadcast = true
                val datagramPacket = DatagramPacket(packet, packet.size, address, port)
                socket.send(datagramPacket)
            }
        }
    }
}
