package com.stillmind.app.data.prefs

import android.content.Context
import java.time.LocalDate

class PrefsScreenTimeHistoryStorage(context: Context) : ScreenTimeHistoryStorage {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    override fun load(): Map<LocalDate, Int> {
        val raw = prefs.getString(KEY_DAYS, "").orEmpty()
        if (raw.isBlank()) return emptyMap()
        return raw.lineSequence().mapNotNull { line ->
            val separator = line.lastIndexOf('=')
            if (separator <= 0) return@mapNotNull null
            val date = runCatching { LocalDate.parse(line.substring(0, separator)) }.getOrNull()
                ?: return@mapNotNull null
            val minutes = line.substring(separator + 1).toIntOrNull() ?: return@mapNotNull null
            date to minutes.coerceAtLeast(0)
        }.toMap()
    }

    override fun save(values: Map<LocalDate, Int>) {
        val payload = values.entries
            .sortedBy { it.key }
            .joinToString(separator = "\n") { "${it.key}=${it.value.coerceAtLeast(0)}" }
        prefs.edit().putString(KEY_DAYS, payload).commit()
    }

    companion object {
        const val PREFS_NAME = "stillmind_screen_time_history"
        private const val KEY_DAYS = "daily_minutes"
    }
}
