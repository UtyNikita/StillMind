package com.stillmind.app.domain

import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.time.DayOfWeek
import java.time.LocalDate

object LeisurePlanCodec {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun encode(state: LeisurePlanState): String = json.encodeToString(state.toDto())

    fun decode(raw: String?): LeisurePlanState {
        if (raw.isNullOrBlank()) return LeisurePlanState()
        val dto = runCatching { json.decodeFromString<LeisurePlanStateDto>(raw) }.getOrNull()
            ?: return LeisurePlanState()
        return dto.toState()
    }

    private fun LeisurePlanState.toDto(): LeisurePlanStateDto = LeisurePlanStateDto(
        seasonalPlans = seasonalPlans.map { it.toDto() },
        weeklyBlocks = weeklyBlocks.map { it.toDto() },
        reminder = reminder.toDto(),
    )

    private fun LeisurePlanStateDto.toState(): LeisurePlanState = LeisurePlanState(
        seasonalPlans = seasonalPlans.mapNotNull { it.toPlan() },
        weeklyBlocks = weeklyBlocks.mapNotNull { it.toBlock() }.sortedWith(
            compareBy<WeeklyLeisureBlock> { it.date }.thenBy { it.startMinutesOfDay() }.thenBy { it.id },
        ),
        reminder = reminder.toSettings(),
    )

    private fun SeasonalPlan.toDto(): SeasonalPlanDto = SeasonalPlanDto(
        seasonKey = season.key,
        goals = goals.map { it.toDto() },
        reviewText = reviewText,
        reviewFromAi = reviewFromAi,
        reviewGeneratedAtEpochMs = reviewGeneratedAtEpochMs,
    )

    private fun SeasonalPlanDto.toPlan(): SeasonalPlan? {
        val season = LeisureSeasonId.parse(seasonKey) ?: return null
        return SeasonalPlan(
            season = season,
            goals = goals.mapNotNull { it.toGoal() }.take(LeisurePlanLogic.MAX_GOALS),
            reviewText = reviewText.trim(),
            reviewFromAi = reviewFromAi,
            reviewGeneratedAtEpochMs = reviewGeneratedAtEpochMs.coerceAtLeast(0L),
        )
    }

    private fun SeasonalGoal.toDto(): SeasonalGoalDto = SeasonalGoalDto(
        id = id,
        title = title,
        description = description,
        strategies = strategies,
        targetCount = targetCount,
        manualProgress = manualProgress,
        progressMode = progressMode.name,
    )

    private fun SeasonalGoalDto.toGoal(): SeasonalGoal? {
        val title = LeisurePlanLogic.normalizeTitle(title)
        if (id.isBlank() || title.isEmpty()) return null
        val mode = runCatching { GoalProgressMode.valueOf(progressMode) }.getOrDefault(GoalProgressMode.MANUAL)
        return SeasonalGoal(
            id = id,
            title = title,
            description = LeisurePlanLogic.normalizeDescription(description),
            strategies = strategies.map(LeisurePlanLogic::normalizeStrategy).filter { it.isNotEmpty() }.distinct(),
            targetCount = LeisurePlanLogic.normalizeTarget(targetCount),
            manualProgress = manualProgress.coerceAtLeast(0),
            progressMode = mode,
        )
    }

    private fun WeeklyLeisureBlock.toDto(): WeeklyLeisureBlockDto = WeeklyLeisureBlockDto(
        id = id,
        date = date.toString(),
        startHour = startHour,
        startMinute = startMinute,
        durationMinutes = durationMinutes,
        activity = activity,
        goalId = goalId,
        completed = completed,
    )

    private fun WeeklyLeisureBlockDto.toBlock(): WeeklyLeisureBlock? {
        val parsedDate = runCatching { LocalDate.parse(date) }.getOrNull() ?: return null
        val activity = LeisurePlanLogic.normalizeActivity(activity)
        if (id.isBlank() || activity.isEmpty()) return null
        return WeeklyLeisureBlock(
            id = id,
            date = parsedDate,
            startHour = LeisurePlanLogic.normalizeHour(startHour),
            startMinute = LeisurePlanLogic.normalizeMinute(startMinute),
            durationMinutes = LeisurePlanLogic.normalizeDuration(durationMinutes),
            activity = activity,
            goalId = goalId?.takeIf { it.isNotBlank() },
            completed = completed,
        )
    }

    private fun WeeklyPlanReminderSettings.toDto(): WeeklyPlanReminderDto = WeeklyPlanReminderDto(
        enabled = enabled,
        dayOfWeek = dayOfWeek.value,
        hour = hour,
        minute = minute,
    )

    private fun WeeklyPlanReminderDto.toSettings(): WeeklyPlanReminderSettings {
        val day = DayOfWeek.entries.firstOrNull { it.value == dayOfWeek } ?: DayOfWeek.SUNDAY
        return WeeklyPlanReminderSettings(
            enabled = enabled,
            dayOfWeek = day,
            hour = LeisurePlanLogic.normalizeHour(hour),
            minute = LeisurePlanLogic.normalizeMinute(minute),
        )
    }
}

@Serializable
internal data class LeisurePlanStateDto(
    val seasonalPlans: List<SeasonalPlanDto> = emptyList(),
    val weeklyBlocks: List<WeeklyLeisureBlockDto> = emptyList(),
    val reminder: WeeklyPlanReminderDto = WeeklyPlanReminderDto(),
)

@Serializable
internal data class SeasonalPlanDto(
    val seasonKey: String,
    val goals: List<SeasonalGoalDto> = emptyList(),
    val reviewText: String = "",
    val reviewFromAi: Boolean = false,
    val reviewGeneratedAtEpochMs: Long = 0L,
)

@Serializable
internal data class SeasonalGoalDto(
    val id: String,
    val title: String,
    val description: String = "",
    val strategies: List<String> = emptyList(),
    val targetCount: Int? = null,
    val manualProgress: Int = 0,
    val progressMode: String = GoalProgressMode.MANUAL.name,
)

@Serializable
internal data class WeeklyLeisureBlockDto(
    val id: String,
    val date: String,
    val startHour: Int,
    val startMinute: Int,
    val durationMinutes: Int? = null,
    val activity: String,
    val goalId: String? = null,
    val completed: Boolean = false,
)

@Serializable
internal data class WeeklyPlanReminderDto(
    val enabled: Boolean = true,
    val dayOfWeek: Int = 7,
    val hour: Int = 19,
    val minute: Int = 0,
)
