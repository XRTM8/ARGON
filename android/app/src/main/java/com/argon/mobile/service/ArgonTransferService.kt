package com.argon.mobile.service

import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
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

    override fun onCreate() {
        super.onCreate()
        isServiceRunning = true
        acquireLocks()
        val notification = buildNotification("ARGON Active", "Running background transfers", null)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                EngineHolder.pauseAllDownloads()
                EngineHolder.toggleFlow(false)
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_PAUSE_ALL -> {
                EngineHolder.pauseAllDownloads()
            }
            ACTION_UPDATE -> {
                val title = intent.getStringExtra(EXTRA_TITLE) ?: "ARGON Active"
                val text = intent.getStringExtra(EXTRA_TEXT) ?: "Running background transfers"
                val progress = if (intent.hasExtra(EXTRA_PROGRESS)) {
                    intent.getIntExtra(EXTRA_PROGRESS, -1).takeIf { it in 0..100 }
                } else null
                val mgr = getSystemService(NotificationManager::class.java)
                mgr.notify(NOTIFICATION_ID, buildNotification(title, text, progress))
            }
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        isServiceRunning = false
        releaseLocks()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun acquireLocks() {
        val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
        wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "Argon::TransferWakeLock").apply {
            setReferenceCounted(false)
            acquire(2 * 60 * 60 * 1000L)
        }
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

    private fun releaseLocks() {
        runCatching { if (wakeLock?.isHeld == true) wakeLock?.release() }
        runCatching { if (wifiLock?.isHeld == true) wifiLock?.release() }
    }

    private fun buildNotification(title: String, text: String, progress: Int?): Notification {
        val openIntent = Intent(this, MainActivity::class.java)
        val pendingOpen = PendingIntent.getActivity(
            this,
            0,
            openIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val pauseIntent = Intent(this, ArgonTransferService::class.java).apply {
            action = ACTION_PAUSE_ALL
        }
        val pendingPause = PendingIntent.getService(
            this,
            1,
            pauseIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val stopIntent = Intent(this, ArgonTransferService::class.java).apply {
            action = ACTION_STOP
        }
        val pendingStop = PendingIntent.getService(
            this,
            2,
            stopIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val isAr = EngineHolder.uiState.value.lang == com.argon.mobile.ui.AppLang.AR
        val pauseLabel = if (isAr) "إيقاف الكل" else "Pause All"
        val stopLabel = if (isAr) "إيقاف" else "Stop"
        val builder = NotificationCompat.Builder(this, ArgonApp.CHANNEL_TRANSFERS)
            .setContentTitle(title)
            .setContentText(text)
            .setSmallIcon(R.drawable.ic_quick_tile)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(pendingOpen)
            .addAction(0, pauseLabel, pendingPause)
            .addAction(0, stopLabel, pendingStop)

        if (progress != null) {
            builder.setProgress(100, progress, false)
        }
        return builder.build()
    }

    companion object {
        private const val NOTIFICATION_ID = 4102
        private const val ACTION_STOP = "com.argon.mobile.ACTION_STOP"
        private const val ACTION_PAUSE_ALL = "com.argon.mobile.ACTION_PAUSE_ALL"
        private const val ACTION_UPDATE = "com.argon.mobile.ACTION_UPDATE"
        private const val EXTRA_TITLE = "title"
        private const val EXTRA_TEXT = "text"
        private const val EXTRA_PROGRESS = "progress"

        @Volatile
        private var isServiceRunning = false
        @Volatile
        private var lastNotifyAtMs = 0L

        fun startOrUpdate(context: Context, title: String, text: String, progress: Int?) {
            val now = System.currentTimeMillis()
            if (isServiceRunning && now - lastNotifyAtMs < 500L) {
                return
            }
            lastNotifyAtMs = now

            if (isServiceRunning) {
                runCatching {
                    val mgr = context.getSystemService(NotificationManager::class.java)
                    val openIntent = Intent(context, MainActivity::class.java)
                    val pendingOpen = PendingIntent.getActivity(
                        context, 0, openIntent,
                        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
                    )
                    val pauseIntent = Intent(context, ArgonTransferService::class.java).apply { action = ACTION_PAUSE_ALL }
                    val pendingPause = PendingIntent.getService(
                        context, 1, pauseIntent,
                        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
                    )
                    val stopIntent = Intent(context, ArgonTransferService::class.java).apply { action = ACTION_STOP }
                    val pendingStop = PendingIntent.getService(
                        context, 2, stopIntent,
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
                    mgr.notify(NOTIFICATION_ID, builder.build())
                }
                return
            }

            val intent = Intent(context, ArgonTransferService::class.java).apply {
                action = ACTION_UPDATE
                putExtra(EXTRA_TITLE, title)
                putExtra(EXTRA_TEXT, text)
                if (progress != null) putExtra(EXTRA_PROGRESS, progress)
            }
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.startForegroundService(intent)
                } else {
                    context.startService(intent)
                }
            }
        }

        fun stop(context: Context) {
            if (!isServiceRunning) return
            isServiceRunning = false
            runCatching {
                context.stopService(Intent(context, ArgonTransferService::class.java))
            }
        }
    }
}
