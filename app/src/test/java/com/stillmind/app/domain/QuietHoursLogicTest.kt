package com.stillmind.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime

class QuietHoursLogicTest {
    private val mondayMorning = LocalDateTime.of(2026, 12, 21, 9, 0)
    private val monday = QuietHoursLogic.defaultWindows().first { it.id == QuietHoursLogic.MORNING_FOCUS_ID }
    private val sleep = QuietHoursLogic.defaultWindows().first { it.id == QuietHoursLogic.SLEEP_NIGHT_ID }

    @Test
    fun defaultWindows_coverMorningFocusAndOvernightSleep() {
        val windows = QuietHoursLogic.defaultWindows()
        assertEquals(2, windows.size)
        assertEquals(8, monday.startHour)
        assertEquals(13, monday.endHour)
        assertEquals(QuietHoursLogic.WEEKDAYS, monday.daysOfWeek)
        assertTrue(monday.enabled)
        assertEquals(22, sleep.startHour)
        assertEquals(30, sleep.startMinute)
        assertEquals(8, sleep.endHour)
        assertEquals(QuietHoursLogic.ALL_DAYS, sleep.daysOfWeek)
        assertTrue(sleep.enabled)
        assertFalse(QuietHoursSettings().enabled)
        assertTrue(QuietHoursSettings().allowWhitelistedApps)
    }

    @Test
    fun contains_sameDayWindowUsesInclusiveStartAndExclusiveEnd() {
        assertTrue(QuietHoursLogic.contains(monday, LocalDateTime.of(2026, 12, 21, 8, 0)))
        assertTrue(QuietHoursLogic.contains(monday, LocalDateTime.of(2026, 12, 21, 12, 59)))
        assertFalse(QuietHoursLogic.contains(monday, LocalDateTime.of(2026, 12, 21, 7, 59)))
        assertFalse(QuietHoursLogic.contains(monday, LocalDateTime.of(2026, 12, 21, 13, 0)))
        assertFalse(QuietHoursLogic.contains(monday, LocalDateTime.of(2026, 12, 26, 9, 0)))
    }

    @Test
    fun contains_overnightWindowWrapsPastMidnight() {
        assertTrue(QuietHoursLogic.contains(sleep, LocalDateTime.of(2026, 12, 21, 22, 30)))
        assertTrue(QuietHoursLogic.contains(sleep, LocalDateTime.of(2026, 12, 21, 23, 59)))
        assertTrue(QuietHoursLogic.contains(sleep, LocalDateTime.of(2026, 12, 22, 0, 0)))
        assertTrue(QuietHoursLogic.contains(sleep, LocalDateTime.of(2026, 12, 22, 7, 59)))
        assertFalse(QuietHoursLogic.contains(sleep, LocalDateTime.of(2026, 12, 22, 8, 0)))
        assertFalse(QuietHoursLogic.contains(sleep, LocalDateTime.of(2026, 12, 21, 22, 29)))
    }

    @Test
    fun contains_previousDayOvernightMatchesEvenWhenNextDayIsDisabled() {
        val mondayOnlyNight = sleep.copy(daysOfWeek = setOf(1))
        assertTrue(QuietHoursLogic.contains(mondayOnlyNight, LocalDateTime.of(2026, 12, 21, 23, 0)))
        assertTrue(QuietHoursLogic.contains(mondayOnlyNight, LocalDateTime.of(2026, 12, 22, 1, 0)))
        assertFalse(QuietHoursLogic.contains(mondayOnlyNight, LocalDateTime.of(2026, 12, 22, 8, 0)))
        assertFalse(QuietHoursLogic.contains(mondayOnlyNight, LocalDateTime.of(2026, 12, 22, 23, 0)))
        assertFalse(QuietHoursLogic.contains(mondayOnlyNight, LocalDateTime.of(2026, 12, 21, 1, 0)))
    }

    @Test
    fun matchingWindows_respectMasterAndIndividualDisabledStates() {
        val enabled = QuietHoursSettings(enabled = true)
        assertTrue(QuietHoursLogic.isActive(enabled, mondayMorning))
        assertFalse(QuietHoursLogic.isActive(QuietHoursSettings(enabled = false), mondayMorning))

        val morningOff = enabled.copy(
            windows = enabled.windows.map {
                if (it.id == QuietHoursLogic.MORNING_FOCUS_ID) it.copy(enabled = false) else it
            },
        )
        assertFalse(QuietHoursLogic.isActive(morningOff, mondayMorning))
        assertTrue(QuietHoursLogic.contains(monday.copy(enabled = false), mondayMorning).not())
    }

    @Test
    fun matchingWindows_returnsEveryOverlappingActiveWindow() {
        val overlap = QuietHoursWindow(
            id = "late-morning",
            startHour = 12,
            startMinute = 0,
            endHour = 14,
            endMinute = 0,
            daysOfWeek = QuietHoursLogic.WEEKDAYS,
        )
        val settings = QuietHoursSettings(
            enabled = true,
            windows = QuietHoursLogic.defaultWindows() + overlap,
        )
        val noonish = LocalDateTime.of(2026, 12, 21, 12, 30)
        val matching = QuietHoursLogic.matchingWindows(settings, noonish)
        assertEquals(setOf(QuietHoursLogic.MORNING_FOCUS_ID, "late-morning"), matching.map { it.id }.toSet())
        val status = QuietHoursLogic.status(settings, noonish) as QuietHoursStatus.Active
        assertEquals("late-morning", status.window.id)
        assertEquals(14, status.endsAt.hour)
        assertEquals(0, status.endsAt.minute)
    }

    @Test
    fun status_reportsActiveEndAndNextUpcomingWindow() {
        val settings = QuietHoursSettings(enabled = true)
        val active = QuietHoursLogic.status(settings, mondayMorning) as QuietHoursStatus.Active
        assertEquals(QuietHoursLogic.MORNING_FOCUS_ID, active.window.id)
        assertEquals(13, active.endsAt.hour)

        val afterFocus = QuietHoursLogic.status(settings, LocalDateTime.of(2026, 12, 21, 13, 0))
            as QuietHoursStatus.Inactive
        assertEquals(QuietHoursLogic.SLEEP_NIGHT_ID, afterFocus.nextWindow?.id)
        assertEquals(22, afterFocus.nextStartsAt?.hour)
        assertEquals(30, afterFocus.nextStartsAt?.minute)

        val overnight = QuietHoursLogic.status(settings, LocalDateTime.of(2026, 12, 22, 1, 0))
            as QuietHoursStatus.Active
        assertEquals(QuietHoursLogic.SLEEP_NIGHT_ID, overnight.window.id)
        assertEquals(22, overnight.endsAt.dayOfMonth)
        assertEquals(8, overnight.endsAt.hour)

        assertEquals(QuietHoursStatus.Off, QuietHoursLogic.status(QuietHoursSettings(enabled = false), mondayMorning))
    }

    @Test
    fun nextOccurrence_skipsDisabledWindowsAndLooksAheadAcrossDays() {
        val settings = QuietHoursSettings(
            enabled = true,
            windows = listOf(monday.copy(enabled = false), sleep.copy(enabled = false)),
        )
        val idle = QuietHoursLogic.status(settings, mondayMorning) as QuietHoursStatus.Inactive
        assertNull(idle.nextWindow)
        assertNull(QuietHoursLogic.nextOccurrence(settings, mondayMorning))

        val weekendMorning = QuietHoursLogic.nextOccurrence(
            QuietHoursSettings(enabled = true, windows = listOf(monday)),
            LocalDateTime.of(2026, 12, 26, 10, 0),
        )
        assertEquals(QuietHoursLogic.MORNING_FOCUS_ID, weekendMorning?.first?.id)
        assertEquals(LocalDateTime.of(2026, 12, 28, 8, 0), weekendMorning?.second)
    }

    @Test
    fun codec_roundTripsWindowsAndRestoresDefaultsWhenMissing() {
        val encoded = QuietHoursCodec.encode(QuietHoursLogic.defaultWindows())
        assertEquals(QuietHoursLogic.defaultWindows(), QuietHoursCodec.decode(encoded))
        assertEquals(QuietHoursLogic.defaultWindows(), QuietHoursCodec.decode(null))
        assertTrue(QuietHoursCodec.decode("[]").isEmpty())
    }
}
