package com.stillmind.app.ui.challenge

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.stillmind.app.AppContainer
import com.stillmind.app.R
import com.stillmind.app.data.remote.AiCallResult
import com.stillmind.app.domain.AiFallback
import com.stillmind.app.domain.ChallengeConfig
import com.stillmind.app.domain.ChallengePhase
import com.stillmind.app.domain.ChallengeProgress
import com.stillmind.app.domain.ChallengeSnapshot
import com.stillmind.app.domain.DailyCheckIn
import com.stillmind.app.domain.InstalledApp
import com.stillmind.app.util.InstalledApps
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
)

class ChallengeViewModel(
    private val container: AppContainer,
    private val context: Context,
) : ViewModel() {
    private val extra = MutableStateFlow(ChallengeUiState())

    val uiState: StateFlow<ChallengeUiState> = combine(
        container.repository.challengeAndCheckIns,
        extra,
    ) { (config, checkIns), local ->
        val today = LocalDate.now()
        val snapshot = ChallengeSnapshot(
            config = config,
            phase = ChallengeProgress.phase(config?.startDate, today),
            currentDay = config?.let { ChallengeProgress.displayDay(it.startDate, today) } ?: 0,
            streak = ChallengeProgress.streak(checkIns, today),
            todayCheckIn = checkIns.firstOrNull { it.date == today },
        )
        local.copy(snapshot = snapshot)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ChallengeUiState())

    init {
        viewModelScope.launch {
            extra.value = extra.value.copy(installedApps = InstalledApps.launcherApps(context))
        }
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
        }
    }

    fun saveCheckIn(kept: Boolean, note: String) {
        viewModelScope.launch {
            container.repository.saveCheckIn(
                DailyCheckIn(date = LocalDate.now(), keptRules = kept, note = note),
            )
            extra.value = extra.value.copy(message = context.getString(R.string.challenge_checkin_saved))
        }
    }

    fun requestPause() {
        extra.value = extra.value.copy(pauseVisible = true, pauseLoading = true, pauseText = "")
        viewModelScope.launch {
            val config = uiState.value.snapshot.config
            val fallback = AiFallback.pauseText(
                template = context.getString(R.string.pause_fallback),
                templateWithActivity = context.getString(R.string.pause_fallback_with_activity),
                activities = config?.offlineActivities.orEmpty(),
            )
            if (AiFallback.shouldUseDemo(container.apiKeyStore.getApiKey())) {
                extra.value = extra.value.copy(
                    pauseLoading = false,
                    pauseText = fallback,
                    pauseFromAi = false,
                )
                return@launch
            }
            val none = context.getString(R.string.ai_none)
            val dayLabel = uiState.value.snapshot.currentDay.takeIf { it > 0 }?.toString() ?: none
            val result = container.openAiClient.complete(
                systemPrompt = context.getString(R.string.ai_system_pause),
                userPrompt = context.getString(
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

    fun defaultRules(): List<String> = listOf(
        context.getString(R.string.rule_example_1),
        context.getString(R.string.rule_example_2),
        context.getString(R.string.rule_example_3),
        context.getString(R.string.rule_example_4),
    )

    fun defaultActivities(): List<String> = listOf(
        context.getString(R.string.activity_example_1),
        context.getString(R.string.activity_example_2),
        context.getString(R.string.activity_example_3),
        context.getString(R.string.activity_example_4),
        context.getString(R.string.activity_example_5),
    )
}
