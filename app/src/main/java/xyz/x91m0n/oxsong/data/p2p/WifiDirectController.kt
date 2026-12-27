package xyz.x91m0n.oxsong.data.p2p

import android.Manifest
import android.annotation.SuppressLint
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.net.wifi.WpsInfo
import android.net.wifi.p2p.WifiP2pConfig
import android.net.wifi.p2p.WifiP2pDevice
import android.net.wifi.p2p.WifiP2pInfo
import android.net.wifi.p2p.WifiP2pManager
import android.os.Build
import android.os.Looper
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class WifiDirectPeerUi(
    val deviceName: String,
    val deviceAddress: String,
    val isConnected: Boolean
)

data class WifiDirectState(
    val isSupported: Boolean = false,
    val isEnabled: Boolean = false,
    val isDiscovering: Boolean = false,
    val peers: List<WifiDirectPeerUi> = emptyList(),
    val isConnected: Boolean = false,
    val isGroupOwner: Boolean = false,
    val groupOwnerIp: String? = null,
    val statusText: String = "Wi-Fi Direct не запущен"
)

/**
 * Safe wrapper around Android WifiP2pManager enabling routerless Wi-Fi Direct groups
 * and peer discovery on API 29-35 (handles missing permissions or hardware gracefully).
 */
class WifiDirectController(private val context: Context) {
    private val manager: WifiP2pManager? =
        context.getSystemService(Context.WIFI_P2P_SERVICE) as? WifiP2pManager
    private var channel: WifiP2pManager.Channel? = null
    private var receiverRegistered = false

    private val _state = MutableStateFlow(WifiDirectState(isSupported = manager != null))
    val state: StateFlow<WifiDirectState> = _state.asStateFlow()

    private val receiver = object : BroadcastReceiver() {
        @Suppress("DEPRECATION")
        override fun onReceive(ctx: Context?, intent: Intent?) {
            when (intent?.action) {
                WifiP2pManager.WIFI_P2P_STATE_CHANGED_ACTION -> {
                    val enabled = intent.getIntExtra(WifiP2pManager.EXTRA_WIFI_STATE, -1) ==
                        WifiP2pManager.WIFI_P2P_STATE_ENABLED
                    _state.update {
                        it.copy(
                            isEnabled = enabled,
                            statusText = if (enabled) "Wi-Fi Direct готов" else "Включите Wi-Fi на устройстве"
                        )
                    }
                }
                WifiP2pManager.WIFI_P2P_PEERS_CHANGED_ACTION -> requestPeers()
                WifiP2pManager.WIFI_P2P_CONNECTION_CHANGED_ACTION -> requestConnectionInfo()
                WifiP2pManager.WIFI_P2P_DISCOVERY_CHANGED_ACTION -> {
                    val dState = intent.getIntExtra(WifiP2pManager.EXTRA_DISCOVERY_STATE, -1)
                    _state.update {
                        it.copy(isDiscovering = dState == WifiP2pManager.WIFI_P2P_DISCOVERY_STARTED)
                    }
                }
            }
        }
    }

    fun hasRequiredPermissions(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.NEARBY_WIFI_DEVICES) ==
                PackageManager.PERMISSION_GRANTED
        } else {
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
                PackageManager.PERMISSION_GRANTED
        }
    }

    private fun ensureInitialized(): Boolean {
        val mgr = manager ?: return false
        if (channel == null) {
            channel = runCatching { mgr.initialize(context, Looper.getMainLooper(), null) }.getOrNull()
        }
        if (!receiverRegistered) {
            val filter = IntentFilter().apply {
                addAction(WifiP2pManager.WIFI_P2P_STATE_CHANGED_ACTION)
                addAction(WifiP2pManager.WIFI_P2P_PEERS_CHANGED_ACTION)
                addAction(WifiP2pManager.WIFI_P2P_CONNECTION_CHANGED_ACTION)
                addAction(WifiP2pManager.WIFI_P2P_DISCOVERY_CHANGED_ACTION)
            }
            runCatching {
                ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
                receiverRegistered = true
            }
        }
        return channel != null
    }

    @SuppressLint("MissingPermission")
    fun startDiscovery() {
        if (!hasRequiredPermissions()) {
            _state.update { it.copy(statusText = "Нужно разрешение «Устройства поблизости»") }
            return
        }
        if (!ensureInitialized()) return
        val mgr = manager ?: return
        val ch = channel ?: return
        runCatching {
            mgr.discoverPeers(ch, object : WifiP2pManager.ActionListener {
                override fun onSuccess() {
                    _state.update { it.copy(isDiscovering = true, statusText = "Поиск телефонов рядом…") }
                }

                override fun onFailure(reason: Int) {
                    _state.update {
                        it.copy(isDiscovering = false, statusText = "Поиск Wi-Fi Direct не удался (код $reason)")
                    }
                }
            })
        }
    }

    fun stopDiscovery() {
        val mgr = manager ?: return
        val ch = channel ?: return
        runCatching { mgr.stopPeerDiscovery(ch, null) }
        _state.update { it.copy(isDiscovering = false) }
    }

    @SuppressLint("MissingPermission")
    fun createGroup() {
        if (!hasRequiredPermissions()) {
            _state.update { it.copy(statusText = "Нужно разрешение «Устройства поблизости»") }
            return
        }
        if (!ensureInitialized()) return
        val mgr = manager ?: return
        val ch = channel ?: return
        runCatching {
            mgr.createGroup(ch, object : WifiP2pManager.ActionListener {
                override fun onSuccess() {
                    _state.update { it.copy(statusText = "Группа Wi-Fi Direct создана") }
                    requestConnectionInfo()
                }

                override fun onFailure(reason: Int) {
                    _state.update { it.copy(statusText = "Не удалось создать группу (код $reason)") }
                }
            })
        }
    }

    @SuppressLint("MissingPermission")
    fun connect(deviceAddress: String) {
        if (!hasRequiredPermissions()) {
            _state.update { it.copy(statusText = "Нужно разрешение «Устройства поблизости»") }
            return
        }
        if (!ensureInitialized()) return
        val mgr = manager ?: return
        val ch = channel ?: return
        val config = WifiP2pConfig().apply {
            this.deviceAddress = deviceAddress
            wps.setup = WpsInfo.PBC
        }
        runCatching {
            mgr.connect(ch, config, object : WifiP2pManager.ActionListener {
                override fun onSuccess() {
                    _state.update { it.copy(statusText = "Подключение к устройству…") }
                }

                override fun onFailure(reason: Int) {
                    _state.update { it.copy(statusText = "Ошибка подключения (код $reason)") }
                }
            })
        }
    }

    fun disconnect() {
        val mgr = manager ?: return
        val ch = channel ?: return
        runCatching { mgr.removeGroup(ch, null) }
        _state.update {
            it.copy(
                isConnected = false,
                isGroupOwner = false,
                groupOwnerIp = null,
                statusText = "Отключено"
            )
        }
    }

    fun release() {
        if (receiverRegistered) {
            runCatching { context.unregisterReceiver(receiver) }
            receiverRegistered = false
        }
    }

    @SuppressLint("MissingPermission")
    private fun requestPeers() {
        if (!hasRequiredPermissions()) return
        val mgr = manager ?: return
        val ch = channel ?: return
        runCatching {
            mgr.requestPeers(ch) { list ->
                val uiList = list.deviceList.map { d ->
                    WifiDirectPeerUi(
                        deviceName = d.deviceName.ifBlank { d.deviceAddress },
                        deviceAddress = d.deviceAddress,
                        isConnected = d.status == WifiP2pDevice.CONNECTED
                    )
                }
                _state.update { it.copy(peers = uiList) }
            }
        }
    }

    private fun requestConnectionInfo() {
        val mgr = manager ?: return
        val ch = channel ?: return
        runCatching {
            mgr.requestConnectionInfo(ch) { info: WifiP2pInfo? ->
                if (info != null && info.groupFormed) {
                    val ownerIp = info.groupOwnerAddress?.hostAddress
                    _state.update {
                        it.copy(
                            isConnected = true,
                            isGroupOwner = info.isGroupOwner,
                            groupOwnerIp = ownerIp,
                            statusText = if (info.isGroupOwner) {
                                "Вы хост Wi-Fi Direct (${ownerIp ?: "—"})"
                            } else {
                                "Подключено к хосту ${ownerIp ?: "—"}"
                            }
                        )
                    }
                } else {
                    _state.update {
                        it.copy(isConnected = false, isGroupOwner = false, groupOwnerIp = null)
                    }
                }
            }
        }
    }

    companion object {
        fun requiredPermissions(): Array<String> {
            return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                arrayOf(Manifest.permission.NEARBY_WIFI_DEVICES)
            } else {
                arrayOf(Manifest.permission.ACCESS_FINE_LOCATION)
            }
        }
    }
}
