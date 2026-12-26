package com.stillmind.app.domain

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

object TriggerLogLogic {
    const val MAX_ENTRIES = 200
    const val RETENTION_DAYS = 30L
    const val NOTE_MAX_LENGTH = 140

    fun timeOfDay(timestampMillis: Long, zoneId: ZoneId): TimeOfDayBucket {
        val hour = Instant.ofEpochMilli(timestampMillis).atZone(zoneId).hour
        return when (hour) {
            in 6..11 -> TimeOfDayBucket.MORNING
            in 12..17 -> TimeOfDayBucket.AFTERNOON
            in 18..22 -> TimeOfDayBucket.EVENING
            else -> TimeOfDayBucket.NIGHT
        }
    }

    fun startOfDayMillis(date: LocalDate, zoneId: ZoneId): Long =
        date.atStartOfDay(zoneId).toInstant().toEpochMilli()

    fun entriesForToday(
        entries: List<TriggerLogEntry>,
        nowMillis: Long,
        zoneId: ZoneId,
    ): List<TriggerLogEntry> {
        val today = Instant.ofEpochMilli(nowMillis).atZone(zoneId).toLocalDate()
        val start = startOfDayMillis(today, zoneId)
        val end = startOfDayMillis(today.plusDays(1), zoneId)
        return entries.filter { it.timestampMillis in start until end }
            .sortedByDescending { it.timestampMillis }
    }

    fun entriesForLast7Days(
        entries: List<TriggerLogEntry>,
        nowMillis: Long,
        zoneId: ZoneId,
    ): List<TriggerLogEntry> {
        val today = Instant.ofEpochMilli(nowMillis).atZone(zoneId).toLocalDate()
        val start = startOfDayMillis(today.minusDays(6), zoneId)
        val end = startOfDayMillis(today.plusDays(1), zoneId)
        return entries.filter { it.timestampMillis in start until end }
            .sortedByDescending { it.timestampMillis }
    }

    fun retain(
        entries: List<TriggerLogEntry>,
        nowMillis: Long,
        zoneId: ZoneId,
    ): List<TriggerLogEntry> {
        val today = Instant.ofEpochMilli(nowMillis).atZone(zoneId).toLocalDate()
        val cutoff = startOfDayMillis(today.minusDays(RETENTION_DAYS - 1), zoneId)
        return entries
            .filter { it.timestampMillis >= cutoff }
            .sortedByDescending { it.timestampMillis }
            .take(MAX_ENTRIES)
            .sortedBy { it.timestampMillis }
    }

    fun summarize(entries: List<TriggerLogEntry>, zoneId: ZoneId): TriggerAnalytics {
        if (entries.isEmpty()) return TriggerAnalytics.EMPTY
        val counts = RelapseTrigger.entries.associateWith { trigger ->
            entries.count { it.trigger == trigger }
        }
        val topTrigger = pickTopTrigger(entries, counts)
        val peak = pickPeakTimeOfDay(entries, zoneId)
        return TriggerAnalytics(
            counts = counts,
            total = entries.size,
            topTrigger = topTrigger,
            peakTimeOfDay = peak,
        )
    }

    fun sanitizeNote(note: String?): String? {
        val trimmed = note?.trim().orEmpty()
        if (trimmed.isEmpty()) return null
        return trimmed.take(NOTE_MAX_LENGTH)
    }

    fun sanitizePackage(appPackage: String?): String? =
        appPackage?.trim()?.takeIf { it.isNotEmpty() }

    private fun pickTopTrigger(
        entries: List<TriggerLogEntry>,
        counts: Map<RelapseTrigger, Int>,
    ): RelapseTrigger? {
        val max = counts.values.maxOrNull() ?: return null
        if (max <= 0) return null
        val tied = counts.filterValues { it == max }.keys
        return entries
            .filter { it.trigger in tied }
            .maxByOrNull { it.timestampMillis }
            ?.trigger
    }

    private fun pickPeakTimeOfDay(
        entries: List<TriggerLogEntry>,
        zoneId: ZoneId,
    ): TimeOfDayBucket? {
        if (entries.isEmpty()) return null
        val counts = TimeOfDayBucket.entries.associateWith { bucket ->
            entries.count { timeOfDay(it.timestampMillis, zoneId) == bucket }
        }
        val max = counts.values.maxOrNull() ?: return null
        if (max <= 0) return null
        val tied = counts.filterValues { it == max }.keys
        return entries
            .filter { timeOfDay(it.timestampMillis, zoneId) in tied }
            .maxByOrNull { it.timestampMillis }
            ?.let { timeOfDay(it.timestampMillis, zoneId) }
    }
}
