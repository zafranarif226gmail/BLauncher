package com.movtery.zalithlauncher.utils.network

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.atomic.AtomicBoolean

/** Passive, process-lifetime monitoring: no polling, external ping or automatic uploads. */
object ConnectivityStatus {
    private val started = AtomicBoolean(false)
    private val _online = MutableStateFlow(false)
    val online = _online.asStateFlow()
    @Volatile private var manager: ConnectivityManager? = null

    fun available(context: Context): Boolean = runCatching {
        val cm = context.getSystemService(ConnectivityManager::class.java) ?: return false
        val active = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(active) ?: return false
        OfflinePolicy.hasInternet(true, caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET),
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED))
    }.getOrDefault(false)

    fun initialize(context: Context) {
        if (!started.compareAndSet(false, true)) { refresh(); return }
        manager = context.applicationContext.getSystemService(ConnectivityManager::class.java)
        refresh()
        runCatching {
            manager?.registerDefaultNetworkCallback(object : ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: Network) { refresh() }
                override fun onLost(network: Network) { refresh() }
                override fun onCapabilitiesChanged(network: Network, capabilities: NetworkCapabilities) {
                    if (manager?.activeNetwork == network) {
                        _online.value = OfflinePolicy.hasInternet(true,
                            capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET),
                            capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED))
                    }
                }
            })
        }
    }

    fun refresh() {
        val cm = manager ?: return
        _online.value = runCatching {
            val network = cm.activeNetwork ?: return@runCatching false
            val caps = cm.getNetworkCapabilities(network) ?: return@runCatching false
            OfflinePolicy.hasInternet(true, caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET),
                caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED))
        }.getOrDefault(false)
    }

    // Clients in non-Android unit tests are intentionally unaffected until initialized.
    fun requireInternet() {
        if (started.get()) {
            refresh()
            if (!_online.value) throw OfflineModeException()
        }
    }
}
