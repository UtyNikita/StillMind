package com.stillmind.app.domain

enum class RelapseTrigger {
    BOREDOM,
    FATIGUE,
    STRESS,
    HABIT,
    PROCRASTINATION,
}

enum class TimeOfDayBucket {
    MORNING,
    AFTERNOON,
    EVENING,
    NIGHT,
}

data class TriggerLogEntry(
    val id: String,
    val trigger: RelapseTrigger,
    val timestampMillis: Long,
    val appPackage: String? = null,
    val note: String? = null,
)

data class TriggerAnalytics(
    val counts: Map<RelapseTrigger, Int>,
    val total: Int,
    val topTrigger: RelapseTrigger?,
    val peakTimeOfDay: TimeOfDayBucket?,
) {
    companion object {
        val EMPTY = TriggerAnalytics(
            counts = RelapseTrigger.entries.associateWith { 0 },
            total = 0,
            topTrigger = null,
            peakTimeOfDay = null,
        )
    }
}
