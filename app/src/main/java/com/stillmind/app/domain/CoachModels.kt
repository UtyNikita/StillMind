package com.stillmind.app.domain

enum class CoachMode {
    NORMAL,
    CHALLENGE_SETUP,
    PLAN_SETUP,
}

enum class CoachRole {
    USER,
    ASSISTANT,
    SYSTEM,
}

enum class CoachSuggestionStatus {
    PENDING,
    APPLIED,
    DISMISSED,
}

data class CoachSuggestion(
    val id: String,
    val type: CoachSuggestionType,
    val label: String,
    val payload: CoachSuggestionPayload,
    val status: CoachSuggestionStatus = CoachSuggestionStatus.PENDING,
)

enum class CoachSuggestionType {
    ADD_WEEKLY_BLOCK,
    SET_CHALLENGE_RULE,
    SET_CHALLENGE,
    ADD_SEASONAL_GOAL,
    ADD_STRATEGY,
}

sealed class CoachSuggestionPayload {
    data class WeeklyBlock(
        val day: String,
        val start: String,
        val durationMinutes: Int?,
        val activity: String,
        val goalTitle: String?,
    ) : CoachSuggestionPayload()

    data class ChallengeRule(
        val rule: String,
    ) : CoachSuggestionPayload()

    data class ChallengeSetup(
        val startDate: String?,
        val rules: List<String>,
        val activities: List<String>,
        val exceptions: List<String>,
    ) : CoachSuggestionPayload()

    data class SeasonalGoal(
        val title: String,
        val description: String,
        val strategies: List<String>,
        val targetCount: Int?,
    ) : CoachSuggestionPayload()

    data class Strategy(
        val goalTitle: String,
        val strategy: String,
    ) : CoachSuggestionPayload()
}

data class CoachMessage(
    val id: String,
    val role: CoachRole,
    val text: String,
    val createdAtMillis: Long,
    val fromAi: Boolean = true,
    val crisis: Boolean = false,
    val suggestions: List<CoachSuggestion> = emptyList(),
    val error: Boolean = false,
)

data class CoachChatState(
    val messages: List<CoachMessage> = emptyList(),
    val olderSummary: String = "",
    val mode: CoachMode = CoachMode.NORMAL,
)

data class CoachContextSnapshot(
    val languageTag: String,
    val challengeDay: Int?,
    val challengePhase: String,
    val challengeRules: List<String>,
    val challengeActivities: List<String>,
    val limitedApps: List<String>,
    val recentScreenMinutes: List<Pair<String, Int>>,
    val todayPauseClosed: Int,
    val todayPauseContinued: Int,
    val topTriggers: List<String>,
    val seasonalGoals: List<String>,
    val weekBlocks: List<String>,
    val weekCompleted: Int,
    val weekPlanned: Int,
    val reintroductionDecisions: List<String>,
)

data class CoachFallbackCopy(
    val questions: List<String>,
    val challengeSetupPrompt: String,
    val planSetupPrompt: String,
    val crisisReply: String,
    val missingKeyHint: String,
    val defaultRules: List<String>,
    val defaultActivities: List<String>,
    val defaultGoalTitles: List<String>,
    val defaultStrategies: List<String>,
)

data class OnboardingRecord(
    val completed: Boolean = false,
    val whatsNewSeen: Boolean = false,
    val replayRequested: Boolean = false,
)

enum class LaunchGate {
    FULL_ONBOARDING,
    WHATS_NEW,
    NONE,
}
