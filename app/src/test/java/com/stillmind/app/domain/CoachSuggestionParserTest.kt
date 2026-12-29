package com.stillmind.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CoachSuggestionParserTest {
    @Test
    fun parse_readsTaggedWeeklyBlockAndHidesJson() {
        val reply = """
            Tuesday evening could hold chess.
            [[STILLMIND_SUGGESTION]]
            {"type":"add_weekly_block","day":"TUE","start":"18:00","durationMinutes":60,"activity":"chess"}
            [[/STILLMIND_SUGGESTION]]
        """.trimIndent()
        var next = 0
        val parsed = CoachSuggestionParser.parse(reply) { "s-${++next}" }
        assertEquals("Tuesday evening could hold chess.", parsed.visibleText)
        assertEquals(1, parsed.suggestions.size)
        val suggestion = parsed.suggestions.single()
        assertEquals(CoachSuggestionType.ADD_WEEKLY_BLOCK, suggestion.type)
        val payload = suggestion.payload as CoachSuggestionPayload.WeeklyBlock
        assertEquals("TUE", payload.day)
        assertEquals("18:00", payload.start)
        assertEquals("chess", payload.activity)
        assertEquals(60, payload.durationMinutes)
    }

    @Test
    fun parse_readsChallengeAndPlanSuggestions() {
        val reply = """
            Here is a starter set.
            [[STILLMIND_SUGGESTION]]{"type":"set_challenge_rule","rule":"No Instagram after 21:00"}[[/STILLMIND_SUGGESTION]]
            [[STILLMIND_SUGGESTION]]{"type":"add_seasonal_goal","title":"Read more","strategies":["20 pages"],"targetCount":8}[[/STILLMIND_SUGGESTION]]
            [[STILLMIND_SUGGESTION]]{"type":"add_strategy","goal":"Read more","strategy":"Keep a paper book by the sofa"}[[/STILLMIND_SUGGESTION]]
            [[STILLMIND_SUGGESTION]]{"type":"set_challenge","startDate":"2026-12-29","rules":["No feeds before lunch"],"activities":["Walk"],"exceptions":["Maps"]}[[/STILLMIND_SUGGESTION]]
        """.trimIndent()
        val parsed = CoachSuggestionParser.parse(reply) { "id" }
        assertEquals(4, parsed.suggestions.size)
        assertTrue(parsed.suggestions.any { it.type == CoachSuggestionType.SET_CHALLENGE_RULE })
        assertTrue(parsed.suggestions.any { it.type == CoachSuggestionType.ADD_SEASONAL_GOAL })
        assertTrue(parsed.suggestions.any { it.type == CoachSuggestionType.ADD_STRATEGY })
        assertTrue(parsed.suggestions.any { it.type == CoachSuggestionType.SET_CHALLENGE })
        assertTrue(parsed.visibleText.contains("starter set"))
    }

    @Test
    fun parse_ignoresBrokenTags() {
        val parsed = CoachSuggestionParser.parse(
            "Hello [[STILLMIND_SUGGESTION]]{not json}[[/STILLMIND_SUGGESTION]]",
        )
        assertTrue(parsed.suggestions.isEmpty())
    }
}
