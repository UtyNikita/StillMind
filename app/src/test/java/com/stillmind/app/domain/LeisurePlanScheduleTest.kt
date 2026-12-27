package com.stillmind.app.domain

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.DayOfWeek
import java.time.ZoneId
import java.time.ZonedDateTime

class LeisurePlanScheduleTest {
    private val zone = ZoneId.of("Europe/Moscow")

    @Test
    fun nextRun_usesThisSundayWhenStillAhead() {
        val now = ZonedDateTime.of(2026, 12, 27, 12, 0, 0, 0, zone)
        val next = LeisurePlanSchedule.nextRun(DayOfWeek.SUNDAY, 19, 0, now)
        assertEquals(ZonedDateTime.of(2026, 12, 27, 19, 0, 0, 0, zone), next)
    }

    @Test
    fun nextRun_rollsToNextWeekWhenTimeHasPassed() {
        val now = ZonedDateTime.of(2026, 12, 27, 19, 0, 0, 0, zone)
        val next = LeisurePlanSchedule.nextRun(DayOfWeek.SUNDAY, 19, 0, now)
        assertEquals(ZonedDateTime.of(2027, 1, 3, 19, 0, 0, 0, zone), next)
    }
}
