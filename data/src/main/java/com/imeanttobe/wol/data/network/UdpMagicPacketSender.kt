package com.imeanttobe.wol.data.network

import android.util.Log
import com.imeanttobe.wol.domain.model.TargetHost
import com.imeanttobe.wol.domain.model.WolSendFailureReason
import com.imeanttobe.wol.domain.model.WolSendResult
import com.imeanttobe.wol.domain.model.WolTarget
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.UnknownHostException
import java.util.concurrent.ExecutionException
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException
import javax.inject.Inject

class UdpMagicPacketSender internal constructor(
    private val broadcastAddressResolver: BroadcastAddressResolver,
    private val hostResolver: (String) -> InetAddress,
    private val datagramTransmitter: (
        packet: ByteArray,
        address: InetAddress,
        port: Int,
        preferLocalNetwork: Boolean,
    ) -> Unit,
    private val ioDispatcher: CoroutineDispatcher,
    private val dnsTimeoutMillis: Long = DNS_LOOKUP_TIMEOUT_MILLIS,
    private val diagnosticLogger: (message: String, throwable: Throwable?) -> Unit = { _, _ -> },
) {
    @Inject
    constructor(
        broadcastAddressResolver: BroadcastAddressResolver,
        localNetworkRegistry: AndroidLocalNetworkRegistry,
    ) : this(
        broadcastAddressResolver = broadcastAddressResolver,
        hostResolver = InetAddress::getByName,
        datagramTransmitter = { packet, address, port, preferLocalNetwork ->
            sendViaDatagramSocket(
                packet = packet,
                address = address,
                port = port,
                preferLocalNetwork = preferLocalNetwork,
                bindSocketToLocalNetwork = { socket ->
                    val localNetwork = localNetworkRegistry.findLocalNetwork() ?: return@sendViaDatagramSocket false
                    localNetwork.bindSocket(socket)
                    true
                },
                onBoundFallback = { exception ->
                    Log.w(
                        LOG_TAG,
                        "Bound local broadcast send failed (${localNetworkRegistry.describeDiagnostics()}), retrying unbound",
                        exception,
                    )
                },
            )
        },
        ioDispatcher = Dispatchers.IO,
        diagnosticLogger = { message, throwable ->
            val details = "$message (${localNetworkRegistry.describeDiagnostics()})"
            if (throwable == null) {
                Log.d(LOG_TAG, details)
            } else {
                Log.w(LOG_TAG, details, throwable)
            }
        },
    )

    internal constructor(
        broadcastAddressResolver: BroadcastAddressResolver,
    ) : this(
        broadcastAddressResolver = broadcastAddressResolver,
        hostResolver = InetAddress::getByName,
        datagramTransmitter = { packet, address, port, preferLocalNetwork ->
            sendViaDatagramSocket(
                packet = packet,
                address = address,
                port = port,
                preferLocalNetwork = preferLocalNetwork,
            )
        },
        ioDispatcher = Dispatchers.IO,
    )

    suspend fun send(target: WolTarget): WolSendResult =
        withContext(ioDispatcher) {
            if (target.port !in WolTarget.MIN_PORT..WolTarget.MAX_PORT) {
                return@withContext WolSendResult.Failure(WolSendFailureReason.InvalidAddress)
            }

            val packet =
                try {
                    WolMagicPacketBuilder.build(target.macAddress)
                } catch (_: IllegalArgumentException) {
                    return@withContext WolSendResult.Failure(WolSendFailureReason.InvalidAddress)
                }

            val isBroadcastTarget = isLocalBroadcastTarget(target.host)

            try {
                val destinationAddress =
                    resolveDestinationAddress(target.host)
                        ?: return@withContext WolSendResult.Failure(WolSendFailureReason.InvalidAddress)
                diagnosticLogger(
                    "Sending WoL packet to ${destinationAddress.hostAddress}:${target.port}, broadcast=$isBroadcastTarget",
                    null,
                )
                datagramTransmitter(packet, destinationAddress, target.port, isBroadcastTarget)
                WolSendResult.Success
            } catch (_: UnknownHostException) {
                WolSendResult.Failure(WolSendFailureReason.UnknownHost)
            } catch (_: IllegalArgumentException) {
                WolSendResult.Failure(WolSendFailureReason.InvalidAddress)
            } catch (exception: SecurityException) {
                diagnosticLogger("WoL send failed with SecurityException (broadcast=$isBroadcastTarget)", exception)
                mapSendException(exception, isBroadcastTarget)
            } catch (exception: IOException) {
                diagnosticLogger("WoL send failed with IOException (broadcast=$isBroadcastTarget)", exception)
                mapSendException(exception, isBroadcastTarget)
            }
        }

    private fun resolveDestinationAddress(host: TargetHost): InetAddress? =
        when (host) {
            TargetHost.Broadcast -> {
                broadcastAddressResolver.resolveBroadcastAddress()
            }

            is TargetHost.Ipv4 -> {
                SubnetBroadcastCalculator
                    .parseIpv4AddressBytes(host.address)
                    ?.let(InetAddress::getByAddress)
            }

            is TargetHost.Domain -> {
                val hostname = host.hostname.trim()
                if (hostname.isEmpty()) null else resolveHostWithTimeout(hostname)
            }
        }

    // InetAddress.getByName blocks outside coroutine cancellation, so bound DNS lookup with a daemon thread timeout.
    @Suppress("SwallowedException")
    private fun resolveHostWithTimeout(hostname: String): InetAddress {
        val future = dnsExecutor.submit<InetAddress> { hostResolver(hostname) }
        val failure: Throwable =
            try {
                return future.get(dnsTimeoutMillis, TimeUnit.MILLISECONDS)
            } catch (timeoutException: TimeoutException) {
                future.cancel(true)
                UnknownHostException("DNS lookup timed out for $hostname").apply { initCause(timeoutException) }
            } catch (interruptedException: InterruptedException) {
                future.cancel(true)
                Thread.currentThread().interrupt()
                UnknownHostException("DNS lookup interrupted for $hostname").apply { initCause(interruptedException) }
            } catch (executionException: ExecutionException) {
                executionException.cause ?: executionException
            }
        throw failure
    }

    private fun mapSendException(
        exception: Exception,
        isBroadcastTarget: Boolean,
    ): WolSendResult.Failure =
        if (isBroadcastTarget && isPermissionDeniedError(exception)) {
            WolSendResult.Failure(WolSendFailureReason.BroadcastPermissionDenied)
        } else {
            WolSendResult.Failure(WolSendFailureReason.SendFailed(exception.message))
        }

    internal companion object {
        private const val LOG_TAG = "ImtwolUdpSender"
        private const val ERRNO_EPERM = 1
        private const val DNS_LOOKUP_TIMEOUT_MILLIS = 3_000L

        private val dnsExecutor =
            Executors.newCachedThreadPool { runnable ->
                Thread(runnable, "ImtwolDnsLookup").apply { isDaemon = true }
            }

        fun isLocalBroadcastTarget(host: TargetHost): Boolean =
            when (host) {
                TargetHost.Broadcast -> true
                is TargetHost.Ipv4 -> SubnetBroadcastCalculator.isLocalBroadcastIpv4(host.address)
                is TargetHost.Domain -> false
            }

        fun isPermissionDeniedError(throwable: Throwable): Boolean =
            generateSequence(throwable) { it.cause }.any { cause ->
                isErrnoEperm(cause) ||
                    cause.message.orEmpty().let { message ->
                        message.contains("EPERM", ignoreCase = true) ||
                            message.contains("Operation not permitted", ignoreCase = true)
                    }
            }

        private fun isErrnoEperm(throwable: Throwable): Boolean {
            if (throwable.javaClass.name != "android.system.ErrnoException") {
                return false
            }
            return runCatching {
                val errnoField = throwable.javaClass.getField("errno")
                errnoField.getInt(throwable) == ERRNO_EPERM
            }.getOrDefault(false)
        }

        fun sendViaDatagramSocket(
            packet: ByteArray,
            address: InetAddress,
            port: Int,
            preferLocalNetwork: Boolean = false,
            bindSocketToLocalNetwork: ((DatagramSocket) -> Boolean)? = null,
            socketSender: (DatagramSocket, DatagramPacket) -> Unit = { socket, datagram ->
                socket.send(datagram)
            },
            onBoundFallback: (IOException) -> Unit = {},
        ) {
            if (preferLocalNetwork && bindSocketToLocalNetwork != null) {
                var attemptedBoundSend = false
                var bindStageCompleted = false
                var boundPermissionException: IOException? = null
                try {
                    DatagramSocket().use { socket ->
                        attemptedBoundSend = bindSocketToLocalNetwork(socket)
                        bindStageCompleted = true
                        socket.broadcast = true
                        val datagramPacket = DatagramPacket(packet, packet.size, address, port)
                        socketSender(socket, datagramPacket)
                    }
                    return
                } catch (exception: IOException) {
                    if (!attemptedBoundSend && bindStageCompleted) {
                        throw exception
                    }
                    if (isPermissionDeniedError(exception)) {
                        boundPermissionException = exception
                    }
                    onBoundFallback(exception)
                }

                sendUnboundWithPermissionFallback(
                    packet = packet,
                    address = address,
                    port = port,
                    socketSender = socketSender,
                    boundPermissionException = boundPermissionException,
                )
                return
            }

            transmitDatagram(packet, address, port, socketSender)
        }

        private fun sendUnboundWithPermissionFallback(
            packet: ByteArray,
            address: InetAddress,
            port: Int,
            socketSender: (DatagramSocket, DatagramPacket) -> Unit,
            boundPermissionException: IOException?,
        ) {
            try {
                transmitDatagram(packet, address, port, socketSender)
            } catch (fallbackException: IOException) {
                if (boundPermissionException != null && !isPermissionDeniedError(fallbackException)) {
                    boundPermissionException.addSuppressed(fallbackException)
                    throw boundPermissionException
                }
                throw fallbackException
            }
        }

        private fun transmitDatagram(
            packet: ByteArray,
            address: InetAddress,
            port: Int,
            socketSender: (DatagramSocket, DatagramPacket) -> Unit,
        ) {
            DatagramSocket().use { socket ->
                socket.broadcast = true
                val datagramPacket = DatagramPacket(packet, packet.size, address, port)
                socketSender(socket, datagramPacket)
            }
        }
    }
}
