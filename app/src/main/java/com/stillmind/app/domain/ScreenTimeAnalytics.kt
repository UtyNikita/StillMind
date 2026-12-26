package com.stillmind.app.domain

import java.time.LocalDate
import kotlin.math.roundToInt

data class DailyScreenTimePoint(
    val date: LocalDate,
    val totalMinutes: Int,
)

data class ScreenTimePeriodSummary(
    val points: List<DailyScreenTimePoint>,
    val totalMinutes: Int,
    val averageMinutes: Int,
    val averageMinutesExact: Float,
    val bestDay: DailyScreenTimePoint?,
    val peakDay: DailyScreenTimePoint?,
    val deltaPercent: Int?,
)

object ScreenTimeAnalytics {
    const val DAYS_7 = 7
    const val DAYS_14 = 14
    const val DAYS_30 = 30

    fun minutesFromMs(totalMs: Long): Int =
        (totalMs / 60_000L).toInt().coerceAtLeast(0)

    fun contiguousSeries(
        today: LocalDate,
        days: Int,
        minutesByDate: Map<LocalDate, Int>,
    ): List<DailyScreenTimePoint> {
        val window = days.coerceAtLeast(0)
        if (window == 0) return emptyList()
        return (window - 1 downTo 0).map { offset ->
            val date = today.minusDays(offset.toLong())
            DailyScreenTimePoint(
                date = date,
                totalMinutes = (minutesByDate[date] ?: 0).coerceAtLeast(0),
            )
        }
    }

    fun totalMinutes(points: List<DailyScreenTimePoint>): Int =
        points.sumOf { it.totalMinutes.coerceAtLeast(0) }

    fun averageMinutesExact(points: List<DailyScreenTimePoint>): Float {
        if (points.isEmpty()) return 0f
        return totalMinutes(points).toFloat() / points.size.toFloat()
    }

    fun averageMinutes(points: List<DailyScreenTimePoint>): Int =
        averageMinutesExact(points).roundToInt()

    fun bestDay(points: List<DailyScreenTimePoint>): DailyScreenTimePoint? {
        if (points.isEmpty()) return null
        val nonZero = points.filter { it.totalMinutes > 0 }
        val pool = nonZero.ifEmpty { points }
        return pool.minWith(compareBy<DailyScreenTimePoint> { it.totalMinutes }.thenBy { it.date })
    }

    fun peakDay(points: List<DailyScreenTimePoint>): DailyScreenTimePoint? {
        if (points.isEmpty()) return null
        return points.maxWith(compareBy<DailyScreenTimePoint> { it.totalMinutes }.thenBy { it.date })
    }

    fun periodOverPeriodDeltaPercent(
        currentTotalMinutes: Int,
        priorTotalMinutes: Int,
        priorHasData: Boolean,
    ): Int? {
        if (!priorHasData) return null
        if (priorTotalMinutes <= 0) return null
        val current = currentTotalMinutes.coerceAtLeast(0)
        val delta = ((current - priorTotalMinutes).toDouble() / priorTotalMinutes.toDouble()) * 100.0
        return delta.roundToInt()
    }

    fun priorPeriodHasData(
        today: LocalDate,
        periodDays: Int,
        observedDates: Set<LocalDate>,
    ): Boolean {
        val priorEnd = today.minusDays(periodDays.toLong())
        val priorStart = today.minusDays((periodDays * 2L) - 1L)
        return observedDates.any { date -> !date.isBefore(priorStart) && !date.isAfter(priorEnd) }
    }

    fun summarize(
        today: LocalDate,
        days: Int,
        minutesByDate: Map<LocalDate, Int>,
        observedDates: Set<LocalDate> = minutesByDate.keys,
        includeWeekDelta: Boolean = true,
    ): ScreenTimePeriodSummary {
        val points = contiguousSeries(today, days, minutesByDate)
        val total = totalMinutes(points)
        val weekPoints = contiguousSeries(today, DAYS_7, minutesByDate)
        val priorWeekPoints = contiguousSeries(today.minusDays(DAYS_7.toLong()), DAYS_7, minutesByDate)
        val delta = if (includeWeekDelta) {
            periodOverPeriodDeltaPercent(
                currentTotalMinutes = totalMinutes(weekPoints),
                priorTotalMinutes = totalMinutes(priorWeekPoints),
                priorHasData = priorPeriodHasData(today, DAYS_7, observedDates),
            )
        } else {
            null
        }
        return ScreenTimePeriodSummary(
            points = points,
            totalMinutes = total,
            averageMinutes = averageMinutes(points),
            averageMinutesExact = averageMinutesExact(points),
            bestDay = bestDay(points),
            peakDay = peakDay(points),
            deltaPercent = delta,
        )
    }

    fun labelIndexes(dayCount: Int): List<Int> {
        if (dayCount <= 0) return emptyList()
        if (dayCount <= DAYS_7) return (0 until dayCount).toList()
        val step = if (dayCount >= 28) 6 else 5
        val indexes = mutableListOf(0)
        var next = step
        while (next < dayCount - 1) {
            indexes += next
            next += step
        }
        if (indexes.last() != dayCount - 1) indexes += dayCount - 1
        return indexes
    }
}
