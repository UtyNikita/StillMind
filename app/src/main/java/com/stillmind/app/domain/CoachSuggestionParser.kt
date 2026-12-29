package com.stillmind.app.domain

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.util.UUID

object CoachSuggestionParser {
    const val OPEN_TAG = "[[STILLMIND_SUGGESTION]]"
    const val CLOSE_TAG = "[[/STILLMIND_SUGGESTION]]"

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    private val tagged = Regex(
        """\[\[STILLMIND_SUGGESTION]]\s*([\s\S]*?)\s*\[\[/STILLMIND_SUGGESTION]]""",
        RegexOption.IGNORE_CASE,
    )

    fun parse(
        reply: String,
        idFactory: () -> String = { UUID.randomUUID().toString() },
    ): ParsedCoachReply {
        val suggestions = tagged.findAll(reply).mapNotNull { match ->
            parsePayload(match.groupValues[1], idFactory)
        }.toList()
        val visible = tagged.replace(reply, "").trim()
        return ParsedCoachReply(
            visibleText = visible.ifBlank { reply.trim() },
            suggestions = suggestions,
        )
    }

    fun stripTags(reply: String): String = parse(reply).visibleText

    private fun parsePayload(raw: String, idFactory: () -> String): CoachSuggestion? {
        val dto = runCatching { json.decodeFromString<SuggestionDto>(raw.trim()) }.getOrNull() ?: return null
        val type = dto.type?.trim()?.lowercase().orEmpty()
        return when (type) {
            "add_weekly_block", "weekly_block", "add_block" -> {
                val activity = LeisurePlanLogic.normalizeActivity(dto.activity.orEmpty())
                val start = dto.start?.trim().orEmpty()
                val day = dto.day?.trim().orEmpty()
                if (activity.isEmpty() || start.isEmpty() || day.isEmpty()) return null
                if (LeisurePlanLogic.parseTime(start) == null) return null
                CoachSuggestion(
                    id = idFactory(),
                    type = CoachSuggestionType.ADD_WEEKLY_BLOCK,
                    label = dto.label?.trim().orEmpty().ifBlank { "$day $start $activity" },
                    payload = CoachSuggestionPayload.WeeklyBlock(
                        day = day,
                        start = start,
                        durationMinutes = LeisurePlanLogic.normalizeDuration(dto.durationMinutes),
                        activity = activity,
                        goalTitle = dto.goal?.trim()?.takeIf { it.isNotEmpty() },
                    ),
                )
            }
            "set_challenge_rule", "challenge_rule" -> {
                val rule = dto.rule?.trim().orEmpty()
                if (rule.isEmpty()) return null
                CoachSuggestion(
                    id = idFactory(),
                    type = CoachSuggestionType.SET_CHALLENGE_RULE,
                    label = dto.label?.trim().orEmpty().ifBlank { rule },
                    payload = CoachSuggestionPayload.ChallengeRule(rule = rule.take(160)),
                )
            }
            "set_challenge", "challenge_setup" -> {
                val rules = dto.rules.orEmpty().map { it.trim() }.filter { it.isNotEmpty() }
                if (rules.isEmpty()) return null
                CoachSuggestion(
                    id = idFactory(),
                    type = CoachSuggestionType.SET_CHALLENGE,
                    label = dto.label?.trim().orEmpty().ifBlank { rules.first() },
                    payload = CoachSuggestionPayload.ChallengeSetup(
                        startDate = dto.startDate?.trim()?.takeIf { it.isNotEmpty() },
                        rules = rules.take(8),
                        activities = dto.activities.orEmpty().map { it.trim() }.filter { it.isNotEmpty() }.take(8),
                        exceptions = dto.exceptions.orEmpty().map { it.trim() }.filter { it.isNotEmpty() }.take(8),
                    ),
                )
            }
            "add_seasonal_goal", "seasonal_goal", "add_goal" -> {
                val title = LeisurePlanLogic.normalizeTitle(dto.title.orEmpty())
                if (title.isEmpty()) return null
                CoachSuggestion(
                    id = idFactory(),
                    type = CoachSuggestionType.ADD_SEASONAL_GOAL,
                    label = dto.label?.trim().orEmpty().ifBlank { title },
                    payload = CoachSuggestionPayload.SeasonalGoal(
                        title = title,
                        description = LeisurePlanLogic.normalizeDescription(dto.description.orEmpty()),
                        strategies = dto.strategies.orEmpty().map(LeisurePlanLogic::normalizeStrategy)
                            .filter { it.isNotEmpty() }
                            .distinct()
                            .take(6),
                        targetCount = LeisurePlanLogic.normalizeTarget(dto.targetCount),
                    ),
                )
            }
            "add_strategy", "strategy" -> {
                val goalTitle = dto.goal?.trim().orEmpty().ifBlank { dto.title?.trim().orEmpty() }
                val strategy = LeisurePlanLogic.normalizeStrategy(dto.strategy.orEmpty())
                if (goalTitle.isEmpty() || strategy.isEmpty()) return null
                CoachSuggestion(
                    id = idFactory(),
                    type = CoachSuggestionType.ADD_STRATEGY,
                    label = dto.label?.trim().orEmpty().ifBlank { strategy },
                    payload = CoachSuggestionPayload.Strategy(
                        goalTitle = goalTitle,
                        strategy = strategy,
                    ),
                )
            }
            else -> null
        }
    }
}

data class ParsedCoachReply(
    val visibleText: String,
    val suggestions: List<CoachSuggestion>,
)

@Serializable
private data class SuggestionDto(
    val type: String? = null,
    val label: String? = null,
    val day: String? = null,
    val start: String? = null,
    val durationMinutes: Int? = null,
    val activity: String? = null,
    val goal: String? = null,
    val rule: String? = null,
    val startDate: String? = null,
    val rules: List<String>? = null,
    val activities: List<String>? = null,
    val exceptions: List<String>? = null,
    val title: String? = null,
    val description: String? = null,
    val strategies: List<String>? = null,
    val targetCount: Int? = null,
    val strategy: String? = null,
)
