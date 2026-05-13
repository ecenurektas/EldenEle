package com.example.eldenele

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat

class EldenEleService : Service() {
    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()

        // Silinemeyen Bildirim
        val notification = NotificationCompat.Builder(this, "eldenele_bg_channel")
            .setContentTitle("Elden Ele Aktif")
            .setContentText("Arka planda çalışıyor.")
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setOngoing(true)
            .build()

        startForeground(1, notification)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                "eldenele_bg_channel",
                "Elden Ele Arka Plan Servisi",
                NotificationManager.IMPORTANCE_LOW
            )
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }
}