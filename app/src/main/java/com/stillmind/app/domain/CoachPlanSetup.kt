package com.stillmind.app.domain

import java.time.DayOfWeek
import java.time.LocalDate

data class PlanSetupApplyResult(
    val applied: Boolean,
    val messageKey: String,
)

object CoachPlanSetup {
    fun apply(
        suggestion: CoachSuggestion,
        repository: LeisurePlanRepository,
        today: LocalDate,
        season: LeisureSeasonId = LeisureSeasonLogic.idFor(today),
    ): PlanSetupApplyResult {
        return when (val payload = suggestion.payload) {
            is CoachSuggestionPayload.SeasonalGoal -> applyGoal(payload, repository, season)
            is CoachSuggestionPayload.Strategy -> applyStrategy(payload, repository, season)
            is CoachSuggestionPayload.WeeklyBlock -> applyBlock(payload, repository, today, season)
            else -> PlanSetupApplyResult(applied = false, messageKey = "unsupported")
        }
    }

    fun fallbackSuggestions(
        copy: CoachFallbackCopy,
        alternativeTitles: List<String>,
        today: LocalDate,
        existingGoalCount: Int,
        idFactory: () -> String,
    ): List<CoachSuggestion> {
        val titles = (copy.defaultGoalTitles + alternativeTitles)
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
        val remaining = (LeisurePlanLogic.MAX_GOALS - existingGoalCount).coerceAtLeast(0)
        val goals = titles.take(remaining.coerceAtMost(2).coerceAtLeast(if (existingGoalCount == 0) 2 else 0))
            .mapIndexed { index, title ->
                val strategy = copy.defaultStrategies.getOrElse(index) { copy.defaultStrategies.firstOrNull().orEmpty() }
                    .ifBlank { title }
                CoachSuggestion(
                    id = idFactory(),
                    type = CoachSuggestionType.ADD_SEASONAL_GOAL,
                    label = title,
                    payload = CoachSuggestionPayload.SeasonalGoal(
                        title = title,
                        description = "",
                        strategies = listOf(strategy),
                        targetCount = 8,
                    ),
                )
            }
        val weekStart = LeisurePlanLogic.weekStart(today)
        val activity = alternativeTitles.firstOrNull { it.isNotBlank() }
            ?: copy.defaultStrategies.firstOrNull()
            ?: titles.firstOrNull()
            ?: "Walk"
        val blockDate = weekStart.plusDays(((today.dayOfWeek.value % 7).coerceAtLeast(1)).toLong()).let { candidate ->
            if (candidate.isBefore(today)) today else candidate
        }
        val block = CoachSuggestion(
            id = idFactory(),
            type = CoachSuggestionType.ADD_WEEKLY_BLOCK,
            label = "${blockDate.dayOfWeek.name.take(3)} 18:00 $activity",
            payload = CoachSuggestionPayload.WeeklyBlock(
                day = dayToken(blockDate.dayOfWeek),
                start = "18:00",
                durationMinutes = 45,
                activity = LeisurePlanLogic.normalizeActivity(activity),
                goalTitle = goals.firstOrNull()?.payload.let { payload ->
                    (payload as? CoachSuggestionPayload.SeasonalGoal)?.title
                },
            ),
        )
        return goals + block
    }

    fun resolveDate(day: String, today: LocalDate): LocalDate? {
        val weekStart = LeisurePlanLogic.weekStart(today)
        val mapped = when (day.trim().uppercase()) {
            "MON", "MONDAY", "1" -> DayOfWeek.MONDAY
            "TUE", "TUESDAY", "2" -> DayOfWeek.TUESDAY
            "WED", "WEDNESDAY", "3" -> DayOfWeek.WEDNESDAY
            "THU", "THURSDAY", "4" -> DayOfWeek.THURSDAY
            "FRI", "FRIDAY", "5" -> DayOfWeek.FRIDAY
            "SAT", "SATURDAY", "6" -> DayOfWeek.SATURDAY
            "SUN", "SUNDAY", "7" -> DayOfWeek.SUNDAY
            else -> null
        } ?: return runCatching { LocalDate.parse(day.trim()) }.getOrNull()
        return LeisurePlanLogic.weekDates(weekStart).first { it.dayOfWeek == mapped }
    }

    private fun applyGoal(
        payload: CoachSuggestionPayload.SeasonalGoal,
        repository: LeisurePlanRepository,
        season: LeisureSeasonId,
    ): PlanSetupApplyResult {
        val added = repository.addGoal(
            season = season,
            title = payload.title,
            description = payload.description,
            strategies = payload.strategies,
            targetCount = payload.targetCount,
            progressMode = if (payload.strategies.isNotEmpty()) {
                GoalProgressMode.FROM_WEEKLY_BLOCKS
            } else {
                GoalProgressMode.MANUAL
            },
        )
        return PlanSetupApplyResult(
            applied = added != null,
            messageKey = if (added != null) "goal" else "goal_limit",
        )
    }

    private fun applyStrategy(
        payload: CoachSuggestionPayload.Strategy,
        repository: LeisurePlanRepository,
        season: LeisureSeasonId,
    ): PlanSetupApplyResult {
        val plan = repository.seasonalPlan(season)
        val goal = matchGoal(payload.goalTitle, plan.goals) ?: return PlanSetupApplyResult(false, "missing_goal")
        val added = repository.addStrategy(season, goal.id, payload.strategy)
        return PlanSetupApplyResult(added, if (added) "strategy" else "strategy_failed")
    }

    private fun applyBlock(
        payload: CoachSuggestionPayload.WeeklyBlock,
        repository: LeisurePlanRepository,
        today: LocalDate,
        season: LeisureSeasonId,
    ): PlanSetupApplyResult {
        val date = resolveDate(payload.day, today) ?: return PlanSetupApplyResult(false, "bad_day")
        val time = LeisurePlanLogic.parseTime(payload.start) ?: return PlanSetupApplyResult(false, "bad_time")
        val goals = repository.seasonalPlan(season).goals
        val goalId = payload.goalTitle?.let { matchGoal(it, goals)?.id }
        val added = repository.addBlock(
            date = date,
            startHour = time.hour,
            startMinute = time.minute,
            durationMinutes = payload.durationMinutes,
            activity = payload.activity,
            goalId = goalId,
        )
        return PlanSetupApplyResult(added != null, if (added != null) "block" else "block_failed")
    }

    private fun matchGoal(title: String, goals: List<SeasonalGoal>): SeasonalGoal? {
        val needle = title.trim()
        if (needle.isEmpty()) return null
        goals.firstOrNull { it.id == needle }?.let { return it }
        goals.firstOrNull { it.title.equals(needle, ignoreCase = true) }?.let { return it }
        return goals.firstOrNull { it.title.contains(needle, ignoreCase = true) }
    }

    private fun dayToken(day: DayOfWeek): String = when (day) {
        DayOfWeek.MONDAY -> "MON"
        DayOfWeek.TUESDAY -> "TUE"
        DayOfWeek.WEDNESDAY -> "WED"
        DayOfWeek.THURSDAY -> "THU"
        DayOfWeek.FRIDAY -> "FRI"
        DayOfWeek.SATURDAY -> "SAT"
        DayOfWeek.SUNDAY -> "SUN"
    }
}
