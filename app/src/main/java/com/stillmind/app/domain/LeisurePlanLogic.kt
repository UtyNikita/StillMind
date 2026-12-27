package com.stillmind.app.domain

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.temporal.TemporalAdjusters

object LeisurePlanLogic {
    const val MIN_GOALS_HINT = 2
    const val MAX_GOALS = 4
    const val MAX_TITLE_LENGTH = 80
    const val MAX_DESCRIPTION_LENGTH = 240
    const val MAX_STRATEGY_LENGTH = 120
    const val MAX_ACTIVITY_LENGTH = 80
    const val MAX_TARGET = 999
    const val MAX_DURATION_MINUTES = 12 * 60

    fun normalizeTitle(raw: String): String = raw.trim().take(MAX_TITLE_LENGTH)

    fun normalizeDescription(raw: String): String = raw.trim().take(MAX_DESCRIPTION_LENGTH)

    fun normalizeStrategy(raw: String): String = raw.trim().take(MAX_STRATEGY_LENGTH)

    fun normalizeActivity(raw: String): String = raw.trim().take(MAX_ACTIVITY_LENGTH)

    fun normalizeTarget(raw: Int?): Int? = raw?.takeIf { it in 1..MAX_TARGET }

    fun normalizeDuration(raw: Int?): Int? = raw?.takeIf { it in 1..MAX_DURATION_MINUTES }

    fun normalizeHour(hour: Int): Int = hour.coerceIn(0, 23)

    fun normalizeMinute(minute: Int): Int = minute.coerceIn(0, 59)

    fun planFor(state: LeisurePlanState, season: LeisureSeasonId): SeasonalPlan {
        return state.seasonalPlans.firstOrNull { it.season == season } ?: SeasonalPlan(season = season)
    }

    fun upsertPlan(state: LeisurePlanState, plan: SeasonalPlan): LeisurePlanState {
        val others = state.seasonalPlans.filterNot { it.season == plan.season }
        return state.copy(seasonalPlans = (others + plan).sortedWith(seasonComparator))
    }

    fun addGoal(
        plan: SeasonalPlan,
        id: String,
        title: String,
        description: String = "",
        strategies: List<String> = emptyList(),
        targetCount: Int? = null,
        progressMode: GoalProgressMode = GoalProgressMode.MANUAL,
    ): SeasonalPlan {
        if (plan.goals.size >= MAX_GOALS) return plan
        val normalizedTitle = normalizeTitle(title)
        if (id.isBlank() || normalizedTitle.isEmpty()) return plan
        if (plan.goals.any { it.id == id }) return plan
        val goal = SeasonalGoal(
            id = id,
            title = normalizedTitle,
            description = normalizeDescription(description),
            strategies = strategies.map(::normalizeStrategy).filter { it.isNotEmpty() }.distinct(),
            targetCount = normalizeTarget(targetCount),
            manualProgress = 0,
            progressMode = progressMode,
        )
        return plan.copy(goals = plan.goals + goal)
    }

    fun updateGoal(
        plan: SeasonalPlan,
        id: String,
        title: String,
        description: String,
        strategies: List<String>,
        targetCount: Int?,
        progressMode: GoalProgressMode,
        manualProgress: Int,
    ): SeasonalPlan {
        val normalizedTitle = normalizeTitle(title)
        if (normalizedTitle.isEmpty()) return plan
        val next = plan.goals.map { goal ->
            if (goal.id != id) {
                goal
            } else {
                goal.copy(
                    title = normalizedTitle,
                    description = normalizeDescription(description),
                    strategies = strategies.map(::normalizeStrategy).filter { it.isNotEmpty() }.distinct(),
                    targetCount = normalizeTarget(targetCount),
                    progressMode = progressMode,
                    manualProgress = manualProgress.coerceAtLeast(0),
                )
            }
        }
        return plan.copy(goals = next)
    }

    fun deleteGoal(plan: SeasonalPlan, id: String): SeasonalPlan {
        return plan.copy(goals = plan.goals.filterNot { it.id == id })
    }

    fun addStrategy(plan: SeasonalPlan, goalId: String, strategy: String): SeasonalPlan {
        val normalized = normalizeStrategy(strategy)
        if (normalized.isEmpty()) return plan
        return plan.copy(
            goals = plan.goals.map { goal ->
                if (goal.id != goalId || goal.strategies.contains(normalized)) goal
                else goal.copy(strategies = goal.strategies + normalized)
            },
        )
    }

    fun updateStrategy(plan: SeasonalPlan, goalId: String, index: Int, strategy: String): SeasonalPlan {
        val normalized = normalizeStrategy(strategy)
        if (normalized.isEmpty()) return plan
        return plan.copy(
            goals = plan.goals.map { goal ->
                if (goal.id != goalId || index !in goal.strategies.indices) {
                    goal
                } else {
                    val next = goal.strategies.toMutableList()
                    next[index] = normalized
                    goal.copy(strategies = next.distinct())
                }
            },
        )
    }

    fun deleteStrategy(plan: SeasonalPlan, goalId: String, index: Int): SeasonalPlan {
        return plan.copy(
            goals = plan.goals.map { goal ->
                if (goal.id != goalId || index !in goal.strategies.indices) {
                    goal
                } else {
                    goal.copy(strategies = goal.strategies.filterIndexed { i, _ -> i != index })
                }
            },
        )
    }

    fun setManualProgress(plan: SeasonalPlan, goalId: String, progress: Int): SeasonalPlan {
        return plan.copy(
            goals = plan.goals.map { goal ->
                if (goal.id != goalId) goal else goal.copy(manualProgress = progress.coerceAtLeast(0))
            },
        )
    }

    fun weekStart(date: LocalDate): LocalDate =
        date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))

    fun weekDates(weekStart: LocalDate): List<LocalDate> = (0..6).map { weekStart.plusDays(it.toLong()) }

    fun blocksOn(blocks: List<WeeklyLeisureBlock>, date: LocalDate): List<WeeklyLeisureBlock> {
        return blocks.filter { it.date == date }.sortedWith(blockComparator)
    }

    fun blocksInWeek(blocks: List<WeeklyLeisureBlock>, weekStart: LocalDate): List<WeeklyLeisureBlock> {
        val end = weekStart.plusDays(6)
        return blocks.filter { !it.date.isBefore(weekStart) && !it.date.isAfter(end) }
            .sortedWith(blockComparator)
    }

    fun blocksInRange(
        blocks: List<WeeklyLeisureBlock>,
        start: LocalDate,
        endInclusive: LocalDate,
    ): List<WeeklyLeisureBlock> {
        return blocks.filter { !it.date.isBefore(start) && !it.date.isAfter(endInclusive) }
    }

    fun addBlock(
        blocks: List<WeeklyLeisureBlock>,
        id: String,
        date: LocalDate,
        startHour: Int,
        startMinute: Int,
        durationMinutes: Int?,
        activity: String,
        goalId: String?,
    ): List<WeeklyLeisureBlock> {
        val normalizedActivity = normalizeActivity(activity)
        if (id.isBlank() || normalizedActivity.isEmpty() || blocks.any { it.id == id }) return blocks
        val block = WeeklyLeisureBlock(
            id = id,
            date = date,
            startHour = normalizeHour(startHour),
            startMinute = normalizeMinute(startMinute),
            durationMinutes = normalizeDuration(durationMinutes),
            activity = normalizedActivity,
            goalId = goalId?.takeIf { it.isNotBlank() },
            completed = false,
        )
        return (blocks + block).sortedWith(blockComparator)
    }

    fun updateBlock(
        blocks: List<WeeklyLeisureBlock>,
        id: String,
        date: LocalDate,
        startHour: Int,
        startMinute: Int,
        durationMinutes: Int?,
        activity: String,
        goalId: String?,
    ): List<WeeklyLeisureBlock> {
        val normalizedActivity = normalizeActivity(activity)
        if (normalizedActivity.isEmpty()) return blocks
        return blocks.map { block ->
            if (block.id != id) {
                block
            } else {
                block.copy(
                    date = date,
                    startHour = normalizeHour(startHour),
                    startMinute = normalizeMinute(startMinute),
                    durationMinutes = normalizeDuration(durationMinutes),
                    activity = normalizedActivity,
                    goalId = goalId?.takeIf { it.isNotBlank() },
                )
            }
        }.sortedWith(blockComparator)
    }

    fun deleteBlock(blocks: List<WeeklyLeisureBlock>, id: String): List<WeeklyLeisureBlock> =
        blocks.filterNot { it.id == id }

    fun setBlockCompleted(
        blocks: List<WeeklyLeisureBlock>,
        id: String,
        completed: Boolean,
    ): List<WeeklyLeisureBlock> {
        return blocks.map { block -> if (block.id == id) block.copy(completed = completed) else block }
    }

    fun clearGoalLinks(blocks: List<WeeklyLeisureBlock>, goalId: String): List<WeeklyLeisureBlock> {
        return blocks.map { block -> if (block.goalId == goalId) block.copy(goalId = null) else block }
    }

    fun goalProgress(
        goal: SeasonalGoal,
        blocks: List<WeeklyLeisureBlock>,
        season: LeisureSeasonWindow,
    ): GoalProgress {
        val linkedCompleted = blocks.count { block ->
            block.completed && block.goalId == goal.id && season.contains(block.date)
        }
        val current = when (goal.progressMode) {
            GoalProgressMode.MANUAL -> goal.manualProgress.coerceAtLeast(0)
            GoalProgressMode.FROM_WEEKLY_BLOCKS -> linkedCompleted
        }
        return GoalProgress(
            goalId = goal.id,
            current = current,
            target = goal.targetCount,
            completedLinkedBlocks = linkedCompleted,
        )
    }

    fun weeklySummary(
        blocks: List<WeeklyLeisureBlock>,
        weekStart: LocalDate,
    ): WeeklyPlanSummary {
        val weekBlocks = blocksInWeek(blocks, weekStart)
        val perGoal = weekBlocks
            .filter { it.completed && !it.goalId.isNullOrBlank() }
            .groupingBy { it.goalId!! }
            .eachCount()
        return WeeklyPlanSummary(
            planned = weekBlocks.size,
            completed = weekBlocks.count { it.completed },
            perGoalCompleted = perGoal,
        )
    }

    fun lastSevenDaysSummary(
        blocks: List<WeeklyLeisureBlock>,
        today: LocalDate,
    ): WeeklyPlanSummary {
        val start = today.minusDays(6)
        val window = blocksInRange(blocks, start, today)
        val perGoal = window
            .filter { it.completed && !it.goalId.isNullOrBlank() }
            .groupingBy { it.goalId!! }
            .eachCount()
        return WeeklyPlanSummary(
            planned = window.size,
            completed = window.count { it.completed },
            perGoalCompleted = perGoal,
        )
    }

    fun suggestedBlockToday(
        blocks: List<WeeklyLeisureBlock>,
        now: LocalDateTime,
    ): WeeklyLeisureBlock? {
        val today = now.toLocalDate()
        val open = blocksOn(blocks, today).filterNot { it.completed }
        if (open.isEmpty()) return null
        val currentMinutes = now.toLocalTime().toSecondOfDay() / 60
        val current = open.firstOrNull { block ->
            val start = block.startMinutesOfDay()
            val end = block.endMinutesOfDay() ?: (start + 60).coerceAtMost(24 * 60)
            currentMinutes in start until end
        }
        if (current != null) return current
        val upcoming = open.firstOrNull { it.startMinutesOfDay() >= currentMinutes }
        if (upcoming != null) return upcoming
        return open.lastOrNull()
    }

    fun formatTime(hour: Int, minute: Int): String =
        "%02d:%02d".format(normalizeHour(hour), normalizeMinute(minute))

    fun formatBlockTime(block: WeeklyLeisureBlock): String = formatTime(block.startHour, block.startMinute)

    fun parseTime(raw: String): LocalTime? {
        val parts = raw.trim().split(':')
        if (parts.size != 2) return null
        val hour = parts[0].toIntOrNull() ?: return null
        val minute = parts[1].toIntOrNull() ?: return null
        if (hour !in 0..23 || minute !in 0..59) return null
        return LocalTime.of(hour, minute)
    }

    private val seasonComparator = compareBy<SeasonalPlan> { it.season.year }.thenBy { it.season.kind.ordinal }

    private val blockComparator = compareBy<WeeklyLeisureBlock> { it.date }
        .thenBy { it.startMinutesOfDay() }
        .thenBy { it.activity }
        .thenBy { it.id }
}
