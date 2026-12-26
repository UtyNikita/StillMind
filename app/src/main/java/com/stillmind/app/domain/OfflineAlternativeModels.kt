package com.stillmind.app.domain

enum class DurationBucket {
    QUICK_5_MIN,
    MEDIUM_15_MIN,
    LONG_30_PLUS,
}

enum class AlternativeCategory {
    MIND,
    BODY,
    SOCIAL,
    CREATIVE,
}

data class OfflineAlternative(
    val id: String,
    val presetKey: String? = null,
    val customTitle: String = "",
    val durationBucket: DurationBucket,
    val category: AlternativeCategory,
    val isCustom: Boolean,
    val completedCount: Int = 0,
    val hidden: Boolean = false,
) {
    val isBuiltIn: Boolean get() = !isCustom
}

data class OfflineAlternativesState(
    val customItems: List<StoredCustomAlternative> = emptyList(),
    val hiddenPresetIds: Set<String> = emptySet(),
    val completedCounts: Map<String, Int> = emptyMap(),
    val lastShownId: String? = null,
    val completionsDate: String = "",
    val todayCompleted: Int = 0,
    val totalCompleted: Int = 0,
)

data class StoredCustomAlternative(
    val id: String,
    val title: String,
    val durationBucket: DurationBucket,
    val category: AlternativeCategory,
)

data class OfflineAlternativePreset(
    val id: String,
    val durationBucket: DurationBucket,
    val category: AlternativeCategory,
)
