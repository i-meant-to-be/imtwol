package com.imeanttobe.wol.data.network

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.os.Build
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AndroidLocalNetworkRegistry
    @Inject
    constructor(
        @param:ApplicationContext private val context: Context,
    ) {
        private val connectivityManager: ConnectivityManager? =
            context.getSystemService(ConnectivityManager::class.java)

        private val trackedLocalNetworks = ConcurrentHashMap.newKeySet<Network>()

        private val networkCallback =
            object : ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: Network) {
                    val capabilities = safeGetCapabilities(network) ?: return
                    updateTrackedNetwork(network, capabilities)
                }

                override fun onCapabilitiesChanged(
                    network: Network,
                    networkCapabilities: NetworkCapabilities,
                ) {
                    updateTrackedNetwork(network, networkCapabilities)
                }

                override fun onLost(network: Network) {
                    trackedLocalNetworks.remove(network)
                }
            }

        init {
            registerLocalNetworkCallback()
        }

        fun findLocalNetwork(): Network? {
            val manager = connectivityManager ?: return null
            return try {
                val activeNetwork = manager.activeNetwork
                val activeCapabilities = activeNetwork?.let(manager::getNetworkCapabilities)
                if (activeNetwork != null && isNonVpnLocalCapabilities(activeCapabilities)) {
                    return activeNetwork
                }

                findTrackedLocalNetwork(manager, removeInvalid = true)
                    ?: findAllNetworksLocalFallback(manager)
            } catch (_: SecurityException) {
                null
            }
        }

        fun getLinkProperties(network: Network) =
            try {
                connectivityManager?.getLinkProperties(network)
            } catch (_: SecurityException) {
                null
            }

        fun isActiveNetworkInternetCapable(): Boolean {
            val manager = connectivityManager ?: return false
            return try {
                val activeNetwork = manager.activeNetwork ?: return false
                val capabilities = manager.getNetworkCapabilities(activeNetwork) ?: return false
                capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            } catch (_: SecurityException) {
                false
            }
        }

        fun hasLocalNetworkPermission(): Boolean {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.CINNAMON_BUN) {
                return true
            }
            return context.checkSelfPermission(Manifest.permission.ACCESS_LOCAL_NETWORK) ==
                PackageManager.PERMISSION_GRANTED
        }

        fun describeDiagnostics(): String {
            val manager = connectivityManager ?: return "sdk=${Build.VERSION.SDK_INT}, connectivityManager=null"
            return try {
                val activeNetwork = manager.activeNetwork
                val activeCapabilities = activeNetwork?.let(manager::getNetworkCapabilities)
                val localNetwork =
                    if (activeNetwork != null && isNonVpnLocalCapabilities(activeCapabilities)) {
                        activeNetwork
                    } else {
                        findTrackedLocalNetwork(manager, removeInvalid = false)
                            ?: findAllNetworksLocalFallback(manager)
                    }
                val localInterface = localNetwork?.let(manager::getLinkProperties)?.interfaceName ?: "none"
                buildString {
                    append("sdk=").append(Build.VERSION.SDK_INT)
                    append(", localPerm=").append(hasLocalNetworkPermission())
                    append(", activeTransports=").append(describeTransports(activeCapabilities))
                    append(", localIface=").append(localInterface)
                    append(", trackedLocalCount=").append(trackedLocalNetworks.size)
                }
            } catch (_: SecurityException) {
                "sdk=${Build.VERSION.SDK_INT}, diagnostics=SecurityException"
            }
        }

        private fun findTrackedLocalNetwork(
            manager: ConnectivityManager,
            removeInvalid: Boolean,
        ): Network? {
            var wifiFallback: Network? = null
            for (network in trackedLocalNetworks) {
                val capabilities = manager.getNetworkCapabilities(network)
                if (!isNonVpnLocalCapabilities(capabilities)) {
                    if (removeInvalid) {
                        trackedLocalNetworks.remove(network)
                    }
                    continue
                }
                if (capabilities != null && capabilities.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)) {
                    return network
                }
                if (wifiFallback == null) {
                    wifiFallback = network
                }
            }
            return wifiFallback
        }

        @Suppress("DEPRECATION")
        private fun findAllNetworksLocalFallback(manager: ConnectivityManager): Network? {
            var wifiFallback: Network? = null
            for (network in manager.allNetworks) {
                val capabilities = manager.getNetworkCapabilities(network)
                if (capabilities == null || !isNonVpnLocalCapabilities(capabilities)) continue
                if (capabilities.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)) {
                    return network
                }
                if (wifiFallback == null) {
                    wifiFallback = network
                }
            }
            return wifiFallback
        }

        private fun registerLocalNetworkCallback() {
            val manager = connectivityManager ?: return
            val request =
                NetworkRequest
                    .Builder()
                    .addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
                    .addTransportType(NetworkCapabilities.TRANSPORT_ETHERNET)
                    .addCapability(NetworkCapabilities.NET_CAPABILITY_NOT_VPN)
                    .removeCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                    .build()
            try {
                manager.registerNetworkCallback(request, networkCallback)
            } catch (_: SecurityException) {
                // Fall back to activeNetwork and allNetworks lookup if callback registration is restricted.
            } catch (_: RuntimeException) {
                // Ignore OS callback limit errors and rely on activeNetwork and allNetworks lookup.
            }
        }

        private fun safeGetCapabilities(network: Network): NetworkCapabilities? =
            try {
                connectivityManager?.getNetworkCapabilities(network)
            } catch (_: SecurityException) {
                null
            }

        private fun updateTrackedNetwork(
            network: Network,
            capabilities: NetworkCapabilities,
        ) {
            if (isNonVpnLocalCapabilities(capabilities)) {
                trackedLocalNetworks.add(network)
            } else {
                trackedLocalNetworks.remove(network)
            }
        }

        private fun isNonVpnLocalCapabilities(capabilities: NetworkCapabilities?): Boolean {
            if (capabilities == null) return false
            if (capabilities.hasTransport(NetworkCapabilities.TRANSPORT_VPN)) return false
            return capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
                capabilities.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
        }

        private fun describeTransports(capabilities: NetworkCapabilities?): String {
            if (capabilities == null) return "none"
            val transports =
                buildList {
                    if (capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) add("WIFI")
                    if (capabilities.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)) add("ETHERNET")
                    if (capabilities.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)) add("CELLULAR")
                    if (capabilities.hasTransport(NetworkCapabilities.TRANSPORT_VPN)) add("VPN")
                }
            return if (transports.isEmpty()) "other" else transports.joinToString("+")
        }
    }
