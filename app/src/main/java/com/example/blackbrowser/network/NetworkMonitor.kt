package com.example.blackbrowser.network

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

interface NetworkStateProvider {
    val networkState: StateFlow<NetworkSnapshot>
    fun refreshCurrentState(): NetworkSnapshot
    fun startObserving() {}
    fun stopObserving() {}
}

class AndroidNetworkMonitor(context: Context) : NetworkStateProvider {

    private val connectivityManager =
        context.applicationContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager

    private val _networkState = MutableStateFlow(readSnapshot())
    override val networkState: StateFlow<NetworkSnapshot> = _networkState.asStateFlow()

    private var callback: ConnectivityManager.NetworkCallback? = null

    override fun refreshCurrentState(): NetworkSnapshot {
        val current = readSnapshot()
        _networkState.value = current
        return current
    }

    override fun startObserving() {
        val cm = connectivityManager ?: return
        if (callback != null) return

        val networkCallback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                refreshCurrentState()
            }

            override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) {
                refreshCurrentState()
            }

            override fun onLost(network: Network) {
                refreshCurrentState()
            }

            override fun onUnavailable() {
                refreshCurrentState()
            }
        }
        callback = networkCallback
        runCatching {
            cm.registerDefaultNetworkCallback(networkCallback)
        }.onFailure {
            callback = null
        }
        refreshCurrentState()
    }

    override fun stopObserving() {
        val cm = connectivityManager ?: return
        val activeCallback = callback ?: return
        runCatching { cm.unregisterNetworkCallback(activeCallback) }
        callback = null
    }

    private fun readSnapshot(): NetworkSnapshot {
        val cm = connectivityManager ?: return NetworkSnapshot()
        val activeNetwork = cm.activeNetwork ?: return NetworkSnapshot(
            connectionType = ConnectionType.OFFLINE,
            isConnected = false,
            isValidated = false,
            isMetered = false,
            networkSignature = "offline",
        )
        val caps = cm.getNetworkCapabilities(activeNetwork) ?: return NetworkSnapshot(
            connectionType = ConnectionType.OFFLINE,
            isConnected = false,
            isValidated = false,
            isMetered = false,
            networkSignature = "offline",
        )

        val hasInternet = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        val isValidated = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
        val connectionType = when {
            !hasInternet -> ConnectionType.OFFLINE
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> ConnectionType.WIFI
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> ConnectionType.CELLULAR
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> ConnectionType.ETHERNET
            caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN) -> ConnectionType.VPN
            else -> ConnectionType.OTHER
        }
        val isMetered = cm.isActiveNetworkMetered
        val signature = "${connectionType.name}:${activeNetwork.hashCode()}:$isValidated:$isMetered"

        return NetworkSnapshot(
            connectionType = connectionType,
            isConnected = hasInternet,
            isValidated = isValidated,
            isMetered = isMetered,
            networkSignature = signature,
            updatedAtEpochMs = System.currentTimeMillis(),
        )
    }
}
