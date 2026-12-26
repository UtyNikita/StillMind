package com.stillmind.app.ui.screen

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.stillmind.app.AppContainer
import com.stillmind.app.R
import com.stillmind.app.data.remote.AiCallResult
import com.stillmind.app.domain.AiFallback
import com.stillmind.app.domain.AppUsage
import com.stillmind.app.domain.DayUsage
import com.stillmind.app.domain.EveningReviewCopy
import com.stillmind.app.domain.RelapseTrigger
import com.stillmind.app.domain.ScreenTimeFormatter
import com.stillmind.app.domain.TimeOfDayBucket
import com.stillmind.app.domain.TriggerLogEntry
import com.stillmind.app.domain.TriggerReviewFacts
import com.stillmind.app.util.PermissionStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate

data class ScreenTimeUiState(
    val usageGranted: Boolean = false,
    val todayApps: List<AppUsage> = emptyList(),
    val week: List<DayUsage> = emptyList(),
    val todayTotalMs: Long = 0,
    val reviewLoading: Boolean = false,
    val reviewText: String = "",
    val reviewFromAi: Boolean = false,
    val lastLoggedTrigger: RelapseTrigger? = null,
    val triggerTodayCount: Int = 0,
    val triggerWeekTotal: Int = 0,
    val triggerTodayCounts: Map<RelapseTrigger, Int> = emptyMap(),
    val triggerWeekCounts: Map<RelapseTrigger, Int> = emptyMap(),
    val triggerTopWeek: RelapseTrigger? = null,
    val triggerPeakTime: TimeOfDayBucket? = null,
    val triggerRecent: List<TriggerLogEntry> = emptyList(),
)

class ScreenTimeViewModel(
    private val container: AppContainer,
    private val context: Context,
) : ViewModel() {
    private val _uiState = MutableStateFlow(ScreenTimeUiState())
    val uiState: StateFlow<ScreenTimeUiState> = _uiState

    init {
        viewModelScope.launch {
            container.triggerLogRepository.entries.collect {
                applyTriggerSnapshot()
            }
        }
    }

    fun refresh() {
        applyTriggerSnapshot()
        viewModelScope.launch {
            val granted = PermissionStatus.hasUsageAccess(context)
            if (!granted) {
                _uiState.value = _uiState.value.copy(usageGranted = false, todayApps = emptyList(), week = emptyList())
                return@launch
            }
            val limited = container.repository.challenge.first()?.limitedApps.orEmpty().toSet()
            val (apps, week) = withContext(Dispatchers.IO) {
                container.usageStatsReader.todayByApp(limited) to container.usageStatsReader.lastSevenDays()
            }
            _uiState.value = _uiState.value.copy(
                usageGranted = true,
                todayApps = apps,
                week = week,
                todayTotalMs = apps.sumOf { it.totalMs },
            )
        }
    }

    fun logTrigger(trigger: RelapseTrigger) {
        container.triggerLogRepository.log(trigger)
        _uiState.value = _uiState.value.copy(lastLoggedTrigger = trigger)
        applyTriggerSnapshot()
    }

    fun undoLatestTrigger() {
        container.triggerLogRepository.undoLatest()
        _uiState.value = _uiState.value.copy(lastLoggedTrigger = null)
        applyTriggerSnapshot()
    }

    fun clearTriggers() {
        container.triggerLogRepository.clear()
        _uiState.value = _uiState.value.copy(lastLoggedTrigger = null)
        applyTriggerSnapshot()
    }

    fun requestReview() {
        _uiState.value = _uiState.value.copy(reviewLoading = true, reviewText = "")
        viewModelScope.launch {
            val today = LocalDate.now()
            val checkIn = container.repository.todayCheckIn(today)
            val totalLabel = formatDuration(_uiState.value.todayTotalMs)
            val checkInLabel = when {
                checkIn == null -> context.getString(R.string.checkin_none_short)
                checkIn.keptRules -> context.getString(R.string.checkin_kept_short)
                else -> context.getString(R.string.checkin_slipped_short)
            }
            val fallbackStatus = when {
                checkIn == null -> context.getString(R.string.review_fallback_none)
                checkIn.keptRules -> context.getString(R.string.review_fallback_kept)
                else -> context.getString(R.string.review_fallback_slipped)
            }
            val facts = reviewFacts()
            val fallback = EveningReviewCopy.fallback(
                baseFallback = context.getString(R.string.review_fallback, totalLabel, fallbackStatus),
                triggerFallback = EveningReviewCopy.triggerFallback(
                    template = context.getString(R.string.review_fallback_triggers),
                    facts = facts,
                    suggestion = triggerSuggestion(),
                    noneLabel = context.getString(R.string.ai_none),
                ),
            )
            if (AiFallback.shouldUseDemo(container.apiKeyStore.getApiKey())) {
                _uiState.value = _uiState.value.copy(
                    reviewLoading = false,
                    reviewText = fallback,
                    reviewFromAi = false,
                )
                return@launch
            }
            val none = context.getString(R.string.ai_none)
            val top = _uiState.value.todayApps.take(5).joinToString { "${it.label} ${formatDuration(it.totalMs)}" }
                .ifBlank { none }
            val limited = _uiState.value.todayApps.filter { it.limited }
                .joinToString { "${it.label} ${formatDuration(it.totalMs)}" }
                .ifBlank { none }
            val result = container.openAiClient.complete(
                systemPrompt = context.getString(R.string.ai_system_review),
                userPrompt = EveningReviewCopy.userPrompt(
                    basePrompt = context.getString(
                        R.string.ai_user_review,
                        totalLabel,
                        top,
                        limited,
                        checkInLabel,
                    ),
                    triggerSection = EveningReviewCopy.triggerSection(
                        withTriggersTemplate = context.getString(R.string.ai_user_review_triggers),
                        withoutTriggers = context.getString(R.string.ai_user_review_triggers_none),
                        facts = facts,
                        noneLabel = none,
                    ),
                ),
            )
            _uiState.value = _uiState.value.copy(
                reviewLoading = false,
                reviewText = (result as? AiCallResult.Success)?.text ?: fallback,
                reviewFromAi = result is AiCallResult.Success,
            )
        }
    }

    fun formatDuration(totalMs: Long): String {
        val (hours, minutes) = ScreenTimeFormatter.hoursAndMinutes(totalMs)
        return if (hours > 0) {
            context.getString(R.string.screen_hours_minutes, hours, minutes)
        } else {
            context.getString(R.string.screen_minutes_only, minutes)
        }
    }

    private fun applyTriggerSnapshot() {
        val today = container.triggerLogRepository.analyticsToday()
        val week = container.triggerLogRepository.analyticsLast7Days()
        val recent = container.triggerLogRepository.snapshot()
            .sortedByDescending { it.timestampMillis }
            .take(5)
        _uiState.value = _uiState.value.copy(
            triggerTodayCount = today.total,
            triggerWeekTotal = week.total,
            triggerTodayCounts = today.counts,
            triggerWeekCounts = week.counts,
            triggerTopWeek = week.topTrigger,
            triggerPeakTime = week.peakTimeOfDay ?: today.peakTimeOfDay,
            triggerRecent = recent,
        )
    }

    private fun reviewFacts(): TriggerReviewFacts {
        val today = container.triggerLogRepository.analyticsToday()
        val week = container.triggerLogRepository.analyticsLast7Days()
        val none = context.getString(R.string.ai_none)
        val breakdownSource = if (today.total > 0) today else week
        return TriggerReviewFacts(
            todayCount = today.total,
            todayBreakdown = EveningReviewCopy.formatBreakdown(
                counts = breakdownSource.counts,
                labelFor = { triggerLabel(context, it) },
                itemTemplate = context.getString(R.string.trigger_breakdown_item),
                noneLabel = none,
            ),
            topTriggerLabel = week.topTrigger?.let { triggerLabel(context, it) }
                ?: today.topTrigger?.let { triggerLabel(context, it) },
            peakTimeLabel = (week.peakTimeOfDay ?: today.peakTimeOfDay)?.let { timeOfDayLabel(context, it) },
        )
    }

    private fun triggerSuggestion(): String {
        val top = container.triggerLogRepository.analyticsLast7Days().topTrigger
            ?: container.triggerLogRepository.analyticsToday().topTrigger
        return if (top != null) {
            context.getString(triggerSuggestionRes(top))
        } else {
            context.getString(R.string.review_suggestion_generic)
        }
    }
}
