package xyz.x91m0n.oxsong.data.p2p

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.net.wifi.WifiManager
import android.os.Build
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.net.Inet4Address
import java.net.NetworkInterface
import java.util.concurrent.ConcurrentHashMap

data class DiscoveredPeer(
    val serviceName: String,
    val displayName: String,
    val hostIp: String,
    val port: Int,
    val source: String = "LAN"
)

/**
 * Local LAN mDNS discovery and advertising via Android NsdManager + safe MulticastLock.
 */
class LocalPeerDiscovery(private val context: Context) {
    private val nsdManager: NsdManager? = context.getSystemService(Context.NSD_SERVICE) as? NsdManager
    private val wifiManager: WifiManager? =
        context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
    private var multicastLock: WifiManager.MulticastLock? = null

    private var registrationListener: NsdManager.RegistrationListener? = null
    private var discoveryListener: NsdManager.DiscoveryListener? = null
    private var registeredServiceName: String? = null
    private val peersByKey = ConcurrentHashMap<String, DiscoveredPeer>()

    private val _peers = MutableStateFlow<List<DiscoveredPeer>>(emptyList())
    val peers: StateFlow<List<DiscoveredPeer>> = _peers.asStateFlow()

    private val _isDiscovering = MutableStateFlow(false)
    val isDiscovering: StateFlow<Boolean> = _isDiscovering.asStateFlow()

    fun advertise(displayName: String, port: Int) {
        val mgr = nsdManager ?: return
        stopAdvertising()
        val safeName = "0xSong-${displayName.replace(Regex("[^A-Za-z0-9_-]"), "").take(18).ifBlank { "Peer" }}"
        val info = NsdServiceInfo().apply {
            serviceName = safeName
            serviceType = SERVICE_TYPE
            setPort(port)
        }
        val listener = object : NsdManager.RegistrationListener {
            override fun onServiceRegistered(nsdServiceInfo: NsdServiceInfo) {
                registeredServiceName = nsdServiceInfo.serviceName
            }

            override fun onRegistrationFailed(serviceInfo: NsdServiceInfo, errorCode: Int) = Unit
            override fun onServiceUnregistered(serviceInfo: NsdServiceInfo) {
                registeredServiceName = null
            }

            override fun onUnregistrationFailed(serviceInfo: NsdServiceInfo, errorCode: Int) = Unit
        }
        registrationListener = listener
        runCatching {
            mgr.registerService(info, NsdManager.PROTOCOL_DNS_SD, listener)
        }
    }

    fun stopAdvertising() {
        val mgr = nsdManager ?: return
        val listener = registrationListener ?: return
        registrationListener = null
        registeredServiceName = null
        runCatching { mgr.unregisterService(listener) }
    }

    fun startDiscovery() {
        val mgr = nsdManager ?: return
        if (_isDiscovering.value) return
        acquireMulticastLock()
        val listener = object : NsdManager.DiscoveryListener {
            override fun onDiscoveryStarted(regType: String) {
                _isDiscovering.value = true
            }

            override fun onServiceFound(service: NsdServiceInfo) {
                if (!service.serviceType.contains("_oxsong")) return
                if (registeredServiceName != null && service.serviceName == registeredServiceName) return
                resolvePeer(mgr, service)
            }

            override fun onServiceLost(service: NsdServiceInfo) {
                peersByKey.remove(service.serviceName)
                emitPeers()
            }

            override fun onDiscoveryStopped(serviceType: String) {
                _isDiscovering.value = false
            }

            override fun onStartDiscoveryFailed(serviceType: String, errorCode: Int) {
                _isDiscovering.value = false
                runCatching { mgr.stopServiceDiscovery(this) }
            }

            override fun onStopDiscoveryFailed(serviceType: String, errorCode: Int) {
                _isDiscovering.value = false
            }
        }
        discoveryListener = listener
        runCatching {
            mgr.discoverServices(SERVICE_TYPE, NsdManager.PROTOCOL_DNS_SD, listener)
        }
    }

    fun stopDiscovery() {
        val mgr = nsdManager ?: return
        val listener = discoveryListener
        discoveryListener = null
        _isDiscovering.value = false
        if (listener != null) {
            runCatching { mgr.stopServiceDiscovery(listener) }
        }
        releaseMulticastLock()
    }

    fun upsertManualPeer(displayName: String, hostIp: String, port: Int, source: String = "WIFI_DIRECT") {
        val key = "$hostIp:$port"
        peersByKey[key] = DiscoveredPeer(
            serviceName = key,
            displayName = displayName,
            hostIp = hostIp,
            port = port,
            source = source
        )
        emitPeers()
    }

    fun clear() {
        stopDiscovery()
        stopAdvertising()
        peersByKey.clear()
        _peers.value = emptyList()
    }

    @Suppress("DEPRECATION")
    private fun resolvePeer(mgr: NsdManager, info: NsdServiceInfo) {
        val localIp = getLocalWifiIpAddress()
        runCatching {
            mgr.resolveService(info, object : NsdManager.ResolveListener {
                override fun onResolveFailed(serviceInfo: NsdServiceInfo, errorCode: Int) = Unit
                override fun onServiceResolved(serviceInfo: NsdServiceInfo) {
                    val hostAddr = serviceInfo.host?.hostAddress ?: return
                    val port = serviceInfo.port
                    if (port <= 0) return
                    if (localIp != null && hostAddr == localIp && registeredServiceName == serviceInfo.serviceName) {
                        return
                    }
                    val display = serviceInfo.serviceName
                        .removePrefix("0xSong-")
                        .ifBlank { hostAddr }
                    peersByKey[serviceInfo.serviceName] = DiscoveredPeer(
                        serviceName = serviceInfo.serviceName,
                        displayName = display,
                        hostIp = hostAddr,
                        port = port,
                        source = "LAN"
                    )
                    emitPeers()
                }
            })
        }
    }

    private fun emitPeers() {
        _peers.update {
            peersByKey.values.sortedBy { p -> "${p.displayName}_${p.hostIp}" }
        }
    }

    private fun acquireMulticastLock() {
        if (multicastLock?.isHeld == true) return
        runCatching {
            val lock = wifiManager?.createMulticastLock("oxsong_nsd_lock")?.apply {
                setReferenceCounted(false)
                acquire()
            }
            multicastLock = lock
        }
    }

    private fun releaseMulticastLock() {
        runCatching {
            if (multicastLock?.isHeld == true) {
                multicastLock?.release()
            }
        }
        multicastLock = null
    }

    companion object {
        const val SERVICE_TYPE = "_oxsong._tcp."

        fun getLocalDeviceName(): String {
            val model = Build.MODEL.orEmpty().trim()
            val manuf = Build.MANUFACTURER.orEmpty().trim()
            return when {
                model.isBlank() -> "Android"
                manuf.isNotBlank() && !model.startsWith(manuf, ignoreCase = true) -> "$manuf $model"
                else -> model
            }
        }

        fun getLocalWifiIpAddress(): String? {
            return runCatching {
                val interfaces = NetworkInterface.getNetworkInterfaces() ?: return null
                var fallback: String? = null
                while (interfaces.hasMoreElements()) {
                    val nif = interfaces.nextElement()
                    if (!nif.isUp || nif.isLoopback) continue
                    val name = nif.name.lowercase()
                    val addrs = nif.inetAddresses
                    while (addrs.hasMoreElements()) {
                        val addr = addrs.nextElement()
                        if (addr !is Inet4Address || addr.isLoopbackAddress) continue
                        val ip = addr.hostAddress ?: continue
                        if (name.startsWith("wlan") || name.startsWith("ap") || name.startsWith("p2p")) {
                            return ip
                        }
                        if (fallback == null && !ip.startsWith("10.")) {
                            fallback = ip
                        } else if (fallback == null) {
                            fallback = ip
                        }
                    }
                }
                fallback
            }.getOrNull()
        }
    }
}
