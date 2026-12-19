package com.imeanttobe.wol.data.network

import javax.inject.Inject

class AndroidNetworkMonitor
    @Inject
    constructor(
        private val localNetworkRegistry: AndroidLocalNetworkRegistry,
    ) : NetworkMonitor {
        override fun getNetworkState(): NetworkState {
            val isLocalNetworkConnected = localNetworkRegistry.findLocalNetwork() != null
            val isConnected = isLocalNetworkConnected || localNetworkRegistry.isActiveNetworkInternetCapable()
            val hasLocalNetworkPermission = localNetworkRegistry.hasLocalNetworkPermission()

            return NetworkState(
                isConnected = isConnected,
                isLocalNetworkConnected = isLocalNetworkConnected,
                hasLocalNetworkPermission = hasLocalNetworkPermission,
            )
        }
    }
