package com.deckhouse.cardtable.network

import android.content.Context
import android.content.Intent
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.provider.Settings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import java.net.Inet4Address
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket

enum class LocalNetMode(val label: String) {
    WIFI("Same Wi-Fi"),
    HOTSPOT("Phone Hotspot")
}

data class DiscoveredWifiTable(
    val serviceName: String,
    val hostAddress: String,
    val port: Int
)

enum class TableActionKind {
    SHUFFLE_HAND,
    ROTATE_HAND,
    DRAW_HIDDEN_CARD,
    DISCARD_PAIR,
    PLAY_CARD,
    PASS_TURN,
    CLAIM_MOVE,
    REVEAL_CARD
}

data class TablePrivacyPolicy(
    val showShuffleToRivals: Boolean = true,
    val hideDrawnCardFromOthers: Boolean = true,
    val revealDiscardedPairs: Boolean = true,
    val revealTakenCardToVictim: Boolean = true
)

data class MultiplayerTableAction(
    val kind: TableActionKind,
    val actorSeat: Int,
    val targetSeat: Int? = null,
    val summary: String = "",
    val sequence: Int = 0
)

class WifiLocalLobbyManager(context: Context) {
    companion object {
        const val DEFAULT_PORT = 48219
        const val COMMON_HOTSPOT_IP = "192.168.43.1"

        fun getLocalIpv4Addresses(): List<String> = runCatching {
            val interfaces = NetworkInterface.getNetworkInterfaces() ?: return@runCatching emptyList()
            val prioritized = mutableListOf<Pair<Int, String>>()
            while (interfaces.hasMoreElements()) {
                val iface = interfaces.nextElement()
                if (!iface.isUp || iface.isLoopback || iface.isVirtual) continue
                val name = iface.name.orEmpty().lowercase()
                val priority = when {
                    name.startsWith("ap") || name.startsWith("swlan") || name.startsWith("softap") -> 0
                    name.startsWith("rndis") || name.startsWith("bt-pan") -> 1
                    name.startsWith("wlan") -> 2
                    name.startsWith("eth") -> 3
                    else -> 4
                }
                val addrs = iface.inetAddresses
                while (addrs.hasMoreElements()) {
                    val addr = addrs.nextElement()
                    if (addr is Inet4Address && !addr.isLoopbackAddress && !addr.isLinkLocalAddress) {
                        val ip = addr.hostAddress ?: continue
                        prioritized.add(priority to ip)
                    }
                }
            }
            prioritized
                .sortedBy { it.first }
                .map { it.second }
                .distinct()
        }.getOrDefault(emptyList())

        fun openHotspotSettings(context: Context) {
            val tetherIntent = Intent("android.settings.TETHER_SETTINGS").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val started = runCatching {
                context.startActivity(tetherIntent)
            }.isSuccess
            if (!started) {
                runCatching {
                    context.startActivity(
                        Intent(Settings.ACTION_WIRELESS_SETTINGS).apply {
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                    )
                }
            }
        }
    }

    private val nsdManager = context.getSystemService(Context.NSD_SERVICE) as? NsdManager
    private val serviceType = "_deckhouse._tcp."
    private var serverSocket: ServerSocket? = null
    private var registrationListener: NsdManager.RegistrationListener? = null
    private var discoveryListener: NsdManager.DiscoveryListener? = null

    private val _discoveredTables = MutableStateFlow<List<DiscoveredWifiTable>>(emptyList())
    val discoveredTables: StateFlow<List<DiscoveredWifiTable>> = _discoveredTables

    @Volatile
    var activePort: Int? = null
        private set

    @Volatile
    var hostingRoomCode: String? = null
        private set

    suspend fun hostTable(roomCode: String, preferredPort: Int = DEFAULT_PORT): Int = withContext(Dispatchers.IO) {
        stopHosting()
        val socket = runCatching {
            ServerSocket().apply {
                reuseAddress = true
                bind(InetSocketAddress(preferredPort))
            }
        }.getOrElse {
            ServerSocket(0)
        }.also {
            serverSocket = it
            activePort = it.localPort
            hostingRoomCode = roomCode
        }

        val info = NsdServiceInfo().apply {
            serviceName = "Deckhouse-$roomCode"
            serviceType = this@WifiLocalLobbyManager.serviceType
            port = socket.localPort
        }
        val listener = object : NsdManager.RegistrationListener {
            override fun onRegistrationFailed(serviceInfo: NsdServiceInfo, errorCode: Int) = Unit
            override fun onUnregistrationFailed(serviceInfo: NsdServiceInfo, errorCode: Int) = Unit
            override fun onServiceRegistered(serviceInfo: NsdServiceInfo) = Unit
            override fun onServiceUnregistered(serviceInfo: NsdServiceInfo) = Unit
        }
        registrationListener = listener
        runCatching {
            nsdManager?.registerService(info, NsdManager.PROTOCOL_DNS_SD, listener)
        }
        socket.localPort
    }

    suspend fun joinTable(host: String, port: Int, timeoutMs: Int = 3500): Socket = withContext(Dispatchers.IO) {
        Socket().apply {
            connect(InetSocketAddress(host.trim(), port), timeoutMs)
        }
    }

    fun startDiscovery() {
        stopDiscovery()
        _discoveredTables.value = emptyList()
        val manager = nsdManager ?: return
        val listener = object : NsdManager.DiscoveryListener {
            override fun onDiscoveryStarted(regType: String) = Unit
            override fun onServiceFound(service: NsdServiceInfo) {
                @Suppress("DEPRECATION")
                runCatching {
                    manager.resolveService(service, object : NsdManager.ResolveListener {
                        override fun onResolveFailed(serviceInfo: NsdServiceInfo, errorCode: Int) = Unit
                        override fun onServiceResolved(resolved: NsdServiceInfo) {
                            @Suppress("DEPRECATION")
                            val host = resolved.host?.hostAddress ?: return
                            val entry = DiscoveredWifiTable(resolved.serviceName, host, resolved.port)
                            _discoveredTables.value = (_discoveredTables.value + entry).distinctBy { it.serviceName }
                        }
                    })
                }
            }

            override fun onServiceLost(service: NsdServiceInfo) {
                _discoveredTables.value = _discoveredTables.value.filterNot { it.serviceName == service.serviceName }
            }

            override fun onDiscoveryStopped(serviceType: String) = Unit
            override fun onStartDiscoveryFailed(serviceType: String, errorCode: Int) = Unit
            override fun onStopDiscoveryFailed(serviceType: String, errorCode: Int) = Unit
        }
        discoveryListener = listener
        runCatching {
            manager.discoverServices(serviceType, NsdManager.PROTOCOL_DNS_SD, listener)
        }
    }

    fun stopDiscovery() {
        discoveryListener?.let {
            runCatching { nsdManager?.stopServiceDiscovery(it) }
        }
        discoveryListener = null
    }

    fun stopHosting() {
        registrationListener?.let {
            runCatching { nsdManager?.unregisterService(it) }
        }
        registrationListener = null
        runCatching { serverSocket?.close() }
        serverSocket = null
        activePort = null
        hostingRoomCode = null
    }
}
