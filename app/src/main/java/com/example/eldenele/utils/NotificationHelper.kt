package com.example.eldenele.utils

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import androidx.core.app.NotificationCompat

fun sendSystemNotification(context: Context, senderName: String, messageContent: String) {
    val manager = context.getSystemService(NotificationManager::class.java)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        val channel = NotificationChannel(
            "msg_channel",
            "Mesaj Bildirimleri",
            NotificationManager.IMPORTANCE_HIGH
        )
        manager.createNotificationChannel(channel)
    }
    val notification = NotificationCompat.Builder(context, "msg_channel")
        .setContentTitle("Yeni Mesaj: $senderName")
        .setContentText(messageContent)
        .setSmallIcon(android.R.drawable.ic_dialog_email)
        .setAutoCancel(true)
        .build()
    manager.notify(System.currentTimeMillis().toInt(), notification)
}