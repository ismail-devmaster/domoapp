package com.example.network

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import com.example.model.NetworkSnapshot
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Event-driven ConnectivityManager observer (zero polling) tracking real Wi-Fi/Ethernet
 * and Internet availability on wall-mounted tablets.
 */
class NetworkMonitor(context: Context) {

  private val connectivityManager =
    context.applicationContext.getSystemService(ConnectivityManager::class.java)

  private val _snapshot = MutableStateFlow(readCurrentSnapshot())
  val snapshot: StateFlow<NetworkSnapshot> = _snapshot.asStateFlow()

  private var registered = false

  private val callback =
    object : ConnectivityManager.NetworkCallback() {
      override fun onAvailable(network: Network) {
        _snapshot.value = readCurrentSnapshot()
      }

      override fun onLost(network: Network) {
        _snapshot.value = NetworkSnapshot()
      }

      override fun onCapabilitiesChanged(
        network: Network,
        networkCapabilities: NetworkCapabilities,
      ) {
        _snapshot.value = buildSnapshot(networkCapabilities)
      }
    }

  fun start() {
    if (registered) return
    val wasRegistered =
      runCatching {
          connectivityManager?.registerDefaultNetworkCallback(callback)
          true
        }
        .getOrDefault(false)
    registered = wasRegistered
    if (wasRegistered) {
      _snapshot.value = readCurrentSnapshot()
    }
  }

  fun stop() {
    if (!registered) return
    runCatching { connectivityManager?.unregisterNetworkCallback(callback) }
    registered = false
  }

  fun readCurrentSnapshot(): NetworkSnapshot {
    val cm = connectivityManager ?: return NetworkSnapshot()
    val network = cm.activeNetwork ?: return NetworkSnapshot()
    val caps = cm.getNetworkCapabilities(network) ?: return NetworkSnapshot()
    return buildSnapshot(caps)
  }

  private fun buildSnapshot(caps: NetworkCapabilities): NetworkSnapshot {
    val isWifiOrEth =
      caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
        caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
    val hasInternet =
      caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
        caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    return NetworkSnapshot(
      hasNetwork = true,
      isWifiOrEthernet = isWifiOrEth,
      hasInternetCapability = hasInternet,
    )
  }
}
