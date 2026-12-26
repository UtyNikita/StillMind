package com.stillmind.app.worker

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.stillmind.app.StillMindApp
import com.stillmind.app.domain.DigestRunResult

class DigestWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? StillMindApp ?: return Result.success()
        val settings = app.container.settingsStore.currentDigest()
        if (!settings.enabled) {
            return Result.success()
        }
        return try {
            when (app.container.digestRunner.run(manual = false)) {
                DigestRunResult.Empty -> {
                    app.container.digestScheduler.reschedule()
                    Result.success()
                }
                is DigestRunResult.Delivered -> Result.success()
            }
        } catch (_: Exception) {
            app.container.digestScheduler.reschedule()
            Result.retry()
        }
    }
}
