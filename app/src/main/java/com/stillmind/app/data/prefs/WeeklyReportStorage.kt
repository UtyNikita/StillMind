package com.stillmind.app.data.prefs

data class StoredWeeklyReport(
    val text: String,
    val generatedAtEpochMs: Long,
    val fromAi: Boolean,
)

interface WeeklyReportStorage {
    fun load(): StoredWeeklyReport?
    fun save(report: StoredWeeklyReport)
}

class InMemoryWeeklyReportStorage(
    initial: StoredWeeklyReport? = null,
) : WeeklyReportStorage {
    @Volatile
    var stored: StoredWeeklyReport? = initial
        private set

    override fun load(): StoredWeeklyReport? = stored

    override fun save(report: StoredWeeklyReport) {
        stored = report
    }
}
