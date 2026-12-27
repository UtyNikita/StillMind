package com.stillmind.app.ui.screen

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.stillmind.app.AppContainer
import com.stillmind.app.R
import com.stillmind.app.data.remote.AiCallResult
import com.stillmind.app.domain.AiFallback
import com.stillmind.app.domain.AppUsage
import com.stillmind.app.domain.DailyScreenTimePoint
import com.stillmind.app.domain.EveningReviewCopy
import com.stillmind.app.domain.RelapseTrigger
import com.stillmind.app.domain.ScreenTimeAnalytics
import com.stillmind.app.domain.ScreenTimeFormatter
import com.stillmind.app.domain.ScreenTimeHistoryLogic
import com.stillmind.app.domain.ScreenTimePeriodSummary
import com.stillmind.app.domain.TimeOfDayBucket
import com.stillmind.app.domain.TriggerLogEntry
import com.stillmind.app.domain.TriggerReviewFacts
import com.stillmind.app.domain.LeisurePlanLogic
import com.stillmind.app.domain.LeisureSeasonLogic
import com.stillmind.app.domain.WeeklyReportCopy
import com.stillmind.app.domain.WeeklyReportFacts
import com.stillmind.app.domain.WeeklyReportTemplates
import com.stillmind.app.util.AppLocale
import com.stillmind.app.util.PermissionStatus
import com.stillmind.app.widget.StillMindWidgetUpdater
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

enum class ScreenTimeRange {
    DAYS_7,
    DAYS_30,
}

data class ScreenTimeUiState(
    val usageGranted: Boolean = false,
    val todayApps: List<AppUsage> = emptyList(),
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
    val trendRange: ScreenTimeRange = ScreenTimeRange.DAYS_7,
    val trendSummary: ScreenTimePeriodSummary? = null,
    val selectedTrendDate: LocalDate? = null,
    val weeklyReportLoading: Boolean = false,
    val weeklyReportText: String = "",
    val weeklyReportFromAi: Boolean = false,
    val weeklyReportGeneratedAt: Long = 0L,
)

class ScreenTimeViewModel(
    private val container: AppContainer,
    private val context: Context,
) : ViewModel() {
    private val _uiState = MutableStateFlow(ScreenTimeUiState())
    val uiState: StateFlow<ScreenTimeUiState> = _uiState

    init {
        applyWeeklyReportSnapshot()
        viewModelScope.launch {
            container.triggerLogRepository.entries.collect {
                applyTriggerSnapshot()
            }
        }
    }

    fun refresh() {
        applyTriggerSnapshot()
        applyWeeklyReportSnapshot()
        viewModelScope.launch {
            val granted = PermissionStatus.hasUsageAccess(context)
            snapshotBehaviorToday()
            if (!granted) {
                _uiState.value = _uiState.value.copy(
                    usageGranted = false,
                    todayApps = emptyList(),
                    todayTotalMs = 0,
                    trendSummary = null,
                    selectedTrendDate = null,
                )
                StillMindWidgetUpdater.requestUpdate(context)
                return@launch
            }
            val limited = container.repository.challenge.first()?.limitedApps.orEmpty().toSet()
            val loaded = withContext(Dispatchers.IO) {
                val apps = container.usageStatsReader.todayByApp(limited)
                val liveMinutes = container.usageStatsReader.lastNDaysMinutes(ScreenTimeAnalytics.DAYS_30)
                val merged = container.screenTimeHistory.mergeLive(liveMinutes)
                Triple(apps, liveMinutes, merged)
            }
            val today = LocalDate.now()
            val observed = ScreenTimeHistoryLogic.observedDates(
                live = loaded.second,
                cached = loaded.third,
                today = today,
            )
            val summary = ScreenTimeAnalytics.summarize(
                today = today,
                days = rangeDays(_uiState.value.trendRange),
                minutesByDate = loaded.third,
                observedDates = observed,
            )
            val selected = _uiState.value.selectedTrendDate
                ?.takeIf { date -> summary.points.any { it.date == date } }
            _uiState.value = _uiState.value.copy(
                usageGranted = true,
                todayApps = loaded.first,
                todayTotalMs = loaded.first.sumOf { it.totalMs },
                trendSummary = summary,
                selectedTrendDate = selected,
            )
            StillMindWidgetUpdater.requestUpdate(context)
        }
    }

    fun setTrendRange(range: ScreenTimeRange) {
        val current = _uiState.value
        if (current.trendRange == range) return
        val today = LocalDate.now()
        val minutes = container.screenTimeHistory.snapshot()
        val summary = if (current.usageGranted) {
            ScreenTimeAnalytics.summarize(
                today = today,
                days = rangeDays(range),
                minutesByDate = minutes,
                observedDates = minutes.keys,
            )
        } else {
            null
        }
        _uiState.value = current.copy(
            trendRange = range,
            trendSummary = summary,
            selectedTrendDate = null,
        )
    }

    fun selectTrendDay(date: LocalDate?) {
        _uiState.value = _uiState.value.copy(selectedTrendDate = date)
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
                checkIn == null -> AppLocale.wrap(context).getString(R.string.checkin_none_short)
                checkIn.keptRules -> AppLocale.wrap(context).getString(R.string.checkin_kept_short)
                else -> AppLocale.wrap(context).getString(R.string.checkin_slipped_short)
            }
            val fallbackStatus = when {
                checkIn == null -> AppLocale.wrap(context).getString(R.string.review_fallback_none)
                checkIn.keptRules -> AppLocale.wrap(context).getString(R.string.review_fallback_kept)
                else -> AppLocale.wrap(context).getString(R.string.review_fallback_slipped)
            }
            val facts = reviewFacts()
            val fallback = EveningReviewCopy.fallback(
                baseFallback = AppLocale.wrap(context).getString(R.string.review_fallback, totalLabel, fallbackStatus),
                triggerFallback = EveningReviewCopy.triggerFallback(
                    template = AppLocale.wrap(context).getString(R.string.review_fallback_triggers),
                    facts = facts,
                    suggestion = triggerSuggestion(),
                    noneLabel = AppLocale.wrap(context).getString(R.string.ai_none),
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
            val none = AppLocale.wrap(context).getString(R.string.ai_none)
            val top = _uiState.value.todayApps.take(5).joinToString { "${it.label} ${formatDuration(it.totalMs)}" }
                .ifBlank { none }
            val limited = _uiState.value.todayApps.filter { it.limited }
                .joinToString { "${it.label} ${formatDuration(it.totalMs)}" }
                .ifBlank { none }
            val result = container.openAiClient.complete(
                systemPrompt = AppLocale.wrap(context).getString(R.string.ai_system_review),
                userPrompt = EveningReviewCopy.userPrompt(
                    basePrompt = AppLocale.wrap(context).getString(
                        R.string.ai_user_review,
                        totalLabel,
                        top,
                        limited,
                        checkInLabel,
                    ),
                    triggerSection = EveningReviewCopy.triggerSection(
                        withTriggersTemplate = AppLocale.wrap(context).getString(R.string.ai_user_review_triggers),
                        withoutTriggers = AppLocale.wrap(context).getString(R.string.ai_user_review_triggers_none),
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

    fun generateWeeklyReport() {
        _uiState.value = _uiState.value.copy(weeklyReportLoading = true)
        viewModelScope.launch {
            snapshotBehaviorToday()
            val facts = weeklyFacts()
            val fallback = WeeklyReportCopy.fallback(facts, weeklyTemplates())
            if (AiFallback.shouldUseDemo(container.apiKeyStore.getApiKey())) {
                persistWeeklyReport(fallback, fromAi = false)
                return@launch
            }
            val result = container.openAiClient.complete(
                systemPrompt = AppLocale.wrap(context).getString(R.string.ai_system_weekly),
                userPrompt = WeeklyReportCopy.userPrompt(
                    template = AppLocale.wrap(context).getString(R.string.ai_user_weekly),
                    facts = facts,
                    noneLabel = AppLocale.wrap(context).getString(R.string.ai_none),
                ),
            )
            persistWeeklyReport(
                text = (result as? AiCallResult.Success)?.text ?: fallback,
                fromAi = result is AiCallResult.Success,
            )
        }
    }

    fun formatDuration(totalMs: Long): String {
        val (hours, minutes) = ScreenTimeFormatter.hoursAndMinutes(totalMs)
        return formatHoursMinutes(hours, minutes)
    }

    fun formatMinutes(totalMinutes: Int): String {
        val (hours, minutes) = ScreenTimeFormatter.hoursAndMinutesFromMinutes(totalMinutes)
        return formatHoursMinutes(hours, minutes)
    }

    fun formatTrendDate(date: LocalDate): String {
        val formatter = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)
            .withLocale(AppLocale.wrap(context).resources.configuration.locales[0])
        return date.format(formatter)
    }

    fun formatGeneratedAt(epochMs: Long): String {
        if (epochMs <= 0L) return ""
        val formatter = DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT)
            .withLocale(AppLocale.wrap(context).resources.configuration.locales[0])
        return Instant.ofEpochMilli(epochMs).atZone(ZoneId.systemDefault()).format(formatter)
    }

    fun selectedTrendPoint(): DailyScreenTimePoint? {
        val selected = _uiState.value.selectedTrendDate ?: return null
        return _uiState.value.trendSummary?.points?.firstOrNull { it.date == selected }
    }

    private fun persistWeeklyReport(text: String, fromAi: Boolean) {
        val stored = container.weeklyReportRepository.save(text, fromAi)
        _uiState.value = _uiState.value.copy(
            weeklyReportLoading = false,
            weeklyReportText = stored.text,
            weeklyReportFromAi = stored.fromAi,
            weeklyReportGeneratedAt = stored.generatedAtEpochMs,
        )
    }

    private fun applyWeeklyReportSnapshot() {
        val stored = container.weeklyReportRepository.snapshot() ?: return
        _uiState.value = _uiState.value.copy(
            weeklyReportText = stored.text,
            weeklyReportFromAi = stored.fromAi,
            weeklyReportGeneratedAt = stored.generatedAtEpochMs,
        )
    }

    private suspend fun weeklyFacts(): WeeklyReportFacts {
        val none = AppLocale.wrap(context).getString(R.string.ai_none)
        val today = LocalDate.now()
        val granted = PermissionStatus.hasUsageAccess(context)
        val minutes = if (granted) {
            withContext(Dispatchers.IO) {
                val live = container.usageStatsReader.lastNDaysMinutes(ScreenTimeAnalytics.DAYS_14)
                container.screenTimeHistory.mergeLive(live)
            }
        } else {
            container.screenTimeHistory.snapshot()
        }
        val observed = minutes.keys
        val week = ScreenTimeAnalytics.summarize(
            today = today,
            days = ScreenTimeAnalytics.DAYS_7,
            minutesByDate = minutes,
            observedDates = observed,
        )
        val topApps = if (granted) {
            withContext(Dispatchers.IO) {
                container.usageStatsReader.lastSevenDaysByApp().take(5)
                    .joinToString { "${it.label} ${formatDuration(it.totalMs)}" }
            }.ifBlank { none }
        } else {
            none
        }
        val behavior = container.dailyBehaviorHistory.last7Days()
        val triggers = container.triggerLogRepository.analyticsLast7Days()
        val trendLabel = formatDelta(week.deltaPercent)
        val screenAvailable = granted || week.totalMinutes > 0
        val leisure = LeisurePlanLogic.lastSevenDaysSummary(
            blocks = container.leisurePlanRepository.snapshot().weeklyBlocks,
            today = today,
        )
        val season = LeisureSeasonLogic.current(today)
        val goals = LeisurePlanLogic.planFor(container.leisurePlanRepository.snapshot(), season.id).goals
        val goalSummary = goals.joinToString { goal ->
            val count = leisure.perGoalCompleted[goal.id] ?: 0
            AppLocale.wrap(context).getString(R.string.weekly_leisure_goal_count, goal.title, count)
        }
        return WeeklyReportFacts(
            totalLabel = formatMinutes(week.totalMinutes),
            averageLabel = formatMinutes(week.averageMinutes),
            trendLabel = trendLabel,
            topAppsLabel = topApps,
            pauseClosed = behavior.pauseClosed,
            pauseContinued = behavior.pauseContinued,
            alternativesCompleted = behavior.alternativesCompleted,
            topTriggerLabel = triggers.topTrigger?.let { triggerLabel(context, it) },
            peakTimeLabel = triggers.peakTimeOfDay?.let { timeOfDayLabel(context, it) },
            screenTimeAvailable = screenAvailable,
            trendDeltaPercent = week.deltaPercent,
            leisurePlanned = leisure.planned,
            leisureCompleted = leisure.completed,
            leisureGoalSummary = goalSummary,
        )
    }

    private fun weeklyTemplates(): WeeklyReportTemplates = WeeklyReportTemplates(
        improvedDown = AppLocale.wrap(context).getString(R.string.weekly_fallback_improved_down),
        improvedUp = AppLocale.wrap(context).getString(R.string.weekly_fallback_improved_up),
        improvedFlat = AppLocale.wrap(context).getString(R.string.weekly_fallback_improved_flat),
        improvedUnknown = AppLocale.wrap(context).getString(R.string.weekly_fallback_improved_unknown),
        improvedNoScreen = AppLocale.wrap(context).getString(R.string.weekly_fallback_improved_no_screen),
        patternWithTrigger = AppLocale.wrap(context).getString(R.string.weekly_fallback_pattern_trigger),
        patternWithoutTrigger = AppLocale.wrap(context).getString(R.string.weekly_fallback_pattern_no_trigger),
        focus = AppLocale.wrap(context).getString(R.string.weekly_fallback_focus),
        leisure = AppLocale.wrap(context).getString(R.string.weekly_fallback_leisure),
        leisureNone = AppLocale.wrap(context).getString(R.string.weekly_fallback_leisure_none),
        noneLabel = AppLocale.wrap(context).getString(R.string.ai_none),
    )

    private fun snapshotBehaviorToday() {
        val pause = container.pauseSessionManager.snapshot()
        val today = LocalDate.now()
        if (pause.countersDate.isNotBlank()) {
            runCatching { LocalDate.parse(pause.countersDate) }.getOrNull()?.let { date ->
                container.dailyBehaviorHistory.recordPause(date, pause.preventedCount, pause.continuedCount)
            }
        } else {
            container.dailyBehaviorHistory.recordPause(today, pause.preventedCount, pause.continuedCount)
        }
        val alternatives = container.offlineAlternativesStore.snapshot()
        if (alternatives.completionsDate.isNotBlank()) {
            runCatching { LocalDate.parse(alternatives.completionsDate) }.getOrNull()?.let { date ->
                container.dailyBehaviorHistory.recordAlternatives(date, alternatives.todayCompleted)
            }
        }
    }

    private fun formatHoursMinutes(hours: Int, minutes: Int): String {
        return if (hours > 0) {
            AppLocale.wrap(context).getString(R.string.screen_hours_minutes, hours, minutes)
        } else {
            AppLocale.wrap(context).getString(R.string.screen_minutes_only, minutes)
        }
    }

    private fun formatDelta(deltaPercent: Int?): String {
        if (deltaPercent == null) return AppLocale.wrap(context).getString(R.string.screen_trends_delta_unavailable)
        val signed = if (deltaPercent > 0) "+$deltaPercent" else deltaPercent.toString()
        return AppLocale.wrap(context).getString(R.string.screen_trends_delta, signed)
    }

    private fun rangeDays(range: ScreenTimeRange): Int = when (range) {
        ScreenTimeRange.DAYS_7 -> ScreenTimeAnalytics.DAYS_7
        ScreenTimeRange.DAYS_30 -> ScreenTimeAnalytics.DAYS_30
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
        val none = AppLocale.wrap(context).getString(R.string.ai_none)
        val breakdownSource = if (today.total > 0) today else week
        return TriggerReviewFacts(
            todayCount = today.total,
            todayBreakdown = EveningReviewCopy.formatBreakdown(
                counts = breakdownSource.counts,
                labelFor = { triggerLabel(context, it) },
                itemTemplate = AppLocale.wrap(context).getString(R.string.trigger_breakdown_item),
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
            AppLocale.wrap(context).getString(triggerSuggestionRes(top))
        } else {
            AppLocale.wrap(context).getString(R.string.review_suggestion_generic)
        }
    }
}
