package com.stillmind.app.domain

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CoachContextSummaryTest {
    @Test
    fun build_includesCompactStateWithoutDumpingEverything() {
        val summary = CoachContextSummary.build(
            CoachContextSnapshot(
                languageTag = "ru",
                challengeDay = 4,
                challengePhase = "ACTIVE",
                challengeRules = listOf("No social apps before lunch", "Phone out of the bedroom"),
                challengeActivities = listOf("Walk"),
                limitedApps = listOf("instagram"),
                recentScreenMinutes = listOf("2026-12-28" to 90, "2026-12-29" to 40),
                todayPauseClosed = 2,
                todayPauseContinued = 1,
                topTriggers = listOf("boredom:3"),
                seasonalGoals = listOf("Read[20 pages]"),
                weekBlocks = listOf("2026-12-29 18:00 chess open"),
                weekCompleted = 1,
                weekPlanned = 3,
                reintroductionDecisions = listOf("youtube:DROP"),
            ),
        )
        assertTrue(summary.contains("lang=ru"))
        assertTrue(summary.contains("day=4"))
        assertTrue(summary.contains("No social apps before lunch"))
        assertTrue(summary.contains("2026-12-29=40m"))
        assertTrue(summary.contains("pauses today closed=2"))
        assertTrue(summary.contains("boredom:3"))
        assertTrue(summary.contains("Read[20 pages]"))
        assertTrue(summary.contains("week=1/3"))
        assertTrue(summary.contains("youtube:DROP"))
        assertTrue(summary.length < 800)
        assertFalse(summary.contains("password"))
    }
}
