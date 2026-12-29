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
