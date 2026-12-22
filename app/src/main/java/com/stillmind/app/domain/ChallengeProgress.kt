package com.stillmind.app.domain

import java.time.LocalDate
import java.time.temporal.ChronoUnit

object ChallengeProgress {
    const val DURATION_DAYS = 30

    fun currentDay(startDate: LocalDate, today: LocalDate): Int {
        return ChronoUnit.DAYS.between(startDate, today).toInt() + 1
    }

    fun phase(startDate: LocalDate?, today: LocalDate): ChallengePhase {
        if (startDate == null) return ChallengePhase.NOT_CONFIGURED
        val day = currentDay(startDate, today)
        return when {
            day < 1 -> ChallengePhase.NOT_STARTED
            day > DURATION_DAYS -> ChallengePhase.COMPLETED
            else -> ChallengePhase.ACTIVE
        }
    }

    fun displayDay(startDate: LocalDate, today: LocalDate): Int {
        return currentDay(startDate, today).coerceIn(1, DURATION_DAYS)
    }

    /**
     * Consecutive kept-rule days ending today, or yesterday if today is not yet marked.
     * A slip today resets the streak to zero. A gap breaks the streak.
     */
    fun streak(checkIns: List<DailyCheckIn>, today: LocalDate): Int {
        val todayCheckIn = checkIns.firstOrNull { it.date == today }
        if (todayCheckIn != null && !todayCheckIn.keptRules) return 0
        val keptDates = checkIns.filter { it.keptRules }.map { it.date }.toSet()
        var cursor = if (today in keptDates) today else today.minusDays(1)
        var count = 0
        while (cursor in keptDates) {
            count += 1
            cursor = cursor.minusDays(1)
        }
        return count
    }
}
