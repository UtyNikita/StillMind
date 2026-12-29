package com.stillmind.app.domain

object CoachFallback {
    fun reply(
        userText: String,
        turnIndex: Int,
        mode: CoachMode,
        copy: CoachFallbackCopy,
        crisis: Boolean,
        alternativeTitles: List<String>,
        today: java.time.LocalDate,
        existingGoalCount: Int,
        idFactory: () -> String,
    ): ParsedCoachReply {
        if (crisis) {
            return ParsedCoachReply(visibleText = copy.crisisReply, suggestions = emptyList())
        }
        val question = copy.questions.getOrElse(turnIndex % copy.questions.size.coerceAtLeast(1)) {
            copy.questions.firstOrNull().orEmpty()
        }
        return when (mode) {
            CoachMode.CHALLENGE_SETUP -> {
                val suggestion = CoachChallengeSetup.fallbackSuggestion(copy, today, idFactory)
                ParsedCoachReply(
                    visibleText = listOf(copy.challengeSetupPrompt, question, copy.missingKeyHint)
                        .filter { it.isNotBlank() }
                        .joinToString("\n\n"),
                    suggestions = listOf(suggestion),
                )
            }
            CoachMode.PLAN_SETUP -> {
                val suggestions = CoachPlanSetup.fallbackSuggestions(
                    copy = copy,
                    alternativeTitles = alternativeTitles,
                    today = today,
                    existingGoalCount = existingGoalCount,
                    idFactory = idFactory,
                )
                ParsedCoachReply(
                    visibleText = listOf(copy.planSetupPrompt, question, copy.missingKeyHint)
                        .filter { it.isNotBlank() }
                        .joinToString("\n\n"),
                    suggestions = suggestions,
                )
            }
            CoachMode.NORMAL -> {
                val echoed = userText.trim().take(80)
                val body = if (echoed.isEmpty()) question else "$question"
                ParsedCoachReply(
                    visibleText = listOf(body, copy.missingKeyHint).filter { it.isNotBlank() }.joinToString("\n\n"),
                    suggestions = emptyList(),
                )
            }
        }
    }
}
