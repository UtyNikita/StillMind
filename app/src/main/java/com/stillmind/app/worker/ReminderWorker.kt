package com.stillmind.app.worker

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.stillmind.app.R
import com.stillmind.app.StillMindApp
import com.stillmind.app.util.AppLocale

class ReminderWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val type = inputData.getString(KEY_TYPE).orEmpty()
        val localized = AppLocale.wrap(applicationContext)
        val (id, title, body) = when (type) {
            TYPE_MORNING -> Triple(
                1001,
                localized.getString(R.string.notify_morning_title),
                localized.getString(R.string.notify_morning_body),
            )
            TYPE_EVENING -> Triple(
                1002,
                localized.getString(R.string.notify_evening_title),
                localized.getString(R.string.notify_evening_body),
            )
            TYPE_DIGEST -> Triple(
                1003,
                localized.getString(R.string.notify_digest_title),
                localized.getString(R.string.notify_digest_body),
            )
            else -> return Result.success()
        }
        NotificationChannels.show(localized, id, title, body)
        val app = applicationContext as? StillMindApp
        app?.container?.reminderScheduler?.rescheduleAll()
        return Result.success()
    }

    companion object {
        const val KEY_TYPE = "type"
        const val TYPE_MORNING = "morning"
        const val TYPE_EVENING = "evening"
        const val TYPE_DIGEST = "digest"
    }
}
