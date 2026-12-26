package com.stillmind.app.service

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.stillmind.app.StillMindApp
import com.stillmind.app.domain.CapturedNotification
import com.stillmind.app.domain.DigestQueue
import com.stillmind.app.domain.NotificationExemptions
import com.stillmind.app.domain.NotificationSilenceLogic
import com.stillmind.app.util.InstalledApps
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.time.LocalDateTime

class StillMindNotificationListener : NotificationListenerService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        val app = application as? StillMindApp ?: return
        scope.launch {
            val filter = app.container.settingsStore.currentFilter()
            val quietHours = app.container.settingsStore.currentQuietHours()
            val now = LocalDateTime.now()
            val exempt = NotificationExemptions.isExempt(
                flags = sbn.notification.flags,
                category = sbn.notification.category,
            )
            val shouldSilence = NotificationSilenceLogic.shouldSilence(
                packageName = sbn.packageName,
                ownPackage = packageName,
                filter = filter,
                quietHours = quietHours,
                now = now,
                exempt = exempt,
            )
            if (!shouldSilence) return@launch
            if (sbn.packageName == packageName) return@launch

            val extras = sbn.notification.extras
            val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
            val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()
            val appLabel = InstalledApps.labelFor(this@StillMindNotificationListener, sbn.packageName)
            app.container.repository.insertCaptured(
                CapturedNotification(
                    packageName = sbn.packageName,
                    appLabel = appLabel,
                    title = title,
                    text = text,
                    postedAt = sbn.postTime,
                ),
            )
            val digestSettings = app.container.settingsStore.currentDigest()
            if (DigestQueue.shouldEnqueue(digestSettings.enabled, sbn.packageName, packageName)) {
                app.container.repository.enqueueDigestItem(
                    DigestQueue.fromCaptured(
                        packageName = sbn.packageName,
                        appLabel = appLabel,
                        title = title,
                        text = text,
                        postedAt = sbn.postTime,
                    ),
                    ownPackage = packageName,
                )
            }
            cancelNotification(sbn.key)
        }
    }
}
