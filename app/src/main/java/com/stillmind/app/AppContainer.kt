package com.stillmind.app

import android.content.Context
import com.stillmind.app.BuildConfig
import com.stillmind.app.data.local.StillMindDatabase
import com.stillmind.app.data.prefs.AiQuotaStore
import com.stillmind.app.data.prefs.OnboardingStore
import com.stillmind.app.data.prefs.PrefsCoachChatStorage
import com.stillmind.app.data.prefs.PrefsDailyBehaviorHistoryStorage
import com.stillmind.app.data.prefs.PrefsLeisurePlanStorage
import com.stillmind.app.data.prefs.PrefsMindfulnessPauseStorage
import com.stillmind.app.data.prefs.PrefsOfflineAlternativesStorage
import com.stillmind.app.data.prefs.PrefsReintroductionProtocolStorage
import com.stillmind.app.data.prefs.PrefsScreenTimeHistoryStorage
import com.stillmind.app.data.prefs.PrefsTriggerLogStorage
import com.stillmind.app.data.prefs.PrefsWeeklyReportStorage
import com.stillmind.app.data.prefs.SecureApiKeyStore
import com.stillmind.app.data.prefs.SecureDeviceStore
import com.stillmind.app.data.prefs.SettingsStore
import com.stillmind.app.domain.CoachChatRepository
import com.stillmind.app.domain.DailyBehaviorHistoryRepository
import com.stillmind.app.domain.LeisurePlanRepository
import com.stillmind.app.domain.MindfulnessPauseSessionManager
import com.stillmind.app.domain.OfflineAlternativesStore
import com.stillmind.app.domain.ReintroductionProtocolRepository
import com.stillmind.app.domain.ScreenTimeHistoryRepository
import com.stillmind.app.domain.TriggerLogRepository
import com.stillmind.app.domain.WeeklyReportRepository
import com.stillmind.app.data.remote.ChatCompletionsClient
import com.stillmind.app.data.remote.GithubReleasesClient
import com.stillmind.app.data.remote.OpenAiClient
import com.stillmind.app.data.remote.RoutingChatCompletionsClient
import com.stillmind.app.data.remote.StillMindProxyClient
import com.stillmind.app.data.remote.UserKeyAiEndpointProvider
import com.stillmind.app.domain.AiSource
import com.stillmind.app.domain.AiSourceResolver
import com.stillmind.app.domain.StillMindQuota
import com.stillmind.app.data.repository.StillMindRepository
import com.stillmind.app.util.UsageStatsReader
import com.stillmind.app.worker.CoachCheckInScheduler
import com.stillmind.app.worker.DigestRunner
import com.stillmind.app.worker.DigestScheduler
import com.stillmind.app.worker.ReminderScheduler
import com.stillmind.app.worker.WeeklyPlanScheduler
import java.time.LocalDate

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
    val dailyBehaviorHistory = DailyBehaviorHistoryRepository(PrefsDailyBehaviorHistoryStorage(appContext))
    val pauseSessionManager = MindfulnessPauseSessionManager(
        storage = PrefsMindfulnessPauseStorage(appContext),
        onDailyCounts = { date, closed, continued ->
            runCatching { LocalDate.parse(date) }.getOrNull()?.let { parsed ->
                dailyBehaviorHistory.recordPause(parsed, closed, continued)
            }
        },
    )
    val offlineAlternativesStore = OfflineAlternativesStore(
        storage = PrefsOfflineAlternativesStorage(appContext),
        onDailyCompleted = { date, completed ->
            runCatching { LocalDate.parse(date) }.getOrNull()?.let { parsed ->
                dailyBehaviorHistory.recordAlternatives(parsed, completed)
            }
        },
    )
    val triggerLogRepository = TriggerLogRepository(PrefsTriggerLogStorage(appContext))
    val reintroductionProtocolRepository = ReintroductionProtocolRepository(
        PrefsReintroductionProtocolStorage(appContext),
    )
    val screenTimeHistory = ScreenTimeHistoryRepository(PrefsScreenTimeHistoryStorage(appContext))
    val weeklyReportRepository = WeeklyReportRepository(PrefsWeeklyReportStorage(appContext))
    val leisurePlanRepository = LeisurePlanRepository(PrefsLeisurePlanStorage(appContext))
    val apiKeyStore = SecureApiKeyStore(appContext)
    val deviceStore = SecureDeviceStore(appContext)
    val quotaStore = AiQuotaStore(appContext)
    val proxyUrl: String = BuildConfig.STILLMIND_PROXY_URL.trim()
    val aiEndpointProvider = UserKeyAiEndpointProvider(apiKeyStore)
    private val userKeyClient: ChatCompletionsClient = OpenAiClient(aiEndpointProvider)
    private val stillMindProxyClient: StillMindProxyClient? = proxyUrl.takeIf { it.isNotBlank() }?.let { url ->
        StillMindProxyClient(
            baseUrl = url,
            deviceStore = deviceStore,
            appClientId = BuildConfig.STILLMIND_APP_CLIENT_ID.trim(),
            onQuota = quotaStore::save,
        )
    }
    private val proxyClient: ChatCompletionsClient? = stillMindProxyClient
    val routingAiClient = RoutingChatCompletionsClient(
        apiKeyStore = apiKeyStore,
        userKeyClient = userKeyClient,
        proxyClient = proxyClient,
        proxyUrl = proxyUrl,
    )
    val openAiClient: ChatCompletionsClient = routingAiClient

    fun aiSource(): AiSource = AiSourceResolver.resolve(apiKeyStore.getApiKey(), proxyUrl)

    fun cachedAiQuota(): StillMindQuota? = quotaStore.snapshot()

    suspend fun refreshAiQuota(): StillMindQuota? {
        if (aiSource() != AiSource.STILLMIND_SERVER) return cachedAiQuota()
        return stillMindProxyClient?.fetchQuota() ?: cachedAiQuota()
    }

    fun hasAiAccess(): Boolean = aiSource() != AiSource.OFFLINE

    fun shouldUseAiFallback(): Boolean = !hasAiAccess()

    val githubReleasesClient = GithubReleasesClient()
    val usageStatsReader = UsageStatsReader(appContext)
    val coachChatRepository = CoachChatRepository(PrefsCoachChatStorage(appContext))
    val onboardingStore = OnboardingStore(appContext)
    val reminderScheduler = ReminderScheduler(appContext, settingsStore)
    val digestScheduler = DigestScheduler(appContext, settingsStore)
    val weeklyPlanScheduler = WeeklyPlanScheduler(appContext, leisurePlanRepository)
    val coachCheckInScheduler = CoachCheckInScheduler(appContext, settingsStore)
    val digestRunner = DigestRunner(appContext, this)
}
