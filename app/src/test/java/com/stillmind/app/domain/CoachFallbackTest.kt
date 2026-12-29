package com.stillmind.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class CoachFallbackTest {
    private val copy = CoachFallbackCopy(
        questions = listOf("Q1", "Q2"),
        challengeSetupPrompt = "Challenge setup",
        planSetupPrompt = "Plan setup",
        crisisReply = "Please seek help",
        missingKeyHint = "Add a key",
        defaultRules = listOf("No feeds"),
        defaultActivities = listOf("Walk"),
        defaultGoalTitles = listOf("Read more", "See friends"),
        defaultStrategies = listOf("20 pages", "Call someone"),
    )

    @Test
    fun normalMode_asksReflectiveQuestion() {
        val reply = CoachFallback.reply(
            userText = "I slipped",
            turnIndex = 0,
            mode = CoachMode.NORMAL,
            copy = copy,
            crisis = false,
            alternativeTitles = listOf("Chess"),
            today = LocalDate.of(2026, 12, 29),
            existingGoalCount = 0,
            idFactory = { "id" },
        )
        assertTrue(reply.visibleText.contains("Q1"))
        assertTrue(reply.visibleText.contains("Add a key"))
        assertTrue(reply.suggestions.isEmpty())
    }

    @Test
    fun crisis_returnsSupportiveLocalReply() {
        val reply = CoachFallback.reply(
            userText = "I want to die",
            turnIndex = 1,
            mode = CoachMode.NORMAL,
            copy = copy,
            crisis = true,
            alternativeTitles = emptyList(),
            today = LocalDate.of(2026, 12, 29),
            existingGoalCount = 0,
            idFactory = { "id" },
        )
        assertEquals("Please seek help", reply.visibleText)
        assertTrue(reply.suggestions.isEmpty())
    }

    @Test
    fun planSetup_offersGoalsAndAWeeklyBlock() {
        var next = 0
        val reply = CoachFallback.reply(
            userText = "I like reading",
            turnIndex = 0,
            mode = CoachMode.PLAN_SETUP,
            copy = copy,
            crisis = false,
            alternativeTitles = listOf("Chess puzzles"),
            today = LocalDate.of(2026, 12, 29),
            existingGoalCount = 0,
            idFactory = { "id-${++next}" },
        )
        assertTrue(reply.visibleText.contains("Plan setup"))
        assertTrue(reply.suggestions.any { it.type == CoachSuggestionType.ADD_SEASONAL_GOAL })
        assertTrue(reply.suggestions.any { it.type == CoachSuggestionType.ADD_WEEKLY_BLOCK })
    }

    @Test
    fun challengeSetup_offersStarterRules() {
        val reply = CoachFallback.reply(
            userText = "help me start",
            turnIndex = 0,
            mode = CoachMode.CHALLENGE_SETUP,
            copy = copy,
            crisis = false,
            alternativeTitles = emptyList(),
            today = LocalDate.of(2026, 12, 29),
            existingGoalCount = 0,
            idFactory = { "c1" },
        )
        assertEquals(CoachSuggestionType.SET_CHALLENGE, reply.suggestions.single().type)
    }
}
