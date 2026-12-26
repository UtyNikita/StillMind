package com.stillmind.app.worker

import android.content.Context
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import com.stillmind.app.data.prefs.SettingsStore
import com.stillmind.app.domain.DigestSchedule
import java.time.ZonedDateTime
import java.util.concurrent.TimeUnit

class DigestScheduler(
    private val context: Context,
    private val settingsStore: SettingsStore,
) {
    suspend fun reschedule() {
        val workManager = WorkManager.getInstance(context)
        workManager.cancelUniqueWork(LEGACY_WORK_DIGEST)
        val settings = settingsStore.currentDigest()
        if (!settings.enabled) {
            workManager.cancelUniqueWork(WORK_DIGEST)
            return
        }
        val delay = DigestSchedule.delayUntil(settings.hour, settings.minute, ZonedDateTime.now())
        val request = OneTimeWorkRequestBuilder<DigestWorker>()
            .setInitialDelay(delay.toMillis().coerceAtLeast(1_000L), TimeUnit.MILLISECONDS)
            .build()
        workManager.enqueueUniqueWork(
            WORK_DIGEST,
            ExistingWorkPolicy.REPLACE,
            request,
        )
    }

    fun cancel() {
        WorkManager.getInstance(context).cancelUniqueWork(WORK_DIGEST)
    }

    companion object {
        const val WORK_DIGEST = "stillmind_notification_digest"
        const val LEGACY_WORK_DIGEST = "stillmind_digest"
    }
}
