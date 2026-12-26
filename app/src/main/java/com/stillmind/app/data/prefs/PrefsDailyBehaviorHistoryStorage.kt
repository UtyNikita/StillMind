package com.stillmind.app.data.prefs

import android.content.Context
import com.stillmind.app.domain.DailyBehaviorPoint
import java.time.LocalDate

class PrefsDailyBehaviorHistoryStorage(context: Context) : DailyBehaviorHistoryStorage {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    override fun load(): List<DailyBehaviorPoint> {
        val raw = prefs.getString(KEY_DAYS, "").orEmpty()
        if (raw.isBlank()) return emptyList()
        return raw.lineSequence().mapNotNull { line ->
            val parts = line.split('|')
            if (parts.size != 4) return@mapNotNull null
            val date = runCatching { LocalDate.parse(parts[0]) }.getOrNull() ?: return@mapNotNull null
            DailyBehaviorPoint(
                date = date,
                pauseClosed = parts[1].toIntOrNull()?.coerceAtLeast(0) ?: return@mapNotNull null,
                pauseContinued = parts[2].toIntOrNull()?.coerceAtLeast(0) ?: return@mapNotNull null,
                alternativesCompleted = parts[3].toIntOrNull()?.coerceAtLeast(0) ?: return@mapNotNull null,
            )
        }.toList()
    }

    override fun save(points: List<DailyBehaviorPoint>) {
        val payload = points.sortedBy { it.date }.joinToString(separator = "\n") { point ->
            "${point.date}|${point.pauseClosed.coerceAtLeast(0)}|${point.pauseContinued.coerceAtLeast(0)}|${point.alternativesCompleted.coerceAtLeast(0)}"
        }
        prefs.edit().putString(KEY_DAYS, payload).commit()
    }

    companion object {
        const val PREFS_NAME = "stillmind_daily_behavior_history"
        private const val KEY_DAYS = "days"
    }
}
