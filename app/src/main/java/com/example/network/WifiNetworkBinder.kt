package com.example.network

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import java.net.InetAddress
import javax.net.SocketFactory
import okhttp3.Dns

/**
 * Locates the active Wi-Fi [Network] via [ConnectivityManager] so HTTP calls to local router
 * gateways (e.g. 192.168.0.1) are routed over Wi-Fi rather than cellular mobile data.
 */
interface WifiNetworkProvider {
  fun findWifiNetwork(): Network?

  fun isWifiConnected(): Boolean

  fun socketFactoryOrNull(): SocketFactory? = runCatching { findWifiNetwork()?.socketFactory }.getOrNull()

  fun dnsOrNull(): Dns? {
    val network = runCatching { findWifiNetwork() }.getOrNull() ?: return null
    return object : Dns {
      override fun lookup(hostname: String): List<InetAddress> {
        return try {
          network.getAllByName(hostname).toList()
        } catch (_: Exception) {
          InetAddress.getAllByName(hostname).toList()
        }
      }
    }
  }
}

class AndroidWifiNetworkProvider(private val context: Context) : WifiNetworkProvider {

  private val connectivityManager: ConnectivityManager?
    get() = runCatching { context.getSystemService(ConnectivityManager::class.java) }.getOrNull()

  override fun findWifiNetwork(): Network? {
    val cm = connectivityManager ?: return null

    val active = runCatching { cm.activeNetwork }.getOrNull()
    if (active != null && hasWifiTransport(cm, active)) {
      return active
    }

    @Suppress("DEPRECATION")
    val networks = runCatching { cm.allNetworks }.getOrNull().orEmpty()
    return networks.firstOrNull { network -> hasWifiTransport(cm, network) }
  }

  override fun isWifiConnected(): Boolean = runCatching { findWifiNetwork() != null }.getOrDefault(false)

  private fun hasWifiTransport(cm: ConnectivityManager, network: Network): Boolean =
    runCatching {
        val caps = cm.getNetworkCapabilities(network) ?: return@runCatching false
        caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
      }
      .getOrDefault(false)
}
