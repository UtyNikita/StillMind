package com.stillmind.app.worker

import android.content.Context
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import com.stillmind.app.domain.LeisurePlanRepository
import com.stillmind.app.domain.LeisurePlanSchedule
import java.time.ZonedDateTime
import java.util.concurrent.TimeUnit

class WeeklyPlanScheduler(
    private val context: Context,
    private val leisurePlanRepository: LeisurePlanRepository,
) {
    fun reschedule() {
        val workManager = WorkManager.getInstance(context)
        val settings = leisurePlanRepository.snapshot().reminder
        if (!settings.enabled) {
            workManager.cancelUniqueWork(WORK_WEEKLY_PLAN)
            return
        }
        val delay = LeisurePlanSchedule.delayUntil(
            dayOfWeek = settings.dayOfWeek,
            hour = settings.hour,
            minute = settings.minute,
            now = ZonedDateTime.now(),
        )
        val request = OneTimeWorkRequestBuilder<WeeklyPlanWorker>()
            .setInitialDelay(delay.toMillis().coerceAtLeast(1_000L), TimeUnit.MILLISECONDS)
            .build()
        workManager.enqueueUniqueWork(
            WORK_WEEKLY_PLAN,
            ExistingWorkPolicy.REPLACE,
            request,
        )
    }

    fun cancel() {
        WorkManager.getInstance(context).cancelUniqueWork(WORK_WEEKLY_PLAN)
    }

    companion object {
        const val WORK_WEEKLY_PLAN = "stillmind_weekly_leisure_plan"
    }
}
