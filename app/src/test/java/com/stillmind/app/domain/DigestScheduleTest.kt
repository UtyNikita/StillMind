package com.stillmind.app.domain

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

class DigestScheduleTest {
    private val zone = ZoneId.of("Europe/Moscow")

    @Test
    fun nextRun_usesTodayWhenTargetIsStillAhead() {
        val now = ZonedDateTime.of(2026, 12, 26, 12, 15, 0, 0, zone)
        val next = DigestSchedule.nextRun(hour = 18, minute = 0, now = now)
        assertEquals(ZonedDateTime.of(2026, 12, 26, 18, 0, 0, 0, zone), next)
        assertEquals(5 * 60 + 45, DigestSchedule.delayUntil(18, 0, now).toMinutes())
    }

    @Test
    fun nextRun_rollsToTomorrowWhenTargetHasPassedOrIsNow() {
        val after = ZonedDateTime.of(2026, 12, 26, 18, 0, 1, 0, zone)
        val exact = ZonedDateTime.of(2026, 12, 26, 18, 0, 0, 0, zone)
        assertEquals(
            ZonedDateTime.of(2026, 12, 27, 18, 0, 0, 0, zone),
            DigestSchedule.nextRun(18, 0, after),
        )
        assertEquals(
            ZonedDateTime.of(2026, 12, 27, 18, 0, 0, 0, zone),
            DigestSchedule.nextRun(18, 0, exact),
        )
    }
}
