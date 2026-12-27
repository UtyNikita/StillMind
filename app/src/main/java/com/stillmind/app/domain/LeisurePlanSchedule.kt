package com.stillmind.app.domain

import java.time.DayOfWeek
import java.time.Duration
import java.time.ZonedDateTime

object LeisurePlanSchedule {
    const val DEFAULT_HOUR = 19
    const val DEFAULT_MINUTE = 0
    val DEFAULT_DAY: DayOfWeek = DayOfWeek.SUNDAY

    fun nextRun(
        dayOfWeek: DayOfWeek,
        hour: Int,
        minute: Int,
        now: ZonedDateTime,
    ): ZonedDateTime {
        val safeHour = hour.coerceIn(0, 23)
        val safeMinute = minute.coerceIn(0, 59)
        var target = now.withHour(safeHour)
            .withMinute(safeMinute)
            .withSecond(0)
            .withNano(0)
        val daysAhead = (dayOfWeek.value - now.dayOfWeek.value + 7) % 7
        target = target.plusDays(daysAhead.toLong())
        if (!target.isAfter(now)) {
            target = target.plusWeeks(1)
        }
        return target
    }

    fun delayUntil(
        dayOfWeek: DayOfWeek,
        hour: Int,
        minute: Int,
        now: ZonedDateTime,
    ): Duration = Duration.between(now, nextRun(dayOfWeek, hour, minute, now))
}
