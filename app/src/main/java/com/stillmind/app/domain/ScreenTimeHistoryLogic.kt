package com.stillmind.app.domain

import java.time.LocalDate

object ScreenTimeHistoryLogic {
    const val RETENTION_DAYS = 30

    fun retain(
        values: Map<LocalDate, Int>,
        today: LocalDate,
        retentionDays: Int = RETENTION_DAYS,
    ): Map<LocalDate, Int> {
        val window = retentionDays.coerceAtLeast(1)
        val start = today.minusDays((window - 1).toLong())
        return values
            .filterKeys { date -> !date.isBefore(start) && !date.isAfter(today) }
            .mapValues { (_, minutes) -> minutes.coerceAtLeast(0) }
            .toSortedMap()
    }

    fun merge(
        live: Map<LocalDate, Int>,
        cached: Map<LocalDate, Int>,
        today: LocalDate,
        retentionDays: Int = RETENTION_DAYS,
    ): Map<LocalDate, Int> {
        val retainedLive = retain(live, today, retentionDays)
        val retainedCached = retain(cached, today, retentionDays)
        val dates = retainedLive.keys + retainedCached.keys
        return dates.associateWith { date ->
            maxOf(retainedLive[date] ?: 0, retainedCached[date] ?: 0)
        }.toSortedMap()
    }

    fun observedDates(
        live: Map<LocalDate, Int>,
        cached: Map<LocalDate, Int>,
        today: LocalDate,
        retentionDays: Int = RETENTION_DAYS,
    ): Set<LocalDate> {
        val retainedLive = retain(live, today, retentionDays)
        val retainedCached = retain(cached, today, retentionDays)
        return retainedLive.keys + retainedCached.keys
    }
}
