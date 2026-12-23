package com.example.adb

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.net.wifi.WifiManager
import android.os.Build
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.net.InetAddress

data class AdbEndpoint(
    val host: String,
    val port: Int,
    val serviceName: String,
)

/**
 * Discovers Android 11+ Wireless Debugging mDNS services strictly on the local device:
 * - `_adb-tls-pairing._tcp.` when "Pair device with pairing code" dialog is open
 * - `_adb-tls-connect._tcp.` when Wireless Debugging toggle is on
 */
class AdbMdnsDiscovery(context: Context) {

    private val appContext = context.applicationContext
    private val nsdManager = appContext.getSystemService(NsdManager::class.java)
    private val wifiManager = appContext.getSystemService(WifiManager::class.java)
    private var multicastLock: WifiManager.MulticastLock? = null

    private val _pairingEndpoint = MutableStateFlow<AdbEndpoint?>(null)
    val pairingEndpoint: StateFlow<AdbEndpoint?> = _pairingEndpoint.asStateFlow()

    private val _connectEndpoint = MutableStateFlow<AdbEndpoint?>(null)
    val connectEndpoint: StateFlow<AdbEndpoint?> = _connectEndpoint.asStateFlow()

    private var pairingListener: NsdManager.DiscoveryListener? = null
    private var connectListener: NsdManager.DiscoveryListener? = null
    private var running = false

    @Synchronized
    fun start() {
        if (running) return
        running = true
        acquireMulticastLock()

        pairingListener = createDiscoveryListener(
            serviceType = SERVICE_PAIRING,
            onFound = { endpoint -> _pairingEndpoint.value = endpoint },
            onLost = { name ->
                if (_pairingEndpoint.value?.serviceName == name) {
                    _pairingEndpoint.value = null
                }
            },
        )
        connectListener = createDiscoveryListener(
            serviceType = SERVICE_CONNECT,
            onFound = { endpoint -> _connectEndpoint.value = endpoint },
            onLost = { name ->
                if (_connectEndpoint.value?.serviceName == name) {
                    _connectEndpoint.value = null
                }
            },
        )

        try {
            nsdManager?.discoverServices(SERVICE_PAIRING, NsdManager.PROTOCOL_DNS_SD, pairingListener)
        } catch (_: Exception) {
        }
        try {
            nsdManager?.discoverServices(SERVICE_CONNECT, NsdManager.PROTOCOL_DNS_SD, connectListener)
        } catch (_: Exception) {
        }
    }

    @Synchronized
    fun stop() {
        if (!running) return
        running = false
        pairingListener?.let {
            try { nsdManager?.stopServiceDiscovery(it) } catch (_: Exception) {}
        }
        connectListener?.let {
            try { nsdManager?.stopServiceDiscovery(it) } catch (_: Exception) {}
        }
        pairingListener = null
        connectListener = null
        releaseMulticastLock()
    }

    private fun createDiscoveryListener(
        serviceType: String,
        onFound: (AdbEndpoint) -> Unit,
        onLost: (String) -> Unit,
    ): NsdManager.DiscoveryListener = object : NsdManager.DiscoveryListener {
        override fun onStartDiscoveryFailed(serviceType: String?, errorCode: Int) = Unit
        override fun onStopDiscoveryFailed(serviceType: String?, errorCode: Int) = Unit
        override fun onDiscoveryStarted(serviceType: String?) = Unit
        override fun onDiscoveryStopped(serviceType: String?) = Unit

        override fun onServiceFound(serviceInfo: NsdServiceInfo) {
            if (!running) return
            resolveEndpoint(serviceInfo, onFound)
        }

        override fun onServiceLost(serviceInfo: NsdServiceInfo) {
            onLost(serviceInfo.serviceName ?: return)
        }
    }

    @Suppress("DEPRECATION")
    private fun resolveEndpoint(
        serviceInfo: NsdServiceInfo,
        onFound: (AdbEndpoint) -> Unit,
    ) {
        val manager = nsdManager ?: return
        try {
            manager.resolveService(
                serviceInfo,
                object : NsdManager.ResolveListener {
                    override fun onResolveFailed(info: NsdServiceInfo?, errorCode: Int) = Unit
                    override fun onServiceResolved(info: NsdServiceInfo) {
                        val port = info.port
                        if (port <= 0) return
                        val hostAddress = info.host?.hostAddress ?: "127.0.0.1"
                        // Prefer local loopback when matching this phone's own interface.
                        val resolvedHost = if (isValidLocalHost(info.host)) {
                            hostAddress
                        } else {
                            "127.0.0.1"
                        }
                        onFound(
                            AdbEndpoint(
                                host = resolvedHost,
                                port = port,
                                serviceName = info.serviceName ?: "",
                            ),
                        )
                    }
                },
            )
        } catch (_: Exception) {
        }
    }

    private fun isValidLocalHost(addr: InetAddress?): Boolean {
        if (addr == null) return false
        return addr.isLoopbackAddress || addr.isSiteLocalAddress || addr.isLinkLocalAddress
    }

    private fun acquireMulticastLock() {
        try {
            if (multicastLock == null) {
                multicastLock = wifiManager?.createMulticastLock("SteadyGuardAdbMdns")?.apply {
                    setReferenceCounted(false)
                }
            }
            if (multicastLock?.isHeld == false) {
                multicastLock?.acquire()
            }
        } catch (_: Exception) {
        }
    }

    private fun releaseMulticastLock() {
        try {
            if (multicastLock?.isHeld == true) {
                multicastLock?.release()
            }
        } catch (_: Exception) {
        }
    }

    companion object {
        const val SERVICE_PAIRING = "_adb-tls-pairing._tcp."
        const val SERVICE_CONNECT = "_adb-tls-connect._tcp."
    }
}
