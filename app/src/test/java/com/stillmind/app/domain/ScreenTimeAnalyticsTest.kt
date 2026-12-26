package com.stillmind.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class ScreenTimeAnalyticsTest {
    private val today = LocalDate.of(2026, 12, 26)

    @Test
    fun contiguousSeries_fillsMissingDaysForSevenAndThirtyDayWindows() {
        val minutes = mapOf(
            today to 90,
            today.minusDays(2) to 45,
            today.minusDays(10) to 120,
        )

        val week = ScreenTimeAnalytics.contiguousSeries(today, 7, minutes)
        assertEquals(7, week.size)
        assertEquals(today.minusDays(6), week.first().date)
        assertEquals(today, week.last().date)
        assertEquals(0, week.first { it.date == today.minusDays(6) }.totalMinutes)
        assertEquals(45, week.first { it.date == today.minusDays(2) }.totalMinutes)
        assertEquals(90, week.last().totalMinutes)
        assertEquals(listOf(0, 0, 0, 0, 45, 0, 90), week.map { it.totalMinutes })

        val month = ScreenTimeAnalytics.contiguousSeries(today, 30, minutes)
        assertEquals(30, month.size)
        assertEquals(today.minusDays(29), month.first().date)
        assertEquals(120, month.first { it.date == today.minusDays(10) }.totalMinutes)
        assertEquals(0, month.first().totalMinutes)
        assertTrue(month.zipWithNext().all { (a, b) -> a.date.plusDays(1) == b.date })
    }

    @Test
    fun summary_computesAverageTotalBestAndPeakDays() {
        val minutes = mapOf(
            today.minusDays(6) to 30,
            today.minusDays(5) to 0,
            today.minusDays(4) to 80,
            today.minusDays(3) to 20,
            today.minusDays(2) to 50,
            today.minusDays(1) to 40,
            today to 60,
        )
        val summary = ScreenTimeAnalytics.summarize(today, 7, minutes)

        assertEquals(280, summary.totalMinutes)
        assertEquals(40, summary.averageMinutes)
        assertEquals(20, summary.bestDay?.totalMinutes)
        assertEquals(today.minusDays(3), summary.bestDay?.date)
        assertEquals(80, summary.peakDay?.totalMinutes)
        assertEquals(today.minusDays(4), summary.peakDay?.date)
    }

    @Test
    fun bestDay_usesLowestWhenEveryDayIsZero() {
        val points = ScreenTimeAnalytics.contiguousSeries(today, 7, emptyMap())
        val best = ScreenTimeAnalytics.bestDay(points)
        assertEquals(0, best?.totalMinutes)
        assertEquals(today.minusDays(6), best?.date)
    }

    @Test
    fun periodOverPeriodDelta_comparesLastSevenDaysWithPriorWeek() {
        val minutes = mutableMapOf<LocalDate, Int>()
        (0..6).forEach { offset -> minutes[today.minusDays(offset.toLong())] = 40 }
        (7..13).forEach { offset -> minutes[today.minusDays(offset.toLong())] = 50 }

        val summary = ScreenTimeAnalytics.summarize(today, 7, minutes)
        assertEquals(-20, summary.deltaPercent)
    }

    @Test
    fun periodOverPeriodDelta_returnsNullWhenPriorPeriodMissingOrZero() {
        assertNull(
            ScreenTimeAnalytics.periodOverPeriodDeltaPercent(
                currentTotalMinutes = 120,
                priorTotalMinutes = 0,
                priorHasData = true,
            ),
        )
        assertNull(
            ScreenTimeAnalytics.periodOverPeriodDeltaPercent(
                currentTotalMinutes = 120,
                priorTotalMinutes = 80,
                priorHasData = false,
            ),
        )

        val onlyCurrentWeek = (0..6).associate { today.minusDays(it.toLong()) to 30 }
        val summary = ScreenTimeAnalytics.summarize(today, 7, onlyCurrentWeek)
        assertNull(summary.deltaPercent)

        val priorAllZeroObserved = onlyCurrentWeek + (7..13).associate { today.minusDays(it.toLong()) to 0 }
        val zeroPrior = ScreenTimeAnalytics.summarize(
            today = today,
            days = 7,
            minutesByDate = priorAllZeroObserved,
            observedDates = priorAllZeroObserved.keys,
        )
        assertNull(zeroPrior.deltaPercent)
    }

    @Test
    fun labelIndexes_keepEveryDayForWeekAndSpaceMonthLabels() {
        assertEquals((0..6).toList(), ScreenTimeAnalytics.labelIndexes(7))
        val month = ScreenTimeAnalytics.labelIndexes(30)
        assertEquals(0, month.first())
        assertEquals(29, month.last())
        assertTrue(month.size in 5..8)
        assertTrue(month.zipWithNext().all { (a, b) -> b - a >= 5 || b == 29 })
    }
}
