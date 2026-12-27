package com.stillmind.app.worker

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.stillmind.app.R
import com.stillmind.app.StillMindApp
import com.stillmind.app.util.AppLocale

class WeeklyPlanWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val localized = AppLocale.wrap(applicationContext)
        NotificationChannels.showPlanReminder(
            context = localized,
            title = localized.getString(R.string.notify_weekly_plan_title),
            body = localized.getString(R.string.notify_weekly_plan_body),
        )
        val app = applicationContext as? StillMindApp
        app?.container?.weeklyPlanScheduler?.reschedule()
        return Result.success()
    }
}
