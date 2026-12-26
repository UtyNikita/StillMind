package com.stillmind.app.domain

import com.stillmind.app.data.prefs.StoredWeeklyReport
import com.stillmind.app.data.prefs.WeeklyReportStorage

class WeeklyReportRepository(
    private val storage: WeeklyReportStorage,
    private val clock: () -> Long = { System.currentTimeMillis() },
) {
    fun snapshot(): StoredWeeklyReport? = storage.load()

    fun save(text: String, fromAi: Boolean): StoredWeeklyReport {
        val report = StoredWeeklyReport(
            text = text.trim(),
            generatedAtEpochMs = clock(),
            fromAi = fromAi,
        )
        storage.save(report)
        return report
    }
}
