package com.deckhouse.cardtable.network

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import java.net.ServerSocket
import java.net.Socket

data class DiscoveredWifiTable(
    val serviceName: String,
    val hostAddress: String,
    val port: Int
)

class WifiLocalLobbyManager(context: Context) {
    private val nsdManager = context.getSystemService(Context.NSD_SERVICE) as? NsdManager
    private val serviceType = "_deckhouse._tcp."
    private var serverSocket: ServerSocket? = null
    private var registrationListener: NsdManager.RegistrationListener? = null
    private var discoveryListener: NsdManager.DiscoveryListener? = null

    private val _discoveredTables = MutableStateFlow<List<DiscoveredWifiTable>>(emptyList())
    val discoveredTables: StateFlow<List<DiscoveredWifiTable>> = _discoveredTables

    suspend fun hostTable(roomCode: String): Int = withContext(Dispatchers.IO) {
        stopHosting()
        val socket = ServerSocket(0).also { serverSocket = it }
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

    suspend fun joinTable(host: String, port: Int): Socket = withContext(Dispatchers.IO) {
        Socket(host, port)
    }

    fun startDiscovery() {
        stopDiscovery()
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
    }
}
