package com.argon.mobile

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build

class ArgonApp : Application() {
    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        EngineHolder.init(this)
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_TRANSFERS,
                "ARGON Transfers & Downloads",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Active downloads and local argon-flow/2 transfers"
            }
            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(channel)
        }
    }

    companion object {
        const val CHANNEL_TRANSFERS = "argon_transfers"
    }
}
