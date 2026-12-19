package com.imeanttobe.wol.data.network

import java.net.Inet4Address
import java.net.InetAddress
import java.net.NetworkInterface
import java.net.SocketException
import javax.inject.Inject

class AndroidBroadcastAddressResolver
    @Inject
    constructor(
        private val localNetworkRegistry: AndroidLocalNetworkRegistry,
    ) : BroadcastAddressResolver {
        override fun resolveBroadcastAddress(): InetAddress {
            val localNetwork =
                localNetworkRegistry.findLocalNetwork()
                    ?: return SubnetBroadcastCalculator.globalBroadcastAddress()

            val linkProperties = localNetworkRegistry.getLinkProperties(localNetwork)
            val linkPrefixes =
                linkProperties
                    ?.linkAddresses
                    .orEmpty()
                    .mapNotNull { linkAddress ->
                        val ipv4 = linkAddress.address as? Inet4Address ?: return@mapNotNull null
                        Ipv4Prefix(
                            addressBytes = ipv4.address,
                            prefixLength = linkAddress.prefixLength,
                        )
                    }

            for (prefix in linkPrefixes) {
                val calculated =
                    SubnetBroadcastCalculator.calculate(
                        addressBytes = prefix.addressBytes,
                        prefixLength = prefix.prefixLength,
                    )
                if (calculated != null) {
                    return InetAddress.getByAddress(calculated)
                }
            }

            return findBroadcastFromLocalInterfaces(linkProperties?.interfaceName)
                ?: SubnetBroadcastCalculator.globalBroadcastAddress()
        }

        private fun findBroadcastFromLocalInterfaces(preferredInterfaceName: String?): InetAddress? {
            return try {
                val interfaces =
                    NetworkInterface
                        .getNetworkInterfaces()
                        ?.toList()
                        .orEmpty()
                        .sortedByDescending { it.name == preferredInterfaceName }
                for (networkInterface in interfaces) {
                    if (!networkInterface.isUp ||
                        networkInterface.isLoopback ||
                        networkInterface.isPointToPoint ||
                        networkInterface.isVirtual
                    ) {
                        continue
                    }
                    for (interfaceAddress in networkInterface.interfaceAddresses) {
                        val broadcast = interfaceAddress.broadcast
                        if (SubnetBroadcastCalculator.isUsableBroadcastAddress(broadcast)) {
                            return broadcast
                        }
                    }
                }
                null
            } catch (_: SocketException) {
                null
            }
        }
    }
