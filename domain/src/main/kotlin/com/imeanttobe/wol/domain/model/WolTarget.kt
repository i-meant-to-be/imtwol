package com.imeanttobe.wol.domain.model

sealed interface TargetHost {
    data object Broadcast : TargetHost

    data class Ipv4(
        val address: String,
    ) : TargetHost

    data class Domain(
        val hostname: String,
    ) : TargetHost
}

data class WolTarget(
    val macAddress: String,
    val host: TargetHost = TargetHost.Broadcast,
    val port: Int = DEFAULT_PORT,
) {
    companion object {
        const val DEFAULT_PORT = 9
        const val MIN_PORT = 1
        const val MAX_PORT = 65535
        const val MAX_ALIAS_LENGTH = 30
    }
}

private const val IPV4_OCTET_COUNT = 4
private const val MAX_IPV4_OCTET_TEXT_LENGTH = 3
private const val MAX_IPV4_OCTET_VALUE = 255
private const val OCTET_MASK = 0xFF
private const val PRIVATE_CLASS_A_FIRST = 10
private const val PRIVATE_CLASS_B_FIRST = 172
private const val PRIVATE_CLASS_B_SECOND_MIN = 16
private const val PRIVATE_CLASS_B_SECOND_MAX = 31
private const val PRIVATE_CLASS_C_FIRST = 192
private const val PRIVATE_CLASS_C_SECOND = 168
private const val LINK_LOCAL_FIRST = 169
private const val LINK_LOCAL_SECOND = 254

fun TargetHost.isLocalNetworkTarget(): Boolean =
    when (this) {
        TargetHost.Broadcast -> true
        is TargetHost.Ipv4 -> parseIpv4AddressBytes(address)?.let(::isLocalIpv4Bytes) == true
        is TargetHost.Domain -> false
    }

fun isLocalIpv4Bytes(bytes: ByteArray): Boolean {
    if (bytes.size != IPV4_OCTET_COUNT) return false
    if (bytes.all { (it.toInt() and OCTET_MASK) == MAX_IPV4_OCTET_VALUE }) return true
    val first = bytes[0].toInt() and OCTET_MASK
    val second = bytes[1].toInt() and OCTET_MASK
    return first == PRIVATE_CLASS_A_FIRST ||
        (first == PRIVATE_CLASS_B_FIRST && second in PRIVATE_CLASS_B_SECOND_MIN..PRIVATE_CLASS_B_SECOND_MAX) ||
        (first == PRIVATE_CLASS_C_FIRST && second == PRIVATE_CLASS_C_SECOND) ||
        (first == LINK_LOCAL_FIRST && second == LINK_LOCAL_SECOND)
}

fun parseIpv4AddressBytes(address: String): ByteArray? {
    val parts = address.trim().split('.')
    if (parts.size != IPV4_OCTET_COUNT) return null
    val result = ByteArray(IPV4_OCTET_COUNT)
    for (index in parts.indices) {
        val octet = parseIpv4Octet(parts[index]) ?: return null
        result[index] = octet.toByte()
    }
    return result
}

private fun parseIpv4Octet(part: String): Int? {
    val isValidFormat =
        part.isNotEmpty() &&
            part.length <= MAX_IPV4_OCTET_TEXT_LENGTH &&
            (part.length == 1 || part[0] != '0') &&
            part.all { it in '0'..'9' }
    if (!isValidFormat) return null
    return part.toIntOrNull()?.takeIf { it in 0..MAX_IPV4_OCTET_VALUE }
}
