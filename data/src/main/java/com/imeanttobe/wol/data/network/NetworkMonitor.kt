package com.imeanttobe.wol.data.network

data class NetworkState(
    val isConnected: Boolean,
    val isLocalNetworkConnected: Boolean,
)

interface NetworkMonitor {
    fun getNetworkState(): NetworkState
}
