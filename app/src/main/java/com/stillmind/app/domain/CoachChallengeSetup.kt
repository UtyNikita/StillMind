package com.stillmind.app.domain

import java.time.LocalDate

object CoachChallengeSetup {
    fun applyRule(existing: ChallengeConfig?, rule: String, today: LocalDate): ChallengeConfig {
        val normalized = rule.trim()
        val base = existing ?: ChallengeConfig(
            startDate = today,
            rules = emptyList(),
            offlineActivities = emptyList(),
            limitedApps = emptyList(),
        )
        if (normalized.isEmpty() || base.rules.any { it.equals(normalized, ignoreCase = true) }) {
            return base
        }
        return base.copy(rules = base.rules + normalized)
    }

    fun applySetup(
        payload: CoachSuggestionPayload.ChallengeSetup,
        existing: ChallengeConfig?,
        today: LocalDate,
        defaultRules: List<String>,
        defaultActivities: List<String>,
    ): ChallengeConfig {
        val start = payload.startDate?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
            ?: existing?.startDate
            ?: today
        val rules = payload.rules.ifEmpty { existing?.rules ?: defaultRules }
        val activities = payload.activities.ifEmpty { existing?.offlineActivities ?: defaultActivities }
        val exceptions = payload.exceptions
        val mergedRules = (rules + exceptions.map { "Allowed: $it" }).distinct()
        return ChallengeConfig(
            startDate = start,
            rules = mergedRules,
            offlineActivities = activities,
            limitedApps = existing?.limitedApps.orEmpty(),
        )
    }

    fun fallbackSuggestion(
        copy: CoachFallbackCopy,
        today: LocalDate,
        idFactory: () -> String,
    ): CoachSuggestion {
        return CoachSuggestion(
            id = idFactory(),
            type = CoachSuggestionType.SET_CHALLENGE,
            label = copy.defaultRules.firstOrNull().orEmpty().ifBlank { "Start challenge" },
            payload = CoachSuggestionPayload.ChallengeSetup(
                startDate = today.toString(),
                rules = copy.defaultRules,
                activities = copy.defaultActivities,
                exceptions = emptyList(),
            ),
        )
    }
}
