package com.stillmind.app

import android.content.Context
import com.stillmind.app.data.local.StillMindDatabase
import com.stillmind.app.data.prefs.PrefsMindfulnessPauseStorage
import com.stillmind.app.data.prefs.PrefsOfflineAlternativesStorage
import com.stillmind.app.data.prefs.PrefsReintroductionProtocolStorage
import com.stillmind.app.data.prefs.PrefsTriggerLogStorage
import com.stillmind.app.data.prefs.SecureApiKeyStore
import com.stillmind.app.data.prefs.SettingsStore
import com.stillmind.app.domain.MindfulnessPauseSessionManager
import com.stillmind.app.domain.OfflineAlternativesStore
import com.stillmind.app.domain.ReintroductionProtocolRepository
import com.stillmind.app.domain.TriggerLogRepository
import com.stillmind.app.data.remote.GithubReleasesClient
import com.stillmind.app.data.remote.OpenAiClient
import com.stillmind.app.data.repository.StillMindRepository
import com.stillmind.app.util.UsageStatsReader
import com.stillmind.app.worker.DigestRunner
import com.stillmind.app.worker.DigestScheduler
import com.stillmind.app.worker.ReminderScheduler

class AppContainer(context: Context) {
    private val appContext = context.applicationContext
    val database: StillMindDatabase = StillMindDatabase.create(appContext)
    val repository = StillMindRepository(
        challengeDao = database.challengeDao(),
        checkInDao = database.checkInDao(),
        notificationDao = database.capturedNotificationDao(),
        digestQueueDao = database.digestQueueDao(),
        latestDigestDao = database.latestDigestDao(),
    )
    val settingsStore = SettingsStore(appContext)
    val pauseSessionManager = MindfulnessPauseSessionManager(PrefsMindfulnessPauseStorage(appContext))
    val offlineAlternativesStore = OfflineAlternativesStore(PrefsOfflineAlternativesStorage(appContext))
    val triggerLogRepository = TriggerLogRepository(PrefsTriggerLogStorage(appContext))
    val reintroductionProtocolRepository = ReintroductionProtocolRepository(
        PrefsReintroductionProtocolStorage(appContext),
    )
    val apiKeyStore = SecureApiKeyStore(appContext)
    val openAiClient = OpenAiClient(apiKeyStore)
    val githubReleasesClient = GithubReleasesClient()
    val usageStatsReader = UsageStatsReader(appContext)
    val reminderScheduler = ReminderScheduler(appContext, settingsStore)
    val digestScheduler = DigestScheduler(appContext, settingsStore)
    val digestRunner = DigestRunner(appContext, this)
}
