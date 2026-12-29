package com.stillmind.app.ui.onboarding

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.stillmind.app.AppContainer
import com.stillmind.app.R
import com.stillmind.app.domain.AiSource
import com.stillmind.app.domain.AppLanguage
import com.stillmind.app.domain.ChallengeConfig
import com.stillmind.app.domain.GoalProgressMode
import com.stillmind.app.domain.InstalledApp
import com.stillmind.app.domain.LaunchGate
import com.stillmind.app.domain.LeisurePlanLogic
import com.stillmind.app.domain.LeisureSeasonLogic
import com.stillmind.app.domain.OnboardingLogic
import com.stillmind.app.domain.OnboardingPages
import com.stillmind.app.ui.challenge.alternativeTitle
import com.stillmind.app.util.AppLocale
import com.stillmind.app.util.InstalledApps
import com.stillmind.app.util.PermissionStatus
import com.stillmind.app.widget.StillMindWidgetUpdater
import com.stillmind.app.worker.NotificationChannels
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

enum class OnboardingPage {
    WELCOME,
    FEATURE_CHALLENGE,
    FEATURE_NOTIFICATIONS,
    FEATURE_PAUSE,
    FEATURE_ALTERNATIVES,
    FEATURE_PLAN,
    FEATURE_SCREEN,
    FEATURE_WIDGET,
    FEATURE_AI,
    LANGUAGE,
    PERMISSIONS,
    TOGGLES,
    API_KEY,
    PLAN_SETUP,
    CHALLENGE_SETUP,
    CHECKIN,
}

data class OnboardingUiState(
    val ready: Boolean = false,
    val gate: LaunchGate = LaunchGate.NONE,
    val pageIndex: Int = 0,
    val permissionStep: Int = 0,
    val language: AppLanguage = AppLanguage.SYSTEM,
    val listenerGranted: Boolean = false,
    val usageGranted: Boolean = false,
    val accessibilityGranted: Boolean = false,
    val postGranted: Boolean = false,
    val quietHoursEnabled: Boolean = false,
    val digestEnabled: Boolean = false,
    val apiKeyDraft: String = "",
    val hasApiKey: Boolean = false,
    val aiSource: AiSource = AiSource.OFFLINE,
    val goalTitle: String = "",
    val goalStrategy: String = "",
    val secondGoalTitle: String = "",
    val secondGoalStrategy: String = "",
    val blockActivity: String = "",
    val blockHour: Int = 18,
    val rulesText: String = "",
    val activitiesText: String = "",
    val exceptionsText: String = "",
    val startDate: LocalDate = LocalDate.now(),
    val limitedApps: Set<String> = emptySet(),
    val installedApps: List<InstalledApp> = emptyList(),
    val checkInEnabled: Boolean = false,
    val alternativeHint: String = "",
    val coachOverlay: Boolean = false,
)

class OnboardingViewModel(
    private val container: AppContainer,
    private val context: Context,
) : ViewModel() {
    private val extra = MutableStateFlow(
        OnboardingUiState(
            language = AppLocale.current(context),
            hasApiKey = container.apiKeyStore.hasApiKey(),
            aiSource = container.aiSource(),
            rulesText = defaultRules().joinToString("\n"),
            activitiesText = defaultActivities().joinToString("\n"),
        ),
    )

    private val existingUserData = MutableStateFlow(false)

    val uiState: StateFlow<OnboardingUiState> = combine(
        extra,
        existingUserData,
        container.settingsStore.quietHoursSettings,
        container.settingsStore.digestSettings,
        container.onboardingStore.record,
    ) { local, existing, quiet, digest, record ->
        local.copy(
            ready = local.ready,
            gate = if (local.ready) OnboardingLogic.gate(record, existing) else LaunchGate.NONE,
            language = AppLocale.current(context),
            quietHoursEnabled = quiet.enabled,
            digestEnabled = digest.enabled,
            hasApiKey = container.apiKeyStore.hasApiKey(),
            aiSource = container.aiSource(),
            listenerGranted = PermissionStatus.hasNotificationListener(context),
            usageGranted = PermissionStatus.hasUsageAccess(context),
            accessibilityGranted = PermissionStatus.hasMindfulnessAccessibility(context),
            postGranted = PermissionStatus.hasPostNotifications(context),
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), extra.value)

    val pages: List<OnboardingPage> = OnboardingPage.entries.filter { page ->
        page != OnboardingPage.API_KEY || OnboardingPages.includeApiKeyStep(container.proxyUrl)
    }

    init {
        viewModelScope.launch {
            extra.value = extra.value.copy(
                installedApps = InstalledApps.launcherApps(context),
                alternativeHint = container.offlineAlternativesStore.visibleAlternatives()
                    .firstOrNull()
                    ?.let { alternativeTitle(context, it) }
                    .orEmpty(),
                blockActivity = extra.value.blockActivity.ifBlank {
                    container.offlineAlternativesStore.visibleAlternatives()
                        .firstOrNull()
                        ?.let { alternativeTitle(context, it) }
                        .orEmpty()
                },
            )
        }
        viewModelScope.launch {
            existingUserData.value = detectExistingUserData()
            extra.value = extra.value.copy(
                ready = true,
                checkInEnabled = container.settingsStore.currentCoachCheckIn().enabled,
            )
            refreshGate()
        }
    }

    fun refreshPermissions() {
        extra.value = extra.value.copy(
            listenerGranted = PermissionStatus.hasNotificationListener(context),
            usageGranted = PermissionStatus.hasUsageAccess(context),
            accessibilityGranted = PermissionStatus.hasMindfulnessAccessibility(context),
            postGranted = PermissionStatus.hasPostNotifications(context),
        )
    }

    fun refreshGate() {
        extra.value = extra.value.copy(
            gate = OnboardingLogic.gate(container.onboardingStore.snapshot(), existingUserData.value),
        )
    }

    fun next() {
        val last = pages.lastIndex
        extra.value = extra.value.copy(pageIndex = (extra.value.pageIndex + 1).coerceAtMost(last))
    }

    fun back() {
        extra.value = extra.value.copy(pageIndex = (extra.value.pageIndex - 1).coerceAtLeast(0))
    }

    fun skipToSetup() {
        extra.value = extra.value.copy(pageIndex = pages.indexOf(OnboardingPage.LANGUAGE).coerceAtLeast(0))
    }

    fun nextPermission() {
        extra.value = extra.value.copy(permissionStep = (extra.value.permissionStep + 1).coerceAtMost(3))
    }

    fun setLanguage(language: AppLanguage) {
        extra.value = extra.value.copy(language = language)
        AppLocale.apply(language, context)
        NotificationChannels.ensure(context)
        StillMindWidgetUpdater.requestUpdate(context)
    }

    fun setQuietHours(enabled: Boolean) {
        viewModelScope.launch { container.settingsStore.setQuietHoursEnabled(enabled) }
    }

    fun setDigest(enabled: Boolean) {
        viewModelScope.launch { container.settingsStore.setDigestEnabled(enabled) }
    }

    fun onApiKeyDraft(value: String) {
        extra.value = extra.value.copy(apiKeyDraft = value)
    }

    fun saveApiKey() {
        val draft = extra.value.apiKeyDraft.trim()
        if (draft.isBlank()) return
        container.apiKeyStore.setApiKey(draft)
        extra.value = extra.value.copy(apiKeyDraft = "", hasApiKey = true, aiSource = container.aiSource())
    }

    fun onGoalTitle(value: String) {
        extra.value = extra.value.copy(goalTitle = value)
    }

    fun onGoalStrategy(value: String) {
        extra.value = extra.value.copy(goalStrategy = value)
    }

    fun onSecondGoalTitle(value: String) {
        extra.value = extra.value.copy(secondGoalTitle = value)
    }

    fun onSecondGoalStrategy(value: String) {
        extra.value = extra.value.copy(secondGoalStrategy = value)
    }

    fun onBlockActivity(value: String) {
        extra.value = extra.value.copy(blockActivity = value)
    }

    fun savePlanDraft() {
        val season = LeisureSeasonLogic.idFor(LocalDate.now())
        val firstTitle = extra.value.goalTitle.trim()
        val secondTitle = extra.value.secondGoalTitle.trim()
        if (firstTitle.isNotEmpty()) {
            container.leisurePlanRepository.addGoal(
                season = season,
                title = firstTitle,
                strategies = listOfNotNull(extra.value.goalStrategy.trim().takeIf { it.isNotEmpty() }),
                progressMode = GoalProgressMode.FROM_WEEKLY_BLOCKS,
            )
        }
        if (secondTitle.isNotEmpty()) {
            container.leisurePlanRepository.addGoal(
                season = season,
                title = secondTitle,
                strategies = listOfNotNull(extra.value.secondGoalStrategy.trim().takeIf { it.isNotEmpty() }),
                progressMode = GoalProgressMode.FROM_WEEKLY_BLOCKS,
            )
        }
        val activity = extra.value.blockActivity.trim()
        if (activity.isNotEmpty()) {
            val today = LocalDate.now()
            container.leisurePlanRepository.addBlock(
                date = today,
                startHour = extra.value.blockHour,
                startMinute = 0,
                durationMinutes = 45,
                activity = LeisurePlanLogic.normalizeActivity(activity),
                goalId = container.leisurePlanRepository.seasonalPlan(season).goals.firstOrNull()?.id,
            )
        }
        StillMindWidgetUpdater.requestUpdate(context)
    }

    fun onRules(value: String) {
        extra.value = extra.value.copy(rulesText = value)
    }

    fun onActivities(value: String) {
        extra.value = extra.value.copy(activitiesText = value)
    }

    fun onExceptions(value: String) {
        extra.value = extra.value.copy(exceptionsText = value)
    }

    fun onStartDate(date: LocalDate) {
        extra.value = extra.value.copy(startDate = date)
    }

    fun onLimitedApps(apps: Set<String>) {
        extra.value = extra.value.copy(limitedApps = apps)
    }

    fun saveChallengeDraft() {
        viewModelScope.launch {
            val rules = extra.value.rulesText.lines().map { it.trim() }.filter { it.isNotEmpty() }
            val exceptions = extra.value.exceptionsText.lines().map { it.trim() }.filter { it.isNotEmpty() }
            val activities = extra.value.activitiesText.lines().map { it.trim() }.filter { it.isNotEmpty() }
            container.repository.saveChallenge(
                ChallengeConfig(
                    startDate = extra.value.startDate,
                    rules = (rules.ifEmpty { defaultRules() } + exceptions.map { "Allowed: $it" }).distinct(),
                    offlineActivities = activities.ifEmpty { defaultActivities() },
                    limitedApps = extra.value.limitedApps.toList(),
                ),
            )
            StillMindWidgetUpdater.requestUpdate(context)
        }
    }

    fun setCheckInEnabled(enabled: Boolean) {
        extra.value = extra.value.copy(checkInEnabled = enabled)
        viewModelScope.launch {
            container.settingsStore.setCoachCheckInEnabled(enabled)
            container.coachCheckInScheduler.reschedule()
        }
    }

    fun openCoachOverlay() {
        extra.value = extra.value.copy(coachOverlay = true)
    }

    fun closeCoachOverlay() {
        extra.value = extra.value.copy(coachOverlay = false)
    }

    fun completeOnboarding() {
        container.onboardingStore.save(OnboardingLogic.afterCompletingOnboarding())
        extra.value = extra.value.copy(gate = LaunchGate.NONE, coachOverlay = false)
    }

    fun completeWhatsNew() {
        container.onboardingStore.save(OnboardingLogic.afterSeeingWhatsNew(container.onboardingStore.snapshot()))
        extra.value = extra.value.copy(gate = LaunchGate.NONE)
    }

    fun openFullIntroFromWhatsNew() {
        container.onboardingStore.save(
            OnboardingLogic.requestReplay(
                OnboardingLogic.afterSeeingWhatsNew(container.onboardingStore.snapshot()),
            ),
        )
        extra.value = extra.value.copy(gate = LaunchGate.FULL_ONBOARDING, pageIndex = 0)
    }

    fun replayFromSettings() {
        container.onboardingStore.save(OnboardingLogic.requestReplay(container.onboardingStore.snapshot()))
        extra.value = extra.value.copy(gate = LaunchGate.FULL_ONBOARDING, pageIndex = 0, coachOverlay = false)
    }

    private suspend fun detectExistingUserData(): Boolean {
        if (container.repository.challengeNow() != null) return true
        if (container.leisurePlanRepository.hasSeasonalPlan()) return true
        if (container.apiKeyStore.hasApiKey()) return true
        if (container.settingsStore.currentFilter().enabled) return true
        if (container.pauseSessionManager.snapshot().enabled) return true
        return false
    }

    private fun defaultRules(): List<String> = listOf(
        AppLocale.wrap(context).getString(R.string.rule_example_1),
        AppLocale.wrap(context).getString(R.string.rule_example_2),
        AppLocale.wrap(context).getString(R.string.rule_example_3),
        AppLocale.wrap(context).getString(R.string.rule_example_4),
    )

    private fun defaultActivities(): List<String> = listOf(
        AppLocale.wrap(context).getString(R.string.activity_example_1),
        AppLocale.wrap(context).getString(R.string.activity_example_2),
        AppLocale.wrap(context).getString(R.string.activity_example_3),
    )
}
