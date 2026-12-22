package com.stillmind.app.worker

import android.content.Context
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.stillmind.app.data.prefs.SettingsStore
import com.stillmind.app.domain.ReminderSchedule
import java.time.ZonedDateTime
import java.util.concurrent.TimeUnit

class ReminderScheduler(
    private val context: Context,
    private val settingsStore: SettingsStore,
) {
    suspend fun rescheduleAll() {
        val settings = settingsStore.currentReminders()
        if (!settings.enabled) {
            cancelAll()
            return
        }
        enqueue(WORK_MORNING, ReminderWorker.TYPE_MORNING, settings.morningHour, settings.morningMinute)
        enqueue(WORK_EVENING, ReminderWorker.TYPE_EVENING, settings.eveningHour, settings.eveningMinute)
        enqueue(WORK_DIGEST, ReminderWorker.TYPE_DIGEST, settings.digestHour, settings.digestMinute)
    }

    fun cancelAll() {
        val workManager = WorkManager.getInstance(context)
        workManager.cancelUniqueWork(WORK_MORNING)
        workManager.cancelUniqueWork(WORK_EVENING)
        workManager.cancelUniqueWork(WORK_DIGEST)
    }

    private fun enqueue(uniqueName: String, type: String, hour: Int, minute: Int) {
        val delay = ReminderSchedule.delayUntil(hour, minute, ZonedDateTime.now())
        val request = OneTimeWorkRequestBuilder<ReminderWorker>()
            .setInitialDelay(delay.toMillis().coerceAtLeast(1_000L), TimeUnit.MILLISECONDS)
            .setInputData(workDataOf(ReminderWorker.KEY_TYPE to type))
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(
            uniqueName,
            ExistingWorkPolicy.REPLACE,
            request,
        )
    }

    companion object {
        const val WORK_MORNING = "stillmind_morning"
        const val WORK_EVENING = "stillmind_evening"
        const val WORK_DIGEST = "stillmind_digest"
    }
}
