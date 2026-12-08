package com.imeanttobe.wol.data.network

import java.net.InetAddress

interface BroadcastAddressResolver {
    fun resolveBroadcastAddress(): InetAddress
}
