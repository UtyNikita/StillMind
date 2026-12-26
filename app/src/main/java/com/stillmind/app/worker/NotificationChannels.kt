package com.stillmind.app.worker

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.stillmind.app.MainActivity
import com.stillmind.app.R
import com.stillmind.app.util.AppLocale
import com.stillmind.app.util.PermissionStatus

object NotificationChannels {
    const val REMINDERS = "stillmind_reminders"
    const val DIGEST = "stillmind_digest"
    const val DIGEST_NOTIFICATION_ID = 2001

    fun ensure(context: Context) {
        val localized = AppLocale.wrap(context)
        val manager = localized.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val reminders = NotificationChannel(
            REMINDERS,
            localized.getString(R.string.channel_reminders),
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = localized.getString(R.string.channel_reminders_desc)
        }
        val digest = NotificationChannel(
            DIGEST,
            localized.getString(R.string.channel_digest),
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = localized.getString(R.string.channel_digest_desc)
        }
        manager.createNotificationChannel(reminders)
        manager.createNotificationChannel(digest)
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

    fun showDigest(context: Context, title: String, body: String) {
        if (!PermissionStatus.hasPostNotifications(context)) return
        ensure(context)
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(MainActivity.EXTRA_OPEN_NOTIFICATIONS, true)
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            DIGEST_NOTIFICATION_ID,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(context, DIGEST)
            .setSmallIcon(android.R.drawable.ic_popup_reminder)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()
        NotificationManagerCompat.from(context).notify(DIGEST_NOTIFICATION_ID, notification)
    }
}
