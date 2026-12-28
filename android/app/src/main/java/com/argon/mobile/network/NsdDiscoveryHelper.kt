package com.argon.mobile.network

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.net.wifi.WifiManager
import android.os.Build
import android.util.Log
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.net.Inet4Address

class NsdDiscoveryHelper(
    context: Context,
    private val deviceName: String,
    private val onPeerDiscovered: (String) -> Unit,
) {
    private val appContext = context.applicationContext
    private val nsdManager = appContext.getSystemService(Context.NSD_SERVICE) as NsdManager
    private val wifiManager = appContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
    private var multicastLock: WifiManager.MulticastLock? = null

    private var registrationListener: NsdManager.RegistrationListener? = null
    private var discoveryListener: NsdManager.DiscoveryListener? = null
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val resolveQueue = Channel<NsdServiceInfo>(Channel.UNLIMITED)
    @Volatile
    private var active = false

    init {
        scope.launch {
            for (service in resolveQueue) {
                if (!active) continue
                resolvePeerSequential(service)
            }
        }
    }

    fun start(port: Int = FLOW_PORT) {
        if (active) return
        active = true
        acquireMulticastLock()
        registerService(port)
        discoverServices()
    }

    fun stop() {
        if (!active) return
        active = false
        registrationListener?.let {
            runCatching { nsdManager.unregisterService(it) }
        }
        registrationListener = null

        discoveryListener?.let {
            runCatching { nsdManager.stopServiceDiscovery(it) }
        }
        discoveryListener = null
        releaseMulticastLock()
    }

    private fun acquireMulticastLock() {
        runCatching {
            multicastLock = wifiManager.createMulticastLock("Argon::FlowMulticast").apply {
                setReferenceCounted(false)
                acquire()
            }
        }
    }

    private fun releaseMulticastLock() {
        runCatching {
            if (multicastLock?.isHeld == true) multicastLock?.release()
        }
        multicastLock = null
    }

    private fun registerService(port: Int) {
        val info = NsdServiceInfo().apply {
            serviceName = "ARGON-$deviceName"
            serviceType = SERVICE_TYPE
            setPort(port)
        }
        val listener = object : NsdManager.RegistrationListener {
            override fun onServiceRegistered(serviceInfo: NsdServiceInfo) {
                Log.d(TAG, "NSD registered: ${serviceInfo.serviceName}")
            }

            override fun onRegistrationFailed(serviceInfo: NsdServiceInfo, errorCode: Int) {
                Log.w(TAG, "NSD registration failed: $errorCode")
            }

            override fun onServiceUnregistered(serviceInfo: NsdServiceInfo) {}
            override fun onUnregistrationFailed(serviceInfo: NsdServiceInfo, errorCode: Int) {}
        }
        registrationListener = listener
        runCatching {
            nsdManager.registerService(info, NsdManager.PROTOCOL_DNS_SD, listener)
        }
    }

    private fun discoverServices() {
        val listener = object : NsdManager.DiscoveryListener {
            override fun onDiscoveryStarted(regType: String) {}
            override fun onServiceFound(service: NsdServiceInfo) {
                if (service.serviceType != SERVICE_TYPE) return
                if (service.serviceName == "ARGON-$deviceName") return
                resolvePeer(service)
            }

            override fun onServiceLost(service: NsdServiceInfo) {
                Log.d(TAG, "NSD peer lost: ${service.serviceName}")
            }
            override fun onDiscoveryStopped(serviceType: String) {}
            override fun onStartDiscoveryFailed(serviceType: String, errorCode: Int) {
                Log.w(TAG, "NSD start discovery failed: $errorCode")
            }
            override fun onStopDiscoveryFailed(serviceType: String, errorCode: Int) {}
        }
        discoveryListener = listener
        runCatching {
            nsdManager.discoverServices(SERVICE_TYPE, NsdManager.PROTOCOL_DNS_SD, listener)
        }
    }

    private fun resolvePeer(service: NsdServiceInfo) {
        resolveQueue.trySend(service)
    }

    @Suppress("DEPRECATION")
    private suspend fun resolvePeerSequential(service: NsdServiceInfo) {
        val done = CompletableDeferred<Unit>()
        runCatching {
            nsdManager.resolveService(service, object : NsdManager.ResolveListener {
                override fun onResolveFailed(serviceInfo: NsdServiceInfo, errorCode: Int) {
                    Log.d(TAG, "NSD resolve failed (${serviceInfo.serviceName}): $errorCode")
                    done.complete(Unit)
                }

                override fun onServiceResolved(serviceInfo: NsdServiceInfo) {
                    try {
                        val host = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                            serviceInfo.hostAddresses.firstOrNull { it is Inet4Address }?.hostAddress
                                ?: serviceInfo.hostAddresses.firstOrNull()?.hostAddress
                        } else {
                            serviceInfo.host?.hostAddress
                        }
                        val port = serviceInfo.port
                        if (active && host != null && port > 0) {
                            onPeerDiscovered("$host:$port")
                        }
                    } finally {
                        done.complete(Unit)
                    }
                }
            })
        }.onFailure {
            done.complete(Unit)
        }
        withTimeoutOrNull(4_000L) { done.await() }
    }

    companion object {
        private const val TAG = "ArgonNsd"
        private const val SERVICE_TYPE = "_argon-flow._tcp."
        private const val FLOW_PORT = 54127
    }
}
