package com.stillmind.app.worker

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.stillmind.app.R
import com.stillmind.app.util.AppLocale
import com.stillmind.app.util.PermissionStatus

object NotificationChannels {
    const val REMINDERS = "stillmind_reminders"

    fun ensure(context: Context) {
        val localized = AppLocale.wrap(context)
        val manager = localized.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channel = NotificationChannel(
            REMINDERS,
            localized.getString(R.string.channel_reminders),
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = localized.getString(R.string.channel_reminders_desc)
        }
        manager.createNotificationChannel(channel)
    }

    fun show(context: Context, id: Int, title: String, body: String) {
        if (!PermissionStatus.hasPostNotifications(context)) return
        ensure(context)
        val notification = NotificationCompat.Builder(context, REMINDERS)
            .setSmallIcon(android.R.drawable.ic_popup_reminder)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()
        NotificationManagerCompat.from(context).notify(id, notification)
    }
}
