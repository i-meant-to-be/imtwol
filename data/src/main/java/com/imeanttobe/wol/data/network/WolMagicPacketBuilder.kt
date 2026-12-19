package com.imeanttobe.wol.data.network

object WolMagicPacketBuilder {
    const val MAGIC_PACKET_SIZE = 102
    private const val SYNC_STREAM_LENGTH = 6
    private const val MAC_ADDRESS_BYTE_LENGTH = 6
    private const val MAC_REPETITIONS = 16
    private const val HEX_RADIX = 16

    fun build(macAddress: String): ByteArray {
        val macBytes = parseMacAddress(macAddress)
        val packet = ByteArray(MAGIC_PACKET_SIZE)
        for (index in 0 until SYNC_STREAM_LENGTH) {
            packet[index] = 0xFF.toByte()
        }
        for (repetition in 0 until MAC_REPETITIONS) {
            val offset = SYNC_STREAM_LENGTH + repetition * MAC_ADDRESS_BYTE_LENGTH
            macBytes.copyInto(packet, destinationOffset = offset)
        }
        return packet
    }

    fun parseMacAddress(macAddress: String): ByteArray {
        val trimmed = macAddress.trim()
        val segments = trimmed.split(':')
        require(segments.size == MAC_ADDRESS_BYTE_LENGTH) {
            "Invalid MAC address format: $macAddress"
        }
        return ByteArray(MAC_ADDRESS_BYTE_LENGTH) { index ->
            val segment = segments[index]
            require(segment.length == 2 && segment.all(::isHexDigit)) {
                "Invalid MAC address octet at index $index: $macAddress"
            }
            segment.toInt(HEX_RADIX).toByte()
        }
    }

    private fun isHexDigit(ch: Char): Boolean = ch in '0'..'9' || ch in 'a'..'f' || ch in 'A'..'F'
}
