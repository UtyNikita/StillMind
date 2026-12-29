package com.stillmind.app

import android.app.Application
import android.content.Context
import com.stillmind.app.util.AppLocale
import com.stillmind.app.widget.StillMindWidgetUpdater
import com.stillmind.app.worker.NotificationChannels
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class StillMindApp : Application() {
    lateinit var container: AppContainer
        private set

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override fun attachBaseContext(base: Context) {
        AppLocale.attach(base)
        super.attachBaseContext(AppLocale.wrap(base))
    }

    override fun onCreate() {
        super.onCreate()
        AppLocale.attach(this)
        container = AppContainer(this)
        NotificationChannels.ensure(AppLocale.wrap(this))
        scope.launch {
            container.reminderScheduler.rescheduleAll()
            container.digestScheduler.reschedule()
            container.weeklyPlanScheduler.reschedule()
            container.coachCheckInScheduler.reschedule()
            StillMindWidgetUpdater.requestUpdate(this@StillMindApp)
        }
    }
}
