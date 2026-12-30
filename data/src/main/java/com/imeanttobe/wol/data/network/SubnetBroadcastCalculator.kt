package com.imeanttobe.wol.data.network

import com.imeanttobe.wol.domain.model.isLocalIpv4Bytes
import java.net.Inet4Address
import java.net.InetAddress
import com.imeanttobe.wol.domain.model.parseIpv4AddressBytes as parseDomainIpv4AddressBytes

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
    private const val IPV4_BIT_WIDTH = 32
    private const val MIN_BROADCAST_PREFIX = 1
    private const val MAX_BROADCAST_PREFIX = 30
    private const val OCTET_MASK = 0xFF
    private const val MAX_OCTET_VALUE = 255
    private const val LAST_OCTET_INDEX = 3
    private const val SHIFT_OCTET_0 = 24
    private const val SHIFT_OCTET_1 = 16
    private const val SHIFT_OCTET_2 = 8
    private const val LINK_LOCAL_FIRST = 169
    private const val LINK_LOCAL_SECOND = 254
    private const val LOOPBACK_PREFIX = 127

    private val GLOBAL_BROADCAST_BYTES: ByteArray =
        byteArrayOf(
            OCTET_MASK.toByte(),
            OCTET_MASK.toByte(),
            OCTET_MASK.toByte(),
            OCTET_MASK.toByte(),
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
        val mask = -1 shl (IPV4_BIT_WIDTH - prefixLength)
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

    fun parseIpv4AddressBytes(address: String): ByteArray? = parseDomainIpv4AddressBytes(address)

    fun isLocalBroadcastIpv4(address: String): Boolean {
        val bytes = parseIpv4AddressBytes(address) ?: return false
        return isLocalBroadcastIpv4(bytes)
    }

    fun isLocalBroadcastIpv4(bytes: ByteArray): Boolean {
        if (bytes.size != IPV4_BYTE_LENGTH) return false
        val lastOctet = bytes[LAST_OCTET_INDEX].toInt() and OCTET_MASK
        return lastOctet == MAX_OCTET_VALUE && isLocalIpv4Bytes(bytes)
    }

    fun isLocalIpv4(address: String): Boolean {
        val bytes = parseIpv4AddressBytes(address) ?: return false
        return isLocalIpv4(bytes)
    }

    fun isLocalIpv4(bytes: ByteArray): Boolean = isLocalIpv4Bytes(bytes)

    fun isUsableBroadcastAddress(address: InetAddress?): Boolean {
        if (address !is Inet4Address) return false
        val bytes = address.address
        return !isLoopback(bytes) && !isUnspecified(bytes)
    }

    private fun isLoopback(bytes: ByteArray): Boolean = (bytes[0].toInt() and OCTET_MASK) == LOOPBACK_PREFIX

    private fun isLinkLocal(bytes: ByteArray): Boolean =
        (bytes[0].toInt() and OCTET_MASK) == LINK_LOCAL_FIRST &&
            (bytes[1].toInt() and OCTET_MASK) == LINK_LOCAL_SECOND

    private fun isUnspecified(bytes: ByteArray): Boolean = bytes.all { it == 0.toByte() }

    private fun toInt(bytes: ByteArray): Int =
        ((bytes[0].toInt() and OCTET_MASK) shl SHIFT_OCTET_0) or
            ((bytes[1].toInt() and OCTET_MASK) shl SHIFT_OCTET_1) or
            ((bytes[2].toInt() and OCTET_MASK) shl SHIFT_OCTET_2) or
            (bytes[LAST_OCTET_INDEX].toInt() and OCTET_MASK)

    private fun toBytes(value: Int): ByteArray =
        byteArrayOf(
            ((value ushr SHIFT_OCTET_0) and OCTET_MASK).toByte(),
            ((value ushr SHIFT_OCTET_1) and OCTET_MASK).toByte(),
            ((value ushr SHIFT_OCTET_2) and OCTET_MASK).toByte(),
            (value and OCTET_MASK).toByte(),
        )
}
