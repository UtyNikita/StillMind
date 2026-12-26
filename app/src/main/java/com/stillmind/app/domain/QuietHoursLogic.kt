package com.stillmind.app.domain

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.util.UUID

object QuietHoursLogic {
    val WEEKDAYS: Set<Int> = setOf(
        DayOfWeek.MONDAY.value,
        DayOfWeek.TUESDAY.value,
        DayOfWeek.WEDNESDAY.value,
        DayOfWeek.THURSDAY.value,
        DayOfWeek.FRIDAY.value,
    )
    val ALL_DAYS: Set<Int> = DayOfWeek.entries.map { it.value }.toSet()

    const val MORNING_FOCUS_ID = "morning_focus"
    const val SLEEP_NIGHT_ID = "sleep_night"

    fun defaultWindows(): List<QuietHoursWindow> = listOf(
        QuietHoursWindow(
            id = MORNING_FOCUS_ID,
            preset = QuietHoursPreset.MORNING_FOCUS,
            startHour = 8,
            startMinute = 0,
            endHour = 13,
            endMinute = 0,
            daysOfWeek = WEEKDAYS,
            enabled = true,
        ),
        QuietHoursWindow(
            id = SLEEP_NIGHT_ID,
            preset = QuietHoursPreset.SLEEP_NIGHT,
            startHour = 22,
            startMinute = 30,
            endHour = 8,
            endMinute = 0,
            daysOfWeek = ALL_DAYS,
            enabled = true,
        ),
    )

    fun newCustomWindow(
        name: String = "",
        startHour: Int = 9,
        startMinute: Int = 0,
        endHour: Int = 17,
        endMinute: Int = 0,
        daysOfWeek: Set<Int> = ALL_DAYS,
    ): QuietHoursWindow = QuietHoursWindow(
        id = UUID.randomUUID().toString(),
        name = name,
        preset = QuietHoursPreset.CUSTOM,
        startHour = startHour,
        startMinute = startMinute,
        endHour = endHour,
        endMinute = endMinute,
        daysOfWeek = normalizeDays(daysOfWeek),
        enabled = true,
    )

    fun toMinutes(hour: Int, minute: Int): Int =
        hour.coerceIn(0, 23) * 60 + minute.coerceIn(0, 59)

    fun normalizeDays(days: Set<Int>): Set<Int> =
        days.filter { it in 1..7 }.toSet()

    fun isOvernight(window: QuietHoursWindow): Boolean =
        window.startMinutes >= window.endMinutes

    fun contains(window: QuietHoursWindow, dateTime: LocalDateTime): Boolean {
        if (!window.enabled) return false
        val days = normalizeDays(window.daysOfWeek)
        if (days.isEmpty()) return false
        val nowMinutes = toMinutes(dateTime.hour, dateTime.minute)
        val start = window.startMinutes
        val end = window.endMinutes
        val today = dateTime.dayOfWeek.value
        val yesterday = dateTime.minusDays(1).dayOfWeek.value
        return if (start < end) {
            today in days && nowMinutes >= start && nowMinutes < end
        } else {
            val startedToday = today in days && nowMinutes >= start
            val continuedFromYesterday = yesterday in days && nowMinutes < end
            startedToday || continuedFromYesterday
        }
    }

    fun matchingWindows(
        settings: QuietHoursSettings,
        dateTime: LocalDateTime,
    ): List<QuietHoursWindow> {
        if (!settings.enabled) return emptyList()
        return settings.windows.filter { contains(it, dateTime) }
    }

    fun isActive(settings: QuietHoursSettings, dateTime: LocalDateTime): Boolean =
        matchingWindows(settings, dateTime).isNotEmpty()

    fun windowEndAt(window: QuietHoursWindow, now: LocalDateTime): LocalDateTime {
        val endTime = LocalTime.of(window.endHour.coerceIn(0, 23), window.endMinute.coerceIn(0, 59))
        val nowMinutes = toMinutes(now.hour, now.minute)
        return if (!isOvernight(window) || nowMinutes < window.endMinutes) {
            LocalDateTime.of(now.toLocalDate(), endTime)
        } else {
            LocalDateTime.of(now.toLocalDate().plusDays(1), endTime)
        }
    }

    fun status(settings: QuietHoursSettings, now: LocalDateTime): QuietHoursStatus {
        if (!settings.enabled) return QuietHoursStatus.Off
        val matching = matchingWindows(settings, now)
        if (matching.isNotEmpty()) {
            val current = matching.maxBy { windowEndAt(it, now) }
            return QuietHoursStatus.Active(
                window = current,
                endsAt = windowEndAt(current, now),
            )
        }
        val next = nextOccurrence(settings, now) ?: return QuietHoursStatus.Inactive()
        return QuietHoursStatus.Inactive(
            nextWindow = next.first,
            nextStartsAt = next.second,
        )
    }

    fun nextOccurrence(
        settings: QuietHoursSettings,
        now: LocalDateTime,
    ): Pair<QuietHoursWindow, LocalDateTime>? {
        if (!settings.enabled) return null
        var best: Pair<QuietHoursWindow, LocalDateTime>? = null
        val startDate = now.toLocalDate()
        for (offset in 0..7) {
            val date = startDate.plusDays(offset.toLong())
            settings.windows.forEach { window ->
                if (!window.enabled) return@forEach
                if (date.dayOfWeek.value !in normalizeDays(window.daysOfWeek)) return@forEach
                val startAt = LocalDateTime.of(
                    date,
                    LocalTime.of(window.startHour.coerceIn(0, 23), window.startMinute.coerceIn(0, 59)),
                )
                if (!startAt.isAfter(now)) return@forEach
                val currentBest = best
                if (currentBest == null || startAt.isBefore(currentBest.second)) {
                    best = window to startAt
                }
            }
        }
        return best
    }

    fun shouldSilenceNotification(
        packageName: String,
        ownPackage: String,
        settings: QuietHoursSettings,
        noisyPackages: Set<String>,
        now: LocalDateTime,
        exempt: Boolean,
    ): Boolean {
        if (!isActive(settings, now)) return false
        if (packageName.isBlank() || packageName == ownPackage) return false
        if (exempt) return false
        // Apps outside the noisy list stay allowed only when that list is configured.
        // An empty noisy list means Quiet Hours still silences every other app.
        if (settings.allowWhitelistedApps && noisyPackages.isNotEmpty() && packageName !in noisyPackages) {
            return false
        }
        return true
    }

    fun sanitizeWindow(window: QuietHoursWindow): QuietHoursWindow = window.copy(
        name = window.name.trim(),
        startHour = window.startHour.coerceIn(0, 23),
        startMinute = window.startMinute.coerceIn(0, 59),
        endHour = window.endHour.coerceIn(0, 23),
        endMinute = window.endMinute.coerceIn(0, 59),
        daysOfWeek = normalizeDays(window.daysOfWeek).ifEmpty { ALL_DAYS },
    )

    fun upsertWindow(
        windows: List<QuietHoursWindow>,
        window: QuietHoursWindow,
    ): List<QuietHoursWindow> {
        val sanitized = sanitizeWindow(window)
        val index = windows.indexOfFirst { it.id == sanitized.id }
        return if (index >= 0) {
            windows.toMutableList().also { it[index] = sanitized }
        } else {
            windows + sanitized
        }
    }

    fun deleteCustomWindow(
        windows: List<QuietHoursWindow>,
        windowId: String,
    ): List<QuietHoursWindow> = windows.filterNot { it.id == windowId && it.isCustom }

    fun withWindowEnabled(
        windows: List<QuietHoursWindow>,
        windowId: String,
        enabled: Boolean,
    ): List<QuietHoursWindow> = windows.map { window ->
        if (window.id == windowId) window.copy(enabled = enabled) else window
    }

    fun coversDate(window: QuietHoursWindow, date: LocalDate): Boolean =
        date.dayOfWeek.value in normalizeDays(window.daysOfWeek)
}
