package com.stillmind.app.domain

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime

enum class LeisureSeasonKind {
    WINTER_SPRING,
    SUMMER,
    FALL,
}

data class LeisureSeasonId(
    val year: Int,
    val kind: LeisureSeasonKind,
) {
    val key: String get() = "${year}_${kind.name}"

    companion object {
        fun parse(raw: String?): LeisureSeasonId? {
            if (raw.isNullOrBlank()) return null
            val separator = raw.indexOf('_')
            if (separator <= 0 || separator == raw.lastIndex) return null
            val year = raw.substring(0, separator).toIntOrNull() ?: return null
            val kind = runCatching { LeisureSeasonKind.valueOf(raw.substring(separator + 1)) }.getOrNull()
                ?: return null
            if (year !in 1970..2100) return null
            return LeisureSeasonId(year, kind)
        }
    }
}

data class LeisureSeasonWindow(
    val id: LeisureSeasonId,
    val start: LocalDate,
    val endInclusive: LocalDate,
) {
    fun contains(date: LocalDate): Boolean = !date.isBefore(start) && !date.isAfter(endInclusive)

    fun daysLeft(today: LocalDate): Int {
        if (today.isAfter(endInclusive)) return 0
        if (today.isBefore(start)) return (endInclusive.toEpochDay() - start.toEpochDay() + 1).toInt()
        return (endInclusive.toEpochDay() - today.toEpochDay() + 1).toInt()
    }
}

enum class GoalProgressMode {
    MANUAL,
    FROM_WEEKLY_BLOCKS,
}

data class SeasonalGoal(
    val id: String,
    val title: String,
    val description: String = "",
    val strategies: List<String> = emptyList(),
    val targetCount: Int? = null,
    val manualProgress: Int = 0,
    val progressMode: GoalProgressMode = GoalProgressMode.MANUAL,
)

data class SeasonalPlan(
    val season: LeisureSeasonId,
    val goals: List<SeasonalGoal> = emptyList(),
    val reviewText: String = "",
    val reviewFromAi: Boolean = false,
    val reviewGeneratedAtEpochMs: Long = 0L,
)

data class WeeklyLeisureBlock(
    val id: String,
    val date: LocalDate,
    val startHour: Int,
    val startMinute: Int,
    val durationMinutes: Int? = null,
    val activity: String,
    val goalId: String? = null,
    val completed: Boolean = false,
) {
    val startTime: LocalTime get() = LocalTime.of(startHour.coerceIn(0, 23), startMinute.coerceIn(0, 59))

    fun startMinutesOfDay(): Int = startHour.coerceIn(0, 23) * 60 + startMinute.coerceIn(0, 59)

    fun endMinutesOfDay(): Int? {
        val duration = durationMinutes ?: return null
        return (startMinutesOfDay() + duration).coerceAtMost(24 * 60)
    }
}

data class WeeklyPlanReminderSettings(
    val enabled: Boolean = true,
    val dayOfWeek: DayOfWeek = DayOfWeek.SUNDAY,
    val hour: Int = 19,
    val minute: Int = 0,
)

data class LeisurePlanState(
    val seasonalPlans: List<SeasonalPlan> = emptyList(),
    val weeklyBlocks: List<WeeklyLeisureBlock> = emptyList(),
    val reminder: WeeklyPlanReminderSettings = WeeklyPlanReminderSettings(),
)

data class GoalProgress(
    val goalId: String,
    val current: Int,
    val target: Int?,
    val completedLinkedBlocks: Int,
) {
    val fraction: Float?
        get() {
            val max = target ?: return null
            if (max <= 0) return null
            return (current.toFloat() / max.toFloat()).coerceIn(0f, 1f)
        }
}

data class WeeklyPlanSummary(
    val planned: Int,
    val completed: Int,
    val perGoalCompleted: Map<String, Int>,
) {
    val adherencePercent: Int?
        get() = if (planned <= 0) null else ((completed * 100f) / planned).toInt()
}

data class DraftLeisureBlock(
    val date: LocalDate,
    val startHour: Int,
    val startMinute: Int,
    val durationMinutes: Int?,
    val activity: String,
    val goalId: String? = null,
    val selected: Boolean = true,
)
