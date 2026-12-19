package com.imeanttobe.wol.data.network

import java.net.Inet4Address
import java.net.InetAddress

data class Ipv4Prefix(
    val addressBytes: ByteArray,
    val prefixLength: Int,
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is Ipv4Prefix) return false
        return prefixLength == other.prefixLength && addressBytes.contentEquals(other.addressBytes)
    }

    override fun hashCode(): Int {
        var result = addressBytes.contentHashCode()
        result = 31 * result + prefixLength
        return result
    }
}

object SubnetBroadcastCalculator {
    private const val IPV4_BYTE_LENGTH = 4
    private const val MIN_BROADCAST_PREFIX = 1
    private const val MAX_BROADCAST_PREFIX = 30

    private val GLOBAL_BROADCAST_BYTES: ByteArray =
        byteArrayOf(
            0xFF.toByte(),
            0xFF.toByte(),
            0xFF.toByte(),
            0xFF.toByte(),
        )

    fun globalBroadcastAddress(): InetAddress = InetAddress.getByAddress(GLOBAL_BROADCAST_BYTES.copyOf())

    fun calculate(
        addressBytes: ByteArray,
        prefixLength: Int,
    ): ByteArray? {
        if (addressBytes.size != IPV4_BYTE_LENGTH) return null
        if (prefixLength !in MIN_BROADCAST_PREFIX..MAX_BROADCAST_PREFIX) return null
        if (isLoopback(addressBytes) || isLinkLocal(addressBytes) || isUnspecified(addressBytes)) {
            return null
        }

        val ipInt = toInt(addressBytes)
        val mask = -1 shl (32 - prefixLength)
        val broadcastInt = ipInt or mask.inv()
        return toBytes(broadcastInt)
    }

    fun resolveFromPrefixes(prefixes: List<Ipv4Prefix>): InetAddress {
        for (prefix in prefixes) {
            val broadcastBytes = calculate(prefix.addressBytes, prefix.prefixLength)
            if (broadcastBytes != null) {
                return InetAddress.getByAddress(broadcastBytes)
            }
        }
        return globalBroadcastAddress()
    }

    fun parseIpv4AddressBytes(address: String): ByteArray? {
        val trimmed = address.trim()
        val parts = trimmed.split('.')
        if (parts.size != IPV4_BYTE_LENGTH) return null

        val result = ByteArray(IPV4_BYTE_LENGTH)
        for (index in parts.indices) {
            val part = parts[index]
            if (part.isEmpty() || part.length > 3) return null
            if (part.length > 1 && part[0] == '0') return null
            if (!part.all { it in '0'..'9' }) return null
            val octet = part.toIntOrNull() ?: return null
            if (octet !in 0..255) return null
            result[index] = octet.toByte()
        }
        return result
    }

    fun isLocalBroadcastIpv4(address: String): Boolean {
        val bytes = parseIpv4AddressBytes(address) ?: return false
        return isLocalBroadcastIpv4(bytes)
    }

    fun isLocalBroadcastIpv4(bytes: ByteArray): Boolean {
        if (bytes.size != IPV4_BYTE_LENGTH) return false
        val b0 = bytes[0].toInt() and 0xFF
        val b1 = bytes[1].toInt() and 0xFF
        val b2 = bytes[2].toInt() and 0xFF
        val b3 = bytes[3].toInt() and 0xFF

        if (b0 == 255 && b1 == 255 && b2 == 255 && b3 == 255) return true
        if (b3 != 255) return false

        return isPrivateOrLinkLocalIpv4(b0, b1)
    }

    fun isLocalIpv4(address: String): Boolean {
        val bytes = parseIpv4AddressBytes(address) ?: return false
        return isLocalIpv4(bytes)
    }

    fun isLocalIpv4(bytes: ByteArray): Boolean {
        if (bytes.size != IPV4_BYTE_LENGTH) return false
        val b0 = bytes[0].toInt() and 0xFF
        val b1 = bytes[1].toInt() and 0xFF
        val b2 = bytes[2].toInt() and 0xFF
        val b3 = bytes[3].toInt() and 0xFF

        if (b0 == 255 && b1 == 255 && b2 == 255 && b3 == 255) return true
        return isPrivateOrLinkLocalIpv4(b0, b1)
    }

    private fun isPrivateOrLinkLocalIpv4(
        b0: Int,
        b1: Int,
    ): Boolean =
        b0 == 10 ||
            (b0 == 172 && b1 in 16..31) ||
            (b0 == 192 && b1 == 168) ||
            (b0 == 169 && b1 == 254)

    fun isUsableBroadcastAddress(address: InetAddress?): Boolean {
        if (address !is Inet4Address) return false
        val bytes = address.address
        return !isLoopback(bytes) && !isUnspecified(bytes)
    }

    private fun isLoopback(bytes: ByteArray): Boolean = (bytes[0].toInt() and 0xFF) == 127

    private fun isLinkLocal(bytes: ByteArray): Boolean =
        (bytes[0].toInt() and 0xFF) == 169 && (bytes[1].toInt() and 0xFF) == 254

    private fun isUnspecified(bytes: ByteArray): Boolean = bytes.all { it == 0.toByte() }

    private fun toInt(bytes: ByteArray): Int =
        ((bytes[0].toInt() and 0xFF) shl 24) or
            ((bytes[1].toInt() and 0xFF) shl 16) or
            ((bytes[2].toInt() and 0xFF) shl 8) or
            (bytes[3].toInt() and 0xFF)

    private fun toBytes(value: Int): ByteArray =
        byteArrayOf(
            ((value ushr 24) and 0xFF).toByte(),
            ((value ushr 16) and 0xFF).toByte(),
            ((value ushr 8) and 0xFF).toByte(),
            (value and 0xFF).toByte(),
        )
}
