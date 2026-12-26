package com.stillmind.app.domain

import java.time.Duration
import java.time.ZonedDateTime

object DigestSchedule {
    const val DEFAULT_HOUR = 18
    const val DEFAULT_MINUTE = 0
    val PRESET_HOURS = listOf(13, 18, 21)

    fun nextRun(hour: Int, minute: Int, now: ZonedDateTime): ZonedDateTime {
        val safeHour = hour.coerceIn(0, 23)
        val safeMinute = minute.coerceIn(0, 59)
        var target = now.withHour(safeHour)
            .withMinute(safeMinute)
            .withSecond(0)
            .withNano(0)
        if (!target.isAfter(now)) {
            target = target.plusDays(1)
        }
        return target
    }

    fun delayUntil(hour: Int, minute: Int, now: ZonedDateTime): Duration {
        return Duration.between(now, nextRun(hour, minute, now))
    }
}
