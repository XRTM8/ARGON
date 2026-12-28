package com.argon.mobile.service

import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.wifi.WifiManager
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import com.argon.mobile.ArgonApp
import com.argon.mobile.EngineHolder
import com.argon.mobile.MainActivity
import com.argon.mobile.R

class ArgonTransferService : Service() {
    private var wakeLock: PowerManager.WakeLock? = null
    private var wifiLock: WifiManager.WifiLock? = null
    private var connectivityManager: ConnectivityManager? = null
    private var networkCallback: ConnectivityManager.NetworkCallback? = null
    @Volatile
    private var networkWasLost = false

    override fun onCreate() {
        super.onCreate()
        isServiceRunning = true
        val notification = createNotification(this, "ARGON Active", "Running background transfers", null)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
        registerNetworkCallback()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                releaseLocks()
                EngineHolder.pauseAllDownloads()
                EngineHolder.toggleFlow(false)
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_PAUSE_ALL -> {
                EngineHolder.pauseAllDownloads()
            }
            ACTION_UPDATE -> {
                val activeTransfer = intent.getBooleanExtra(EXTRA_ACTIVE_TRANSFER, false)
                if (activeTransfer) acquireLocks() else releaseLocks()
                val title = intent.getStringExtra(EXTRA_TITLE) ?: "ARGON Active"
                val text = intent.getStringExtra(EXTRA_TEXT) ?: "Running background transfers"
                val progress = if (intent.hasExtra(EXTRA_PROGRESS)) {
                    intent.getIntExtra(EXTRA_PROGRESS, -1).takeIf { it in 0..100 }
                } else null
                val mgr = getSystemService(NotificationManager::class.java)
                mgr.notify(NOTIFICATION_ID, createNotification(this, title, text, progress))
            }
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        isServiceRunning = false
        lastActiveTransfer = false
        unregisterNetworkCallback()
        releaseLocks()
        super.onDestroy()
    }

    override fun onTimeout(startId: Int, fgsType: Int) {
        android.util.Log.w(
            "ArgonTransferService",
            "Foreground service timeout reached (type=$fgsType); pausing downloads and stopping cleanly"
        )
        unregisterNetworkCallback()
        releaseLocks()
        runCatching { EngineHolder.pauseAllDownloads() }
        isServiceRunning = false
        lastActiveTransfer = false
        stopSelf(startId)
    }

    private fun registerNetworkCallback() {
        runCatching {
            val cm = getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return
            connectivityManager = cm
            val callback = object : ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: Network) {
                    if (networkWasLost) {
                        networkWasLost = false
                        android.util.Log.i("ArgonTransferService", "Network restored; notifying transfer engine")
                        runCatching { EngineHolder.onNetworkRestored() }
                        val hasActive = EngineHolder.uiState.value.downloads.any {
                            it.status.equals("Downloading", ignoreCase = true)
                        }
                        if (!hasActive) {
                            val isAr = EngineHolder.uiState.value.lang == com.argon.mobile.ui.AppLang.AR
                            runCatching {
                                val mgr = getSystemService(NotificationManager::class.java)
                                mgr.notify(
                                    NOTIFICATION_ID,
                                    createNotification(
                                        this@ArgonTransferService,
                                        if (isAr) "ARGON نشط" else "ARGON Active",
                                        if (isAr) "عاد الاتصال بالشبكة" else "Network restored",
                                        null
                                    )
                                )
                            }
                        }
                    }
                }

                override fun onLost(network: Network) {
                    networkWasLost = true
                    android.util.Log.w("ArgonTransferService", "Network lost during background transfer")
                }
            }
            val request = NetworkRequest.Builder()
                .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                .build()
            cm.registerNetworkCallback(request, callback)
            networkCallback = callback
        }
    }

    private fun unregisterNetworkCallback() {
        val cb = networkCallback ?: return
        runCatching { connectivityManager?.unregisterNetworkCallback(cb) }
        networkCallback = null
        connectivityManager = null
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun acquireLocks() {
        if (wakeLock?.isHeld != true) {
            val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
            wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "Argon::TransferWakeLock").apply {
                setReferenceCounted(false)
                acquire(2 * 60 * 60 * 1000L)
            }
        }
        if (wifiLock?.isHeld != true) {
            val wm = applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
            val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                WifiManager.WIFI_MODE_FULL_LOW_LATENCY
            } else {
                @Suppress("DEPRECATION")
                WifiManager.WIFI_MODE_FULL_HIGH_PERF
            }
            wifiLock = wm.createWifiLock(mode, "Argon::TransferWifiLock").apply {
                setReferenceCounted(false)
                acquire()
            }
        }
    }

    private fun releaseLocks() {
        runCatching { if (wakeLock?.isHeld == true) wakeLock?.release() }
        runCatching { if (wifiLock?.isHeld == true) wifiLock?.release() }
    }

    companion object {
        private const val NOTIFICATION_ID = 4102
        private const val ACTION_STOP = "com.argon.mobile.ACTION_STOP"
        private const val ACTION_PAUSE_ALL = "com.argon.mobile.ACTION_PAUSE_ALL"
        private const val ACTION_UPDATE = "com.argon.mobile.ACTION_UPDATE"
        private const val EXTRA_TITLE = "title"
        private const val EXTRA_TEXT = "text"
        private const val EXTRA_PROGRESS = "progress"
        private const val EXTRA_ACTIVE_TRANSFER = "active_transfer"

        @Volatile
        private var isServiceRunning = false
        @Volatile
        private var lastActiveTransfer = false
        @Volatile
        private var lastNotifyAtMs = 0L

        private fun createNotification(
            context: Context,
            title: String,
            text: String,
            progress: Int?
        ): Notification {
            val openIntent = Intent(context, MainActivity::class.java)
            val pendingOpen = PendingIntent.getActivity(
                context,
                0,
                openIntent,
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )

            val pauseIntent = Intent(context, ArgonTransferService::class.java).apply {
                action = ACTION_PAUSE_ALL
            }
            val pendingPause = PendingIntent.getService(
                context,
                1,
                pauseIntent,
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )

            val stopIntent = Intent(context, ArgonTransferService::class.java).apply {
                action = ACTION_STOP
            }
            val pendingStop = PendingIntent.getService(
                context,
                2,
                stopIntent,
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )

            val isAr = EngineHolder.uiState.value.lang == com.argon.mobile.ui.AppLang.AR
            val builder = NotificationCompat.Builder(context, ArgonApp.CHANNEL_TRANSFERS)
                .setContentTitle(title)
                .setContentText(text)
                .setSmallIcon(R.drawable.ic_quick_tile)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setContentIntent(pendingOpen)
                .addAction(0, if (isAr) "إيقاف الكل" else "Pause All", pendingPause)
                .addAction(0, if (isAr) "إيقاف" else "Stop", pendingStop)

            if (progress != null) {
                builder.setProgress(100, progress, false)
            }
            return builder.build()
        }

        fun startOrUpdate(
            context: Context,
            title: String,
            text: String,
            progress: Int?,
            activeTransfer: Boolean = false
        ) {
            val now = System.currentTimeMillis()
            val lockStateChanged = activeTransfer != lastActiveTransfer
            if (isServiceRunning && !lockStateChanged && now - lastNotifyAtMs < 500L) {
                return
            }
            lastNotifyAtMs = now
            lastActiveTransfer = activeTransfer

            if (isServiceRunning && !lockStateChanged) {
                runCatching {
                    val mgr = context.getSystemService(NotificationManager::class.java)
                    mgr.notify(NOTIFICATION_ID, createNotification(context, title, text, progress))
                }
                return
            }

            val intent = Intent(context, ArgonTransferService::class.java).apply {
                action = ACTION_UPDATE
                putExtra(EXTRA_TITLE, title)
                putExtra(EXTRA_TEXT, text)
                putExtra(EXTRA_ACTIVE_TRANSFER, activeTransfer)
                if (progress != null) putExtra(EXTRA_PROGRESS, progress)
            }
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.startForegroundService(intent)
                } else {
                    context.startService(intent)
                }
            } catch (e: Exception) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                    e is android.app.ForegroundServiceStartNotAllowedException
                ) {
                    android.util.Log.w("ArgonTransferService", "Foreground service start blocked in background; posting notification fallback")
                    runCatching {
                        val mgr = context.getSystemService(NotificationManager::class.java)
                        mgr.notify(NOTIFICATION_ID, createNotification(context, title, text, progress))
                    }
                }
            }
        }

        fun stop(context: Context) {
            if (!isServiceRunning) return
            isServiceRunning = false
            lastActiveTransfer = false
            runCatching {
                context.stopService(Intent(context, ArgonTransferService::class.java))
            }
        }
    }
}
