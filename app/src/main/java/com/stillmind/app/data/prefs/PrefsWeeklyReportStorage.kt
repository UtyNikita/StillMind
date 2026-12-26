package com.stillmind.app.data.prefs

import android.content.Context

class PrefsWeeklyReportStorage(context: Context) : WeeklyReportStorage {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    override fun load(): StoredWeeklyReport? {
        val text = prefs.getString(KEY_TEXT, "").orEmpty()
        val generatedAt = prefs.getLong(KEY_GENERATED_AT, 0L)
        if (text.isBlank() || generatedAt <= 0L) return null
        return StoredWeeklyReport(
            text = text,
            generatedAtEpochMs = generatedAt,
            fromAi = prefs.getBoolean(KEY_FROM_AI, false),
        )
    }

    override fun save(report: StoredWeeklyReport) {
        prefs.edit()
            .putString(KEY_TEXT, report.text)
            .putLong(KEY_GENERATED_AT, report.generatedAtEpochMs)
            .putBoolean(KEY_FROM_AI, report.fromAi)
            .commit()
    }

    companion object {
        const val PREFS_NAME = "stillmind_weekly_report"
        private const val KEY_TEXT = "text"
        private const val KEY_GENERATED_AT = "generated_at"
        private const val KEY_FROM_AI = "from_ai"
    }
}
