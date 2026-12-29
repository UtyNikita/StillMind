package com.stillmind.app.data.prefs

import android.content.Context
import com.stillmind.app.domain.CoachChatState
import com.stillmind.app.domain.CoachHistoryLogic
import com.stillmind.app.domain.CoachMessage
import com.stillmind.app.domain.CoachMode
import com.stillmind.app.domain.CoachRole
import com.stillmind.app.domain.CoachSuggestion
import com.stillmind.app.domain.CoachSuggestionPayload
import com.stillmind.app.domain.CoachSuggestionStatus
import com.stillmind.app.domain.CoachSuggestionType
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

class PrefsCoachChatStorage(context: Context) : CoachChatStorage {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val json = Json { ignoreUnknownKeys = true }

    override fun load(): CoachChatState {
        val raw = prefs.getString(KEY_STATE, "").orEmpty()
        if (raw.isBlank()) return CoachChatState()
        val dto = runCatching { json.decodeFromString<CoachChatDto>(raw) }.getOrNull() ?: return CoachChatState()
        return CoachChatState(
            messages = dto.messages.mapNotNull { it.toDomain() },
            olderSummary = dto.olderSummary,
            mode = runCatching { CoachMode.valueOf(dto.mode) }.getOrDefault(CoachMode.NORMAL),
        )
    }

    override fun save(state: CoachChatState) {
        val dto = CoachChatDto(
            messages = CoachHistoryLogic.retain(state.messages).map { it.toDto() },
            olderSummary = state.olderSummary,
            mode = state.mode.name,
        )
        prefs.edit().putString(KEY_STATE, json.encodeToString(dto)).apply()
    }

    companion object {
        const val PREFS_NAME = "stillmind_coach_chat"
        private const val KEY_STATE = "state"
    }
}

@Serializable
private data class CoachChatDto(
    val messages: List<CoachMessageDto> = emptyList(),
    val olderSummary: String = "",
    val mode: String = CoachMode.NORMAL.name,
)

@Serializable
private data class CoachMessageDto(
    val id: String,
    val role: String,
    val text: String,
    val createdAtMillis: Long,
    val fromAi: Boolean = true,
    val crisis: Boolean = false,
    val suggestions: List<CoachSuggestionDto> = emptyList(),
    val error: Boolean = false,
)

@Serializable
private data class CoachSuggestionDto(
    val id: String,
    val type: String,
    val label: String,
    val status: String = CoachSuggestionStatus.PENDING.name,
    val day: String? = null,
    val start: String? = null,
    val durationMinutes: Int? = null,
    val activity: String? = null,
    val goalTitle: String? = null,
    val rule: String? = null,
    val startDate: String? = null,
    val rules: List<String> = emptyList(),
    val activities: List<String> = emptyList(),
    val exceptions: List<String> = emptyList(),
    val title: String? = null,
    val description: String? = null,
    val strategies: List<String> = emptyList(),
    val targetCount: Int? = null,
    val strategy: String? = null,
)

private fun CoachMessage.toDto(): CoachMessageDto = CoachMessageDto(
    id = id,
    role = role.name,
    text = text,
    createdAtMillis = createdAtMillis,
    fromAi = fromAi,
    crisis = crisis,
    suggestions = suggestions.map { it.toDto() },
    error = error,
)

private fun CoachSuggestion.toDto(): CoachSuggestionDto = when (val payload = payload) {
    is CoachSuggestionPayload.WeeklyBlock -> CoachSuggestionDto(
        id = id,
        type = type.name,
        label = label,
        status = status.name,
        day = payload.day,
        start = payload.start,
        durationMinutes = payload.durationMinutes,
        activity = payload.activity,
        goalTitle = payload.goalTitle,
    )
    is CoachSuggestionPayload.ChallengeRule -> CoachSuggestionDto(
        id = id,
        type = type.name,
        label = label,
        status = status.name,
        rule = payload.rule,
    )
    is CoachSuggestionPayload.ChallengeSetup -> CoachSuggestionDto(
        id = id,
        type = type.name,
        label = label,
        status = status.name,
        startDate = payload.startDate,
        rules = payload.rules,
        activities = payload.activities,
        exceptions = payload.exceptions,
    )
    is CoachSuggestionPayload.SeasonalGoal -> CoachSuggestionDto(
        id = id,
        type = type.name,
        label = label,
        status = status.name,
        title = payload.title,
        description = payload.description,
        strategies = payload.strategies,
        targetCount = payload.targetCount,
    )
    is CoachSuggestionPayload.Strategy -> CoachSuggestionDto(
        id = id,
        type = type.name,
        label = label,
        status = status.name,
        goalTitle = payload.goalTitle,
        strategy = payload.strategy,
    )
}

private fun CoachMessageDto.toDomain(): CoachMessage? {
    val parsedRole = runCatching { CoachRole.valueOf(role) }.getOrNull() ?: return null
    return CoachMessage(
        id = id,
        role = parsedRole,
        text = text,
        createdAtMillis = createdAtMillis,
        fromAi = fromAi,
        crisis = crisis,
        suggestions = suggestions.mapNotNull { it.toDomain() },
        error = error,
    )
}

private fun CoachSuggestionDto.toDomain(): CoachSuggestion? {
    val parsedType = runCatching { CoachSuggestionType.valueOf(type) }.getOrNull() ?: return null
    val parsedStatus = runCatching { CoachSuggestionStatus.valueOf(status) }.getOrDefault(CoachSuggestionStatus.PENDING)
    val payload = when (parsedType) {
        CoachSuggestionType.ADD_WEEKLY_BLOCK -> CoachSuggestionPayload.WeeklyBlock(
            day = day.orEmpty(),
            start = start.orEmpty(),
            durationMinutes = durationMinutes,
            activity = activity.orEmpty(),
            goalTitle = goalTitle,
        )
        CoachSuggestionType.SET_CHALLENGE_RULE -> CoachSuggestionPayload.ChallengeRule(rule.orEmpty())
        CoachSuggestionType.SET_CHALLENGE -> CoachSuggestionPayload.ChallengeSetup(
            startDate = startDate,
            rules = rules,
            activities = activities,
            exceptions = exceptions,
        )
        CoachSuggestionType.ADD_SEASONAL_GOAL -> CoachSuggestionPayload.SeasonalGoal(
            title = title.orEmpty(),
            description = description.orEmpty(),
            strategies = strategies,
            targetCount = targetCount,
        )
        CoachSuggestionType.ADD_STRATEGY -> CoachSuggestionPayload.Strategy(
            goalTitle = goalTitle.orEmpty(),
            strategy = strategy.orEmpty(),
        )
    }
    return CoachSuggestion(
        id = id,
        type = parsedType,
        label = label,
        payload = payload,
        status = parsedStatus,
    )
}
