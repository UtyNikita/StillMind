package com.stillmind.app.worker

import android.content.Context
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import com.stillmind.app.data.prefs.SettingsStore
import com.stillmind.app.domain.ReminderSchedule
import java.time.ZonedDateTime
import java.util.concurrent.TimeUnit

class CoachCheckInScheduler(
    private val context: Context,
    private val settingsStore: SettingsStore,
) {
    suspend fun reschedule() {
        val settings = settingsStore.currentCoachCheckIn()
        val workManager = WorkManager.getInstance(context)
        if (!settings.enabled) {
            workManager.cancelUniqueWork(WORK_COACH_CHECKIN)
            return
        }
        val delay = ReminderSchedule.delayUntil(settings.hour, settings.minute, ZonedDateTime.now())
        val request = OneTimeWorkRequestBuilder<CoachCheckInWorker>()
            .setInitialDelay(delay.toMillis().coerceAtLeast(1_000L), TimeUnit.MILLISECONDS)
            .build()
        workManager.enqueueUniqueWork(
            WORK_COACH_CHECKIN,
            ExistingWorkPolicy.REPLACE,
            request,
        )
    }

    companion object {
        const val WORK_COACH_CHECKIN = "stillmind_coach_checkin"
    }
}
