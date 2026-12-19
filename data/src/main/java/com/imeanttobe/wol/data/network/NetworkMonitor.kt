package com.imeanttobe.wol.data.network

data class NetworkState(
    val isConnected: Boolean,
    val isLocalNetworkConnected: Boolean,
    val hasLocalNetworkPermission: Boolean = true,
)

interface NetworkMonitor {
    fun getNetworkState(): NetworkState
}
