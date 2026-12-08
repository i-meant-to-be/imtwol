package com.imeanttobe.wol.data.network

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

class AndroidNetworkMonitor @Inject constructor(
    @param:ApplicationContext private val context: Context,
) : NetworkMonitor {
    override fun getNetworkState(): NetworkState {
        val connectivityManager = context.getSystemService(ConnectivityManager::class.java)
            ?: return NetworkState(isConnected = false, isLocalNetworkConnected = false)

        return try {
            val activeNetwork = connectivityManager.activeNetwork
                ?: return NetworkState(isConnected = false, isLocalNetworkConnected = false)
            val capabilities = connectivityManager.getNetworkCapabilities(activeNetwork)
                ?: return NetworkState(isConnected = false, isLocalNetworkConnected = false)

            val isLocalNetworkConnected =
                capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
                    capabilities.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
            val isConnected = isLocalNetworkConnected ||
                capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)

            NetworkState(
                isConnected = isConnected,
                isLocalNetworkConnected = isLocalNetworkConnected,
            )
        } catch (_: SecurityException) {
            NetworkState(isConnected = false, isLocalNetworkConnected = false)
        }
    }
}
