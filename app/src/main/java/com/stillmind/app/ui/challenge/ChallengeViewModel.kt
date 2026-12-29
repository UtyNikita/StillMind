package com.stillmind.app.ui.challenge

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.stillmind.app.AppContainer
import com.stillmind.app.R
import com.stillmind.app.data.remote.AiCallResult
import com.stillmind.app.domain.AiFallback
import com.stillmind.app.domain.AlternativeCategory
import com.stillmind.app.domain.ChallengeConfig
import com.stillmind.app.domain.ChallengePhase
import com.stillmind.app.domain.ChallengeProgress
import com.stillmind.app.domain.ChallengeSnapshot
import com.stillmind.app.domain.DailyCheckIn
import com.stillmind.app.domain.DurationBucket
import com.stillmind.app.domain.InstalledApp
import com.stillmind.app.domain.OfflineAlternative
import com.stillmind.app.domain.OfflineAlternativesLogic
import com.stillmind.app.domain.ReintroductionDecision
import com.stillmind.app.domain.ReintroductionDecisionCounts
import com.stillmind.app.domain.ReintroductionProtocolLogic
import com.stillmind.app.domain.ReintroductionReadiness
import com.stillmind.app.domain.ServiceReintroductionRule
import com.stillmind.app.util.AppLocale
import com.stillmind.app.util.InstalledApps
import com.stillmind.app.widget.StillMindWidgetUpdater
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

data class ChallengeUiState(
    val snapshot: ChallengeSnapshot = ChallengeSnapshot(
        config = null,
        phase = ChallengePhase.NOT_CONFIGURED,
        currentDay = 0,
        streak = 0,
        todayCheckIn = null,
    ),
    val setupVisible: Boolean = false,
    val pauseVisible: Boolean = false,
    val pauseLoading: Boolean = false,
    val pauseText: String = "",
    val pauseFromAi: Boolean = false,
    val installedApps: List<InstalledApp> = emptyList(),
    val message: String? = null,
    val alternatives: List<OfflineAlternative> = emptyList(),
    val durationFilter: DurationBucket? = null,
    val suggestion: OfflineAlternative? = null,
    val todayOfflineSwitches: Int = 0,
    val totalOfflineSwitches: Int = 0,
    val doneFeedback: Boolean = false,
    val reintroductionRules: List<ServiceReintroductionRule> = emptyList(),
    val reintroductionCounts: ReintroductionDecisionCounts = ReintroductionDecisionCounts(),
    val reintroductionReadiness: ReintroductionReadiness = ReintroductionReadiness.PREPARING,
    val ruleCheckVisible: Boolean = false,
    val ruleCheckLoading: Boolean = false,
    val ruleCheckText: String = "",
    val ruleCheckFromAi: Boolean = false,
    val copyConfirmed: Boolean = false,
)

class ChallengeViewModel(
    private val container: AppContainer,
    private val context: Context,
) : ViewModel() {
    private val extra = MutableStateFlow(ChallengeUiState())

    val uiState: StateFlow<ChallengeUiState> = combine(
        container.repository.challengeAndCheckIns,
        extra,
        container.offlineAlternativesStore.state,
        container.reintroductionProtocolRepository.rules,
    ) { (config, checkIns), local, alternativesState, rules ->
        val today = LocalDate.now()
        val snapshot = ChallengeSnapshot(
            config = config,
            phase = ChallengeProgress.phase(config?.startDate, today),
            currentDay = config?.let { ChallengeProgress.displayDay(it.startDate, today) } ?: 0,
            streak = ChallengeProgress.streak(checkIns, today),
            todayCheckIn = checkIns.firstOrNull { it.date == today },
        )
        val alternatives = OfflineAlternativesLogic.assemble(alternativesState)
        val suggestion = local.suggestion?.let { current ->
            alternatives.firstOrNull { it.id == current.id && !it.hidden }
        }
        local.copy(
            snapshot = snapshot,
            alternatives = alternatives,
            suggestion = suggestion,
            todayOfflineSwitches = alternativesState.todayCompleted,
            totalOfflineSwitches = alternativesState.totalCompleted,
            reintroductionRules = rules,
            reintroductionCounts = ReintroductionProtocolLogic.counts(rules),
            reintroductionReadiness = ReintroductionProtocolLogic.readiness(snapshot.phase, snapshot.currentDay),
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ChallengeUiState())

    init {
        viewModelScope.launch {
            extra.value = extra.value.copy(installedApps = InstalledApps.launcherApps(context))
        }
        refreshAlternatives()
    }

    fun refreshAlternatives() {
        container.offlineAlternativesStore.snapshot()
        container.reintroductionProtocolRepository.snapshot()
    }

    fun openSetup() {
        extra.value = extra.value.copy(setupVisible = true)
    }

    fun closeSetup() {
        extra.value = extra.value.copy(setupVisible = false)
    }

    fun saveChallenge(
        startDate: LocalDate,
        rulesText: String,
        activitiesText: String,
        limitedApps: List<String>,
    ) {
        viewModelScope.launch {
            val rules = rulesText.lines().map { it.trim() }.filter { it.isNotEmpty() }
            val activities = activitiesText.lines().map { it.trim() }.filter { it.isNotEmpty() }
            container.repository.saveChallenge(
                ChallengeConfig(
                    startDate = startDate,
                    rules = rules.ifEmpty { defaultRules() },
                    offlineActivities = activities.ifEmpty { defaultActivities() },
                    limitedApps = limitedApps,
                ),
            )
            extra.value = extra.value.copy(setupVisible = false)
            StillMindWidgetUpdater.requestUpdate(context)
        }
    }

    fun saveCheckIn(kept: Boolean, note: String) {
        viewModelScope.launch {
            container.repository.saveCheckIn(
                DailyCheckIn(date = LocalDate.now(), keptRules = kept, note = note),
            )
            extra.value = extra.value.copy(message = AppLocale.wrap(context).getString(R.string.challenge_checkin_saved))
        }
    }

    fun requestPause() {
        extra.value = extra.value.copy(pauseVisible = true, pauseLoading = true, pauseText = "")
        viewModelScope.launch {
            val config = uiState.value.snapshot.config
            val fallback = AiFallback.pauseText(
                template = AppLocale.wrap(context).getString(R.string.pause_fallback),
                templateWithActivity = AppLocale.wrap(context).getString(R.string.pause_fallback_with_activity),
                activities = config?.offlineActivities.orEmpty(),
            )
            if (container.shouldUseAiFallback()) {
                extra.value = extra.value.copy(
                    pauseLoading = false,
                    pauseText = fallback,
                    pauseFromAi = false,
                )
                return@launch
            }
            val none = AppLocale.wrap(context).getString(R.string.ai_none)
            val dayLabel = uiState.value.snapshot.currentDay.takeIf { it > 0 }?.toString() ?: none
            val result = container.openAiClient.complete(
                systemPrompt = AppLocale.wrap(context).getString(R.string.ai_system_pause),
                feature = "pause",
                userPrompt = AppLocale.wrap(context).getString(
                    R.string.ai_user_pause,
                    config?.rules?.joinToString().orEmpty().ifBlank { none },
                    config?.offlineActivities?.joinToString().orEmpty().ifBlank { none },
                    dayLabel,
                ),
            )
            val text = when (result) {
                is AiCallResult.Success -> result.text
                else -> fallback
            }
            extra.value = extra.value.copy(
                pauseLoading = false,
                pauseText = text,
                pauseFromAi = result is AiCallResult.Success,
            )
        }
    }

    fun closePause() {
        extra.value = extra.value.copy(pauseVisible = false, pauseLoading = false)
    }

    fun consumeMessage() {
        extra.value = extra.value.copy(message = null)
    }

    fun setDurationFilter(filter: DurationBucket?) {
        extra.value = extra.value.copy(durationFilter = filter, doneFeedback = false)
        val current = extra.value.suggestion
        if (current != null && filter != null && current.durationBucket != filter) {
            pickAlternative()
        }
    }

    fun pickAlternative() {
        val picked = container.offlineAlternativesStore.pick(extra.value.durationFilter)
        extra.value = extra.value.copy(suggestion = picked, doneFeedback = false)
        StillMindWidgetUpdater.requestUpdate(context)
    }

    fun markSuggestionDone() {
        val suggestion = extra.value.suggestion ?: uiState.value.suggestion ?: return
        val recorded = container.offlineAlternativesStore.markDone(suggestion.id)
        if (!recorded) return
        extra.value = extra.value.copy(doneFeedback = true)
        StillMindWidgetUpdater.requestUpdate(context)
        viewModelScope.launch {
            delay(1_600)
            extra.value = extra.value.copy(doneFeedback = false)
        }
    }

    fun addCustomAlternative(title: String, duration: DurationBucket, category: AlternativeCategory) {
        container.offlineAlternativesStore.addCustom(title, duration, category)
        StillMindWidgetUpdater.requestUpdate(context)
    }

    fun updateCustomAlternative(
        id: String,
        title: String,
        duration: DurationBucket,
        category: AlternativeCategory,
    ) {
        container.offlineAlternativesStore.updateCustom(id, title, duration, category)
        StillMindWidgetUpdater.requestUpdate(context)
    }

    fun deleteCustomAlternative(id: String) {
        container.offlineAlternativesStore.deleteCustom(id)
        if (extra.value.suggestion?.id == id) {
            extra.value = extra.value.copy(suggestion = null, doneFeedback = false)
        }
        StillMindWidgetUpdater.requestUpdate(context)
    }

    fun hideAlternative(id: String) {
        container.offlineAlternativesStore.setHidden(id, hidden = true)
        if (extra.value.suggestion?.id == id) {
            extra.value = extra.value.copy(suggestion = null, doneFeedback = false)
        }
        StillMindWidgetUpdater.requestUpdate(context)
    }

    fun restoreAlternative(id: String) {
        container.offlineAlternativesStore.setHidden(id, hidden = false)
        StillMindWidgetUpdater.requestUpdate(context)
    }

    fun addReintroductionRule(
        serviceName: String,
        valueServed: String,
        isBestWay: Boolean,
        usageRule: String,
        decision: ReintroductionDecision,
    ): ServiceReintroductionRule? {
        return container.reintroductionProtocolRepository.add(
            serviceName = canonicalServiceName(serviceName),
            valueServed = valueServed,
            isBestWay = isBestWay,
            usageRule = usageRule,
            decision = decision,
        )
    }

    fun quickAddReintroductionService(serviceName: String): ServiceReintroductionRule? {
        return container.reintroductionProtocolRepository.quickAdd(serviceName)
    }

    fun updateReintroductionRule(
        id: String,
        serviceName: String,
        valueServed: String,
        isBestWay: Boolean,
        usageRule: String,
        decision: ReintroductionDecision,
    ): Boolean {
        return container.reintroductionProtocolRepository.update(
            id = id,
            serviceName = canonicalServiceName(serviceName),
            valueServed = valueServed,
            isBestWay = isBestWay,
            usageRule = usageRule,
            decision = decision,
        )
    }

    fun deleteReintroductionRule(id: String) {
        container.reintroductionProtocolRepository.delete(id)
    }

    fun rulesSummary(): String {
        val rules = container.reintroductionProtocolRepository.snapshot().map { rule ->
            rule.copy(serviceName = displayServiceName(context, rule.serviceName))
        }
        return ReintroductionProtocolLogic.formatSummary(
            rules = rules,
            labels = summaryLabels(context),
        )
    }

    fun markRulesCopied() {
        extra.value = extra.value.copy(copyConfirmed = true)
        viewModelScope.launch {
            delay(1_800)
            extra.value = extra.value.copy(copyConfirmed = false)
        }
    }

    fun requestRuleCheck() {
        extra.value = extra.value.copy(
            ruleCheckVisible = true,
            ruleCheckLoading = true,
            ruleCheckText = "",
        )
        viewModelScope.launch {
            val rules = container.reintroductionProtocolRepository.snapshot().map { rule ->
                rule.copy(serviceName = displayServiceName(context, rule.serviceName))
            }
            val fallback = ReintroductionProtocolLogic.ruleCheckFallback(rules, ruleCheckLabels(context))
            if (container.shouldUseAiFallback()) {
                extra.value = extra.value.copy(
                    ruleCheckLoading = false,
                    ruleCheckText = fallback,
                    ruleCheckFromAi = false,
                )
                return@launch
            }
            val none = AppLocale.wrap(context).getString(R.string.ai_none)
            val result = container.openAiClient.complete(
                systemPrompt = AppLocale.wrap(context).getString(R.string.ai_system_reintro_check),
                feature = "reintro",
                userPrompt = AppLocale.wrap(context).getString(
                    R.string.ai_user_reintro_check,
                    ReintroductionProtocolLogic.formatRulesForPrompt(rules).ifBlank { none },
                ),
            )
            extra.value = extra.value.copy(
                ruleCheckLoading = false,
                ruleCheckText = (result as? AiCallResult.Success)?.text ?: fallback,
                ruleCheckFromAi = result is AiCallResult.Success,
            )
        }
    }

    fun closeRuleCheck() {
        extra.value = extra.value.copy(ruleCheckVisible = false, ruleCheckLoading = false)
    }

    private fun canonicalServiceName(raw: String): String {
        val match = ReintroductionProtocolLogic.SUGGESTED_SERVICES.firstOrNull { suggested ->
            ReintroductionProtocolLogic.namesMatch(raw, suggested.canonicalName) ||
                ReintroductionProtocolLogic.namesMatch(raw, suggestedServiceLabel(context, suggested))
        }
        return match?.canonicalName ?: raw
    }

    fun defaultRules(): List<String> = listOf(
        AppLocale.wrap(context).getString(R.string.rule_example_1),
        AppLocale.wrap(context).getString(R.string.rule_example_2),
        AppLocale.wrap(context).getString(R.string.rule_example_3),
        AppLocale.wrap(context).getString(R.string.rule_example_4),
    )

    fun defaultActivities(): List<String> = listOf(
        AppLocale.wrap(context).getString(R.string.activity_example_1),
        AppLocale.wrap(context).getString(R.string.activity_example_2),
        AppLocale.wrap(context).getString(R.string.activity_example_3),
        AppLocale.wrap(context).getString(R.string.activity_example_4),
        AppLocale.wrap(context).getString(R.string.activity_example_5),
    )
}
