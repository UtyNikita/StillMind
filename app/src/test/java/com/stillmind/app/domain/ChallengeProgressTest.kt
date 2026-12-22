package com.stillmind.app.domain

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class ChallengeProgressTest {
    private val start = LocalDate.of(2026, 3, 1)

    @Test
    fun currentDay_isOneOnStartDate() {
        assertEquals(1, ChallengeProgress.currentDay(start, start))
    }

    @Test
    fun currentDay_countsInclusiveDays() {
        assertEquals(10, ChallengeProgress.currentDay(start, LocalDate.of(2026, 3, 10)))
        assertEquals(30, ChallengeProgress.currentDay(start, LocalDate.of(2026, 3, 30)))
    }

    @Test
    fun phase_coversNotStartedActiveAndCompleted() {
        assertEquals(ChallengePhase.NOT_CONFIGURED, ChallengeProgress.phase(null, start))
        assertEquals(ChallengePhase.NOT_STARTED, ChallengeProgress.phase(start, start.minusDays(1)))
        assertEquals(ChallengePhase.ACTIVE, ChallengeProgress.phase(start, start.plusDays(5)))
        assertEquals(ChallengePhase.COMPLETED, ChallengeProgress.phase(start, start.plusDays(30)))
    }

    @Test
    fun streak_countsConsecutiveKeptDaysEndingToday() {
        val today = LocalDate.of(2026, 3, 5)
        val checkIns = listOf(
            DailyCheckIn(LocalDate.of(2026, 3, 3), keptRules = true, note = ""),
            DailyCheckIn(LocalDate.of(2026, 3, 4), keptRules = true, note = ""),
            DailyCheckIn(today, keptRules = true, note = ""),
        )
        assertEquals(3, ChallengeProgress.streak(checkIns, today))
    }

    @Test
    fun streak_usesYesterdayWhenTodayIsUnmarked() {
        val today = LocalDate.of(2026, 3, 5)
        val checkIns = listOf(
            DailyCheckIn(LocalDate.of(2026, 3, 3), keptRules = true, note = ""),
            DailyCheckIn(LocalDate.of(2026, 3, 4), keptRules = true, note = ""),
        )
        assertEquals(2, ChallengeProgress.streak(checkIns, today))
    }

    @Test
    fun streak_breaksOnSlipOrGap() {
        val today = LocalDate.of(2026, 3, 5)
        val slipped = listOf(
            DailyCheckIn(LocalDate.of(2026, 3, 4), keptRules = true, note = ""),
            DailyCheckIn(today, keptRules = false, note = ""),
        )
        assertEquals(0, ChallengeProgress.streak(slipped, today))

        val gap = listOf(
            DailyCheckIn(LocalDate.of(2026, 3, 2), keptRules = true, note = ""),
            DailyCheckIn(today, keptRules = true, note = ""),
        )
        assertEquals(1, ChallengeProgress.streak(gap, today))
    }
}
