package com.stillmind.app.domain

import com.stillmind.app.data.prefs.InMemoryLeisurePlanStorage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class CoachPlanSetupTest {
    private val today = LocalDate.of(2026, 12, 29)

    @Test
    fun parseAndApply_savesGoalStrategyAndWeeklyBlock() {
        val storage = InMemoryLeisurePlanStorage()
        var nextId = 0
        val repo = LeisurePlanRepository(storage = storage, idFactory = { "id-${++nextId}" })
        val reply = """
            Try these.
            [[STILLMIND_SUGGESTION]]{"type":"add_seasonal_goal","title":"Read more","description":"Paper books","strategies":["20 pages"],"targetCount":8}[[/STILLMIND_SUGGESTION]]
            [[STILLMIND_SUGGESTION]]{"type":"add_strategy","goal":"Read more","strategy":"Keep a book by the sofa"}[[/STILLMIND_SUGGESTION]]
            [[STILLMIND_SUGGESTION]]{"type":"add_weekly_block","day":"TUE","start":"18:00","durationMinutes":45,"activity":"chess","goal":"Read more"}[[/STILLMIND_SUGGESTION]]
        """.trimIndent()
        val parsed = CoachSuggestionParser.parse(reply) { "s-${++nextId}" }
        parsed.suggestions.forEach { suggestion ->
            val result = CoachPlanSetup.apply(suggestion, repo, today)
            assertTrue(result.applied)
        }
        val season = LeisureSeasonLogic.idFor(today)
        val plan = repo.seasonalPlan(season)
        assertEquals("Read more", plan.goals.single().title)
        assertTrue(plan.goals.single().strategies.contains("20 pages"))
        assertTrue(plan.goals.single().strategies.contains("Keep a book by the sofa"))
        val block = repo.snapshot().weeklyBlocks.single()
        assertEquals("chess", block.activity)
        assertEquals(18, block.startHour)
        assertEquals(plan.goals.single().id, block.goalId)
        assertEquals(LocalDate.of(2026, 12, 29), block.date)
    }

    @Test
    fun apply_respectsGoalLimit() {
        val repo = LeisurePlanRepository(InMemoryLeisurePlanStorage(), idFactory = { java.util.UUID.randomUUID().toString() })
        val season = LeisureSeasonLogic.idFor(today)
        repeat(4) { index ->
            repo.addGoal(season, "Goal $index")
        }
        val suggestion = CoachSuggestion(
            id = "x",
            type = CoachSuggestionType.ADD_SEASONAL_GOAL,
            label = "Fifth",
            payload = CoachSuggestionPayload.SeasonalGoal("Fifth", "", emptyList(), null),
        )
        val result = CoachPlanSetup.apply(suggestion, repo, today)
        assertEquals(false, result.applied)
        assertEquals(4, repo.seasonalPlan(season).goals.size)
    }

    @Test
    fun fallbackSuggestions_useOfflineAlternatives() {
        val copy = CoachFallbackCopy(
            questions = listOf("Q"),
            challengeSetupPrompt = "",
            planSetupPrompt = "",
            crisisReply = "",
            missingKeyHint = "",
            defaultRules = emptyList(),
            defaultActivities = emptyList(),
            defaultGoalTitles = listOf("Read more"),
            defaultStrategies = listOf("20 pages"),
        )
        var next = 0
        val suggestions = CoachPlanSetup.fallbackSuggestions(
            copy = copy,
            alternativeTitles = listOf("Chess puzzles"),
            today = today,
            existingGoalCount = 0,
            idFactory = { "f-${++next}" },
        )
        assertTrue(suggestions.any { it.type == CoachSuggestionType.ADD_SEASONAL_GOAL })
        val block = suggestions.first { it.type == CoachSuggestionType.ADD_WEEKLY_BLOCK }
            .payload as CoachSuggestionPayload.WeeklyBlock
        assertEquals("Chess puzzles", block.activity)
    }
}
