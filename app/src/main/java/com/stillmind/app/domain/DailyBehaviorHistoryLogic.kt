package com.stillmind.app.domain

import java.time.LocalDate

data class DailyBehaviorPoint(
    val date: LocalDate,
    val pauseClosed: Int = 0,
    val pauseContinued: Int = 0,
    val alternativesCompleted: Int = 0,
)

data class WeeklyBehaviorTotals(
    val pauseClosed: Int,
    val pauseContinued: Int,
    val alternativesCompleted: Int,
)

object DailyBehaviorHistoryLogic {
    const val RETENTION_DAYS = 30

    fun retain(
        points: List<DailyBehaviorPoint>,
        today: LocalDate,
        retentionDays: Int = RETENTION_DAYS,
    ): List<DailyBehaviorPoint> {
        val window = retentionDays.coerceAtLeast(1)
        val start = today.minusDays((window - 1).toLong())
        return points
            .filter { point -> !point.date.isBefore(start) && !point.date.isAfter(today) }
            .groupBy { it.date }
            .map { (date, group) ->
                DailyBehaviorPoint(
                    date = date,
                    pauseClosed = group.maxOf { it.pauseClosed.coerceAtLeast(0) },
                    pauseContinued = group.maxOf { it.pauseContinued.coerceAtLeast(0) },
                    alternativesCompleted = group.maxOf { it.alternativesCompleted.coerceAtLeast(0) },
                )
            }
            .sortedBy { it.date }
    }

    fun upsert(
        points: List<DailyBehaviorPoint>,
        incoming: DailyBehaviorPoint,
        today: LocalDate,
    ): List<DailyBehaviorPoint> {
        val current = points.firstOrNull { it.date == incoming.date }
        val merged = DailyBehaviorPoint(
            date = incoming.date,
            pauseClosed = maxOf(current?.pauseClosed ?: 0, incoming.pauseClosed.coerceAtLeast(0)),
            pauseContinued = maxOf(current?.pauseContinued ?: 0, incoming.pauseContinued.coerceAtLeast(0)),
            alternativesCompleted = maxOf(
                current?.alternativesCompleted ?: 0,
                incoming.alternativesCompleted.coerceAtLeast(0),
            ),
        )
        val without = points.filterNot { it.date == incoming.date }
        return retain(without + merged, today)
    }

    fun last7Days(points: List<DailyBehaviorPoint>, today: LocalDate): WeeklyBehaviorTotals {
        val start = today.minusDays(6)
        val window = points.filter { !it.date.isBefore(start) && !it.date.isAfter(today) }
        return WeeklyBehaviorTotals(
            pauseClosed = window.sumOf { it.pauseClosed.coerceAtLeast(0) },
            pauseContinued = window.sumOf { it.pauseContinued.coerceAtLeast(0) },
            alternativesCompleted = window.sumOf { it.alternativesCompleted.coerceAtLeast(0) },
        )
    }
}
