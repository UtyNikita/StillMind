package com.stillmind.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate

class LeisureWeekDraftTest {
    private val weekStart = LocalDate.of(2026, 12, 21)
    private val templates = LeisureWeekDraftTemplates(
        eveningFallbackActivity = "Quiet evening",
        weekendFallbackActivity = "Weekend leisure",
    )

    @Test
    fun fallback_rotatesStrategiesAcrossEveningsAndWeekend() {
        val goals = listOf(
            SeasonalGoal("g1", "Read", strategies = listOf("Read 20 pages", "Visit the library")),
            SeasonalGoal("g2", "Chess", strategies = listOf("Play a rapid game")),
        )
        val draft = LeisureWeekDraft.fallback(weekStart, goals, emptyList(), templates)
        assertEquals(9, draft.size)
        assertEquals(DayOfWeek.MONDAY, draft.first().date.dayOfWeek)
        assertEquals(19, draft.first().startHour)
        assertEquals("Read 20 pages", draft[0].activity)
        assertEquals("g1", draft[0].goalId)
        assertEquals("Visit the library", draft[1].activity)
        assertEquals("Play a rapid game", draft[2].activity)
        assertEquals("Read 20 pages", draft[3].activity)
        assertTrue(draft.any { it.date.dayOfWeek == DayOfWeek.SATURDAY && it.startHour == 10 })
        assertTrue(draft.any { it.date.dayOfWeek == DayOfWeek.SUNDAY && it.startHour == 16 })
    }

    @Test
    fun fallback_usesAlternativesWhenNoGoalsExist() {
        val draft = LeisureWeekDraft.fallback(
            weekStart = weekStart,
            goals = emptyList(),
            alternativeTitles = listOf("Short walk", "Deep reading"),
            templates = templates,
        )
        assertEquals("Short walk", draft[0].activity)
        assertEquals("Deep reading", draft[1].activity)
        assertEquals(null, draft[0].goalId)
    }

    @Test
    fun parseAiDraft_readsJsonAndMatchesGoalTitles() {
        val goals = listOf(SeasonalGoal("g1", "Read more books"))
        val raw = """
            {"blocks":[
              {"day":"WED","start":"19:30","durationMinutes":40,"activity":"Read 20 pages","goal":"Read more books"},
              {"date":"2026-12-26","start":"10:00","activity":"Library visit","goal":"g1"}
            ]}
        """.trimIndent()
        val parsed = LeisureWeekDraft.parseAiDraft(raw, weekStart, goals)
        assertEquals(2, parsed.size)
        assertEquals(LocalDate.of(2026, 12, 23), parsed[0].date)
        assertEquals(19, parsed[0].startHour)
        assertEquals(30, parsed[0].startMinute)
        assertEquals("g1", parsed[0].goalId)
        assertEquals(LocalDate.of(2026, 12, 26), parsed[1].date)
    }
}
