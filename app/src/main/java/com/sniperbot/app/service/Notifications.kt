package com.sniperbot.app.service

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import com.sniperbot.app.R
import com.sniperbot.app.ui.MainActivity

object Notifications {
    const val STATUS_ID = 1
    private const val ALERT_ID = 2
    private const val STATUS = "status"
    private const val ALERT = "alert"

    fun createChannels(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(STATUS, "বটের অবস্থা", NotificationManager.IMPORTANCE_LOW),
        )
        manager.createNotificationChannel(
            NotificationChannel(ALERT, "সতর্কতা", NotificationManager.IMPORTANCE_HIGH),
        )
    }

    private fun openApp(context: Context): PendingIntent = PendingIntent.getActivity(
        context, 0, Intent(context, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE,
    )

    fun status(context: Context, text: String): Notification {
        val kill = PendingIntent.getService(
            context, 1, BotService.intent(context, BotService.ACTION_KILL), PendingIntent.FLAG_IMMUTABLE,
        )
        return NotificationCompat.Builder(context, STATUS)
            .setSmallIcon(R.drawable.ic_target)
            .setContentTitle("Sniper Bot চালু (Paper)")
            .setContentText(text)
            .setContentIntent(openApp(context))
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .addAction(0, "KILL", kill)
            .build()
    }

    fun update(context: Context, text: String) {
        context.getSystemService(NotificationManager::class.java).notify(STATUS_ID, status(context, text))
    }

    @SuppressLint("MissingPermission")
    fun alert(context: Context, title: String, text: String) {
        val notification = NotificationCompat.Builder(context, ALERT)
            .setSmallIcon(R.drawable.ic_target)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(openApp(context))
            .setAutoCancel(true)
            .build()
        context.getSystemService(NotificationManager::class.java).notify(ALERT_ID, notification)
    }
}
