package com.stillmind.app.ui.plan

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.stillmind.app.AppContainer
import com.stillmind.app.R
import com.stillmind.app.data.remote.AiCallResult
import com.stillmind.app.domain.AiFallback
import com.stillmind.app.domain.DraftLeisureBlock
import com.stillmind.app.domain.GoalProgress
import com.stillmind.app.domain.GoalProgressMode
import com.stillmind.app.domain.LeisurePlanLogic
import com.stillmind.app.domain.LeisureSeasonId
import com.stillmind.app.domain.LeisureSeasonKind
import com.stillmind.app.domain.LeisureSeasonLogic
import com.stillmind.app.domain.LeisureSeasonReviewCopy
import com.stillmind.app.domain.LeisureSeasonReviewTemplates
import com.stillmind.app.domain.LeisureSeasonWindow
import com.stillmind.app.domain.LeisureWeekDraft
import com.stillmind.app.domain.LeisureWeekDraftTemplates
import com.stillmind.app.domain.SeasonalGoal
import com.stillmind.app.domain.SeasonalPlan
import com.stillmind.app.domain.WeeklyLeisureBlock
import com.stillmind.app.domain.WeeklyPlanReminderSettings
import com.stillmind.app.domain.WeeklyPlanSummary
import com.stillmind.app.ui.challenge.alternativeTitle
import com.stillmind.app.util.AppLocale
import com.stillmind.app.widget.StillMindWidgetUpdater
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

enum class PlanSection {
    SEASON,
    WEEK,
}

data class PlanUiState(
    val section: PlanSection = PlanSection.SEASON,
    val today: LocalDate = LocalDate.now(),
    val viewingNextSeason: Boolean = false,
    val currentSeason: LeisureSeasonWindow = LeisureSeasonLogic.current(LocalDate.now()),
    val selectedSeason: LeisureSeasonWindow = LeisureSeasonLogic.current(LocalDate.now()),
    val seasonalPlan: SeasonalPlan = SeasonalPlan(LeisureSeasonLogic.current(LocalDate.now()).id),
    val goalProgress: Map<String, GoalProgress> = emptyMap(),
    val weekOffset: Int = 0,
    val weekStart: LocalDate = LeisurePlanLogic.weekStart(LocalDate.now()),
    val weekBlocks: List<WeeklyLeisureBlock> = emptyList(),
    val weekSummary: WeeklyPlanSummary = WeeklyPlanSummary(0, 0, emptyMap()),
    val reminder: WeeklyPlanReminderSettings = WeeklyPlanReminderSettings(),
    val alternatives: List<Pair<String, String>> = emptyList(),
    val reviewLoading: Boolean = false,
    val draftLoading: Boolean = false,
    val draftPreview: List<DraftLeisureBlock> = emptyList(),
    val draftFromAi: Boolean = false,
    val message: String? = null,
)

class PlanViewModel(
    private val container: AppContainer,
    private val context: Context,
) : ViewModel() {
    private val extra = MutableStateFlow(PlanExtras())

    val uiState: StateFlow<PlanUiState> = combine(
        container.leisurePlanRepository.state,
        extra,
        container.offlineAlternativesStore.state,
    ) { planState, extras, _ ->
        val today = LocalDate.now()
        val currentSeason = LeisureSeasonLogic.current(today)
        val selectedSeason = if (extras.viewingNextSeason) LeisureSeasonLogic.next(today) else currentSeason
        val seasonalPlan = LeisurePlanLogic.planFor(planState, selectedSeason.id)
        val weekStart = LeisurePlanLogic.weekStart(today).plusWeeks(extras.weekOffset.toLong())
        val weekBlocks = LeisurePlanLogic.blocksInWeek(planState.weeklyBlocks, weekStart)
        val progress = seasonalPlan.goals.associate { goal ->
            goal.id to LeisurePlanLogic.goalProgress(goal, planState.weeklyBlocks, selectedSeason)
        }
        PlanUiState(
            section = extras.section,
            today = today,
            viewingNextSeason = extras.viewingNextSeason,
            currentSeason = currentSeason,
            selectedSeason = selectedSeason,
            seasonalPlan = seasonalPlan,
            goalProgress = progress,
            weekOffset = extras.weekOffset,
            weekStart = weekStart,
            weekBlocks = weekBlocks,
            weekSummary = LeisurePlanLogic.weeklySummary(planState.weeklyBlocks, weekStart),
            reminder = planState.reminder,
            alternatives = container.offlineAlternativesStore.visibleAlternatives().map { item ->
                item.id to alternativeTitle(context, item)
            },
            reviewLoading = extras.reviewLoading,
            draftLoading = extras.draftLoading,
            draftPreview = extras.draftPreview,
            draftFromAi = extras.draftFromAi,
            message = extras.message,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = PlanUiState(),
    )

    fun setSection(section: PlanSection) {
        extra.value = extra.value.copy(section = section)
    }

    fun showCurrentSeason() {
        extra.value = extra.value.copy(viewingNextSeason = false)
    }

    fun showNextSeason() {
        extra.value = extra.value.copy(viewingNextSeason = true)
    }

    fun showCurrentWeek() {
        extra.value = extra.value.copy(weekOffset = 0)
    }

    fun showNextWeek() {
        extra.value = extra.value.copy(weekOffset = 1)
    }

    fun addGoal(
        title: String,
        description: String,
        targetCount: Int?,
        progressMode: GoalProgressMode,
    ): Boolean {
        val added = container.leisurePlanRepository.addGoal(
            season = selectedSeasonId(),
            title = title,
            description = description,
            targetCount = targetCount,
            progressMode = progressMode,
        )
        if (added == null) {
            extra.value = extra.value.copy(message = localized(R.string.plan_goal_limit))
            return false
        }
        refreshWidget()
        return true
    }

    fun updateGoal(
        id: String,
        title: String,
        description: String,
        strategies: List<String>,
        targetCount: Int?,
        progressMode: GoalProgressMode,
        manualProgress: Int,
    ): Boolean {
        val updated = container.leisurePlanRepository.updateGoal(
            season = selectedSeasonId(),
            id = id,
            title = title,
            description = description,
            strategies = strategies,
            targetCount = targetCount,
            progressMode = progressMode,
            manualProgress = manualProgress,
        )
        if (updated) refreshWidget()
        return updated
    }

    fun deleteGoal(id: String) {
        container.leisurePlanRepository.deleteGoal(selectedSeasonId(), id)
        refreshWidget()
    }

    fun addStrategy(goalId: String, strategy: String) {
        container.leisurePlanRepository.addStrategy(selectedSeasonId(), goalId, strategy)
    }

    fun updateStrategy(goalId: String, index: Int, strategy: String) {
        container.leisurePlanRepository.updateStrategy(selectedSeasonId(), goalId, index, strategy)
    }

    fun deleteStrategy(goalId: String, index: Int) {
        container.leisurePlanRepository.deleteStrategy(selectedSeasonId(), goalId, index)
    }

    fun bumpManualProgress(goal: SeasonalGoal, delta: Int) {
        val next = (goal.manualProgress + delta).coerceAtLeast(0)
        container.leisurePlanRepository.setManualProgress(selectedSeasonId(), goal.id, next)
    }

    fun addBlock(
        date: LocalDate,
        startHour: Int,
        startMinute: Int,
        durationMinutes: Int?,
        activity: String,
        goalId: String?,
    ): Boolean {
        val added = container.leisurePlanRepository.addBlock(
            date = date,
            startHour = startHour,
            startMinute = startMinute,
            durationMinutes = durationMinutes,
            activity = activity,
            goalId = goalId,
        )
        if (added != null) refreshWidget()
        return added != null
    }

    fun updateBlock(
        id: String,
        date: LocalDate,
        startHour: Int,
        startMinute: Int,
        durationMinutes: Int?,
        activity: String,
        goalId: String?,
    ): Boolean {
        val updated = container.leisurePlanRepository.updateBlock(
            id = id,
            date = date,
            startHour = startHour,
            startMinute = startMinute,
            durationMinutes = durationMinutes,
            activity = activity,
            goalId = goalId,
        )
        if (updated) refreshWidget()
        return updated
    }

    fun deleteBlock(id: String) {
        container.leisurePlanRepository.deleteBlock(id)
        refreshWidget()
    }

    fun setBlockCompleted(id: String, completed: Boolean) {
        container.leisurePlanRepository.setBlockCompleted(id, completed)
        refreshWidget()
    }

    fun setReminderEnabled(enabled: Boolean) {
        val current = container.leisurePlanRepository.snapshot().reminder
        container.leisurePlanRepository.setReminder(enabled, current.dayOfWeek, current.hour, current.minute)
        container.weeklyPlanScheduler.reschedule()
    }

    fun setReminderDay(day: DayOfWeek) {
        val current = container.leisurePlanRepository.snapshot().reminder
        container.leisurePlanRepository.setReminder(current.enabled, day, current.hour, current.minute)
        container.weeklyPlanScheduler.reschedule()
    }

    fun setReminderTime(hour: Int, minute: Int) {
        val current = container.leisurePlanRepository.snapshot().reminder
        container.leisurePlanRepository.setReminder(current.enabled, current.dayOfWeek, hour, minute)
        container.weeklyPlanScheduler.reschedule()
    }

    fun reviewSeason() {
        extra.value = extra.value.copy(reviewLoading = true)
        viewModelScope.launch {
            val today = LocalDate.now()
            val season = if (extra.value.viewingNextSeason) {
                LeisureSeasonLogic.next(today)
            } else {
                LeisureSeasonLogic.current(today)
            }
            val snapshot = container.leisurePlanRepository.snapshot()
            val plan = LeisurePlanLogic.planFor(snapshot, season.id)
            val fallback = LeisureSeasonReviewCopy.fallback(
                plan = plan,
                blocks = snapshot.weeklyBlocks,
                season = season,
                templates = reviewTemplates(),
            )
            if (AiFallback.shouldUseDemo(container.apiKeyStore.getApiKey())) {
                container.leisurePlanRepository.saveReview(season.id, fallback, fromAi = false)
                extra.value = extra.value.copy(reviewLoading = false)
                return@launch
            }
            val none = localized(R.string.ai_none)
            val result = container.openAiClient.complete(
                systemPrompt = localized(R.string.ai_system_season_review),
                userPrompt = LeisureSeasonReviewCopy.userPrompt(
                    template = localized(R.string.ai_user_season_review),
                    seasonLabel = seasonTitle(season.id),
                    goalsSummary = LeisureSeasonReviewCopy.goalsSummary(
                        plan = plan,
                        blocks = snapshot.weeklyBlocks,
                        season = season,
                        lineTemplate = localized(R.string.ai_user_season_review_goal),
                        noneLabel = none,
                    ),
                    noneLabel = none,
                ),
            )
            container.leisurePlanRepository.saveReview(
                season = season.id,
                text = (result as? AiCallResult.Success)?.text ?: fallback,
                fromAi = result is AiCallResult.Success,
            )
            extra.value = extra.value.copy(reviewLoading = false)
        }
    }

    fun draftWeek() {
        extra.value = extra.value.copy(draftLoading = true, draftPreview = emptyList())
        viewModelScope.launch {
            val today = LocalDate.now()
            val weekStart = LeisurePlanLogic.weekStart(today).plusWeeks(extra.value.weekOffset.toLong())
            val season = LeisureSeasonLogic.current(today)
            val snapshot = container.leisurePlanRepository.snapshot()
            val goals = LeisurePlanLogic.planFor(snapshot, season.id).goals
            val alternatives = container.offlineAlternativesStore.visibleAlternatives().map { alternativeTitle(context, it) }
            val fallback = LeisureWeekDraft.fallback(
                weekStart = weekStart,
                goals = goals,
                alternativeTitles = alternatives,
                templates = LeisureWeekDraftTemplates(
                    eveningFallbackActivity = localized(R.string.plan_draft_fallback_evening),
                    weekendFallbackActivity = localized(R.string.plan_draft_fallback_weekend),
                ),
            )
            if (AiFallback.shouldUseDemo(container.apiKeyStore.getApiKey())) {
                extra.value = extra.value.copy(
                    draftLoading = false,
                    draftPreview = fallback,
                    draftFromAi = false,
                )
                return@launch
            }
            val none = localized(R.string.ai_none)
            val result = container.openAiClient.complete(
                systemPrompt = localized(R.string.ai_system_week_draft),
                userPrompt = LeisureWeekDraft.userPrompt(
                    template = localized(R.string.ai_user_week_draft),
                    weekStart = weekStart,
                    goals = goals,
                    alternativeTitles = alternatives,
                    noneLabel = none,
                ),
            )
            val parsed = (result as? AiCallResult.Success)?.text?.let {
                LeisureWeekDraft.parseAiDraft(it, weekStart, goals)
            }.orEmpty()
            extra.value = extra.value.copy(
                draftLoading = false,
                draftPreview = parsed.ifEmpty { fallback },
                draftFromAi = parsed.isNotEmpty() && result is AiCallResult.Success,
            )
        }
    }

    fun toggleDraft(index: Int) {
        val current = extra.value.draftPreview
        if (index !in current.indices) return
        extra.value = extra.value.copy(
            draftPreview = current.mapIndexed { i, block ->
                if (i == index) block.copy(selected = !block.selected) else block
            },
        )
    }

    fun acceptAllDrafts() {
        extra.value = extra.value.copy(draftPreview = extra.value.draftPreview.map { it.copy(selected = true) })
        acceptSelectedDrafts()
    }

    fun acceptSelectedDrafts() {
        val added = container.leisurePlanRepository.addDraftBlocks(extra.value.draftPreview)
        extra.value = extra.value.copy(draftPreview = emptyList(), draftFromAi = false)
        if (added > 0) refreshWidget()
    }

    fun dismissDrafts() {
        extra.value = extra.value.copy(draftPreview = emptyList(), draftFromAi = false)
    }

    fun consumeMessage() {
        extra.value = extra.value.copy(message = null)
    }

    fun seasonTitle(id: LeisureSeasonId): String {
        val res = when (id.kind) {
            LeisureSeasonKind.WINTER_SPRING -> R.string.plan_season_winter_spring
            LeisureSeasonKind.SUMMER -> R.string.plan_season_summer
            LeisureSeasonKind.FALL -> R.string.plan_season_fall
        }
        return localized(res, id.year)
    }

    fun formatDate(date: LocalDate): String {
        val formatter = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)
            .withLocale(AppLocale.wrap(context).resources.configuration.locales[0])
        return date.format(formatter)
    }

    fun formatDay(date: LocalDate): String {
        val formatter = DateTimeFormatter.ofPattern("EEE d")
            .withLocale(AppLocale.wrap(context).resources.configuration.locales[0])
        return date.format(formatter)
    }

    fun currentSeasonGoals(): List<SeasonalGoal> {
        val today = LocalDate.now()
        val season = LeisureSeasonLogic.current(today)
        return LeisurePlanLogic.planFor(container.leisurePlanRepository.snapshot(), season.id).goals
    }

    private fun selectedSeasonId(): LeisureSeasonId {
        val today = LocalDate.now()
        return if (extra.value.viewingNextSeason) {
            LeisureSeasonLogic.next(today).id
        } else {
            LeisureSeasonLogic.current(today).id
        }
    }

    private fun reviewTemplates() = LeisureSeasonReviewTemplates(
        header = localized(R.string.plan_review_fallback_header),
        goalLine = localized(R.string.plan_review_fallback_goal),
        goalLineNoTarget = localized(R.string.plan_review_fallback_goal_no_target),
        empty = localized(R.string.plan_review_fallback_empty),
        suggestion = localized(R.string.plan_review_fallback_suggestion),
        noneLabel = localized(R.string.ai_none),
    )

    private fun refreshWidget() {
        StillMindWidgetUpdater.requestUpdate(context)
    }

    private fun localized(res: Int, vararg args: Any): String {
        val wrapped = AppLocale.wrap(context)
        return if (args.isEmpty()) wrapped.getString(res) else wrapped.getString(res, *args)
    }

    private data class PlanExtras(
        val section: PlanSection = PlanSection.SEASON,
        val viewingNextSeason: Boolean = false,
        val weekOffset: Int = 0,
        val reviewLoading: Boolean = false,
        val draftLoading: Boolean = false,
        val draftPreview: List<DraftLeisureBlock> = emptyList(),
        val draftFromAi: Boolean = false,
        val message: String? = null,
    )
}
