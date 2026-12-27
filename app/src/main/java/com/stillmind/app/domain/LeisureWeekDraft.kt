package com.stillmind.app.domain

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.time.DayOfWeek
import java.time.LocalDate

data class LeisureWeekDraftTemplates(
    val eveningFallbackActivity: String,
    val weekendFallbackActivity: String,
)

object LeisureWeekDraft {
    private val json = Json { ignoreUnknownKeys = true }

    fun fallback(
        weekStart: LocalDate,
        goals: List<SeasonalGoal>,
        alternativeTitles: List<String>,
        templates: LeisureWeekDraftTemplates,
    ): List<DraftLeisureBlock> {
        val pool = activityPool(goals, alternativeTitles, templates)
        val slots = fallbackSlots(weekStart)
        return slots.mapIndexed { index, slot ->
            val picked = pool[index % pool.size]
            DraftLeisureBlock(
                date = slot.date,
                startHour = slot.hour,
                startMinute = slot.minute,
                durationMinutes = slot.durationMinutes,
                activity = picked.activity,
                goalId = picked.goalId,
            )
        }
    }

    fun parseAiDraft(
        raw: String,
        weekStart: LocalDate,
        goals: List<SeasonalGoal>,
    ): List<DraftLeisureBlock> {
        val payload = extractJson(raw) ?: return emptyList()
        val decoded = runCatching { json.decodeFromString<AiWeekDraftDto>(payload) }.getOrNull()
            ?: runCatching {
                AiWeekDraftDto(blocks = json.decodeFromString<List<AiWeekDraftBlockDto>>(payload))
            }.getOrNull()
            ?: return emptyList()
        val weekDates = LeisurePlanLogic.weekDates(weekStart).associateBy { it.dayOfWeek }
        return decoded.blocks.mapNotNull { dto ->
            val date = resolveDate(dto, weekStart, weekDates) ?: return@mapNotNull null
            val time = LeisurePlanLogic.parseTime(dto.start.orEmpty()) ?: return@mapNotNull null
            val activity = LeisurePlanLogic.normalizeActivity(dto.activity.orEmpty())
            if (activity.isEmpty()) return@mapNotNull null
            DraftLeisureBlock(
                date = date,
                startHour = time.hour,
                startMinute = time.minute,
                durationMinutes = LeisurePlanLogic.normalizeDuration(dto.durationMinutes),
                activity = activity,
                goalId = matchGoal(dto.goal, goals),
            )
        }.distinctBy { "${it.date}-${it.startHour}-${it.startMinute}-${it.activity}" }
    }

    fun userPrompt(
        template: String,
        weekStart: LocalDate,
        goals: List<SeasonalGoal>,
        alternativeTitles: List<String>,
        noneLabel: String,
    ): String {
        val weekEnd = weekStart.plusDays(6)
        val goalsLabel = goals.joinToString(separator = "; ") { goal ->
            val strategies = goal.strategies.joinToString().ifBlank { noneLabel }
            val target = goal.targetCount?.toString() ?: noneLabel
            "${goal.title} [$strategies] target=$target"
        }.ifBlank { noneLabel }
        val alternatives = alternativeTitles.filter { it.isNotBlank() }.joinToString().ifBlank { noneLabel }
        return template.format(weekStart.toString(), weekEnd.toString(), goalsLabel, alternatives)
    }

    private fun activityPool(
        goals: List<SeasonalGoal>,
        alternativeTitles: List<String>,
        templates: LeisureWeekDraftTemplates,
    ): List<PickedActivity> {
        val fromStrategies = goals.flatMap { goal ->
            val items = goal.strategies.ifEmpty { listOf(goal.title) }
            items.map { PickedActivity(activity = it, goalId = goal.id) }
        }
        if (fromStrategies.isNotEmpty()) return fromStrategies
        val fromAlternatives = alternativeTitles.map { it.trim() }.filter { it.isNotEmpty() }
            .map { PickedActivity(activity = it, goalId = null) }
        if (fromAlternatives.isNotEmpty()) return fromAlternatives
        return listOf(
            PickedActivity(templates.eveningFallbackActivity, null),
            PickedActivity(templates.weekendFallbackActivity, null),
        )
    }

    private fun fallbackSlots(weekStart: LocalDate): List<DraftSlot> {
        val dates = LeisurePlanLogic.weekDates(weekStart)
        val weekdayEvenings = dates.filter { it.dayOfWeek.value in 1..5 }.map { date ->
            DraftSlot(date = date, hour = 19, minute = 0, durationMinutes = 45)
        }
        val weekend = dates.filter { it.dayOfWeek == DayOfWeek.SATURDAY || it.dayOfWeek == DayOfWeek.SUNDAY }
            .flatMap { date ->
                listOf(
                    DraftSlot(date = date, hour = 10, minute = 0, durationMinutes = 60),
                    DraftSlot(date = date, hour = 16, minute = 0, durationMinutes = 90),
                )
            }
        return weekdayEvenings + weekend
    }

    private fun extractJson(raw: String): String? {
        val trimmed = raw.trim()
        val fenced = Regex("```(?:json)?\\s*([\\s\\S]*?)```").find(trimmed)?.groupValues?.getOrNull(1)?.trim()
        val source = fenced ?: trimmed
        val objectStart = source.indexOf('{')
        val arrayStart = source.indexOf('[')
        val start = listOf(objectStart, arrayStart).filter { it >= 0 }.minOrNull() ?: return null
        val endObject = source.lastIndexOf('}')
        val endArray = source.lastIndexOf(']')
        val end = maxOf(endObject, endArray)
        if (end <= start) return null
        return source.substring(start, end + 1)
    }

    private fun resolveDate(
        dto: AiWeekDraftBlockDto,
        weekStart: LocalDate,
        weekDates: Map<DayOfWeek, LocalDate>,
    ): LocalDate? {
        dto.date?.let { raw ->
            val parsed = runCatching { LocalDate.parse(raw.trim()) }.getOrNull()
            if (parsed != null && !parsed.isBefore(weekStart) && !parsed.isAfter(weekStart.plusDays(6))) {
                return parsed
            }
        }
        val day = dto.day?.trim()?.uppercase().orEmpty()
        val mapped = when (day) {
            "MON", "MONDAY", "1" -> DayOfWeek.MONDAY
            "TUE", "TUESDAY", "2" -> DayOfWeek.TUESDAY
            "WED", "WEDNESDAY", "3" -> DayOfWeek.WEDNESDAY
            "THU", "THURSDAY", "4" -> DayOfWeek.THURSDAY
            "FRI", "FRIDAY", "5" -> DayOfWeek.FRIDAY
            "SAT", "SATURDAY", "6" -> DayOfWeek.SATURDAY
            "SUN", "SUNDAY", "7" -> DayOfWeek.SUNDAY
            else -> null
        } ?: return null
        return weekDates[mapped]
    }

    private fun matchGoal(raw: String?, goals: List<SeasonalGoal>): String? {
        val needle = raw?.trim().orEmpty()
        if (needle.isEmpty()) return null
        goals.firstOrNull { it.id == needle }?.let { return it.id }
        goals.firstOrNull { it.title.equals(needle, ignoreCase = true) }?.let { return it.id }
        return goals.firstOrNull { it.title.contains(needle, ignoreCase = true) }?.id
    }

    private data class PickedActivity(val activity: String, val goalId: String?)

    private data class DraftSlot(
        val date: LocalDate,
        val hour: Int,
        val minute: Int,
        val durationMinutes: Int,
    )
}

@Serializable
private data class AiWeekDraftDto(
    val blocks: List<AiWeekDraftBlockDto> = emptyList(),
)

@Serializable
private data class AiWeekDraftBlockDto(
    val day: String? = null,
    val date: String? = null,
    val start: String? = null,
    val durationMinutes: Int? = null,
    val activity: String? = null,
    val goal: String? = null,
)
