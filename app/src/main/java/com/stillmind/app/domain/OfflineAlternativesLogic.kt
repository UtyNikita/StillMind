package com.stillmind.app.domain

import kotlin.random.Random

object OfflineAlternativesLogic {
    const val MAX_CUSTOM_TITLE_LENGTH = 80

    val PRESETS: List<OfflineAlternativePreset> = listOf(
        OfflineAlternativePreset("read_5_pages", DurationBucket.QUICK_5_MIN, AlternativeCategory.MIND),
        OfflineAlternativePreset("review_flashcards", DurationBucket.QUICK_5_MIN, AlternativeCategory.MIND),
        OfflineAlternativePreset("quick_stretch", DurationBucket.QUICK_5_MIN, AlternativeCategory.BODY),
        OfflineAlternativePreset("water_and_window", DurationBucket.QUICK_5_MIN, AlternativeCategory.BODY),
        OfflineAlternativePreset("chess_puzzles", DurationBucket.MEDIUM_15_MIN, AlternativeCategory.MIND),
        OfflineAlternativePreset("short_walk", DurationBucket.MEDIUM_15_MIN, AlternativeCategory.BODY),
        OfflineAlternativePreset("write_three_thoughts", DurationBucket.MEDIUM_15_MIN, AlternativeCategory.CREATIVE),
        OfflineAlternativePreset("deep_reading", DurationBucket.LONG_30_PLUS, AlternativeCategory.MIND),
        OfflineAlternativePreset("call_someone_close", DurationBucket.LONG_30_PLUS, AlternativeCategory.SOCIAL),
        OfflineAlternativePreset("cook_or_tidy", DurationBucket.LONG_30_PLUS, AlternativeCategory.CREATIVE),
    )

    val PRESET_IDS: Set<String> = PRESETS.map { it.id }.toSet()

    fun rolloverIfNeeded(state: OfflineAlternativesState, today: String): OfflineAlternativesState {
        if (state.completionsDate == today) return state
        return state.copy(
            completionsDate = today,
            todayCompleted = 0,
        )
    }

    fun assemble(state: OfflineAlternativesState): List<OfflineAlternative> {
        val builtIns = PRESETS.map { preset ->
            OfflineAlternative(
                id = preset.id,
                presetKey = preset.id,
                durationBucket = preset.durationBucket,
                category = preset.category,
                isCustom = false,
                completedCount = state.completedCounts[preset.id] ?: 0,
                hidden = preset.id in state.hiddenPresetIds,
            )
        }
        val custom = state.customItems.map { item ->
            OfflineAlternative(
                id = item.id,
                customTitle = item.title,
                durationBucket = item.durationBucket,
                category = item.category,
                isCustom = true,
                completedCount = state.completedCounts[item.id] ?: 0,
                hidden = false,
            )
        }
        return builtIns + custom
    }

    fun visible(state: OfflineAlternativesState): List<OfflineAlternative> =
        assemble(state).filterNot { it.hidden }

    fun candidates(
        state: OfflineAlternativesState,
        durationFilter: DurationBucket?,
    ): List<OfflineAlternative> {
        val visible = visible(state)
        return if (durationFilter == null) visible else visible.filter { it.durationBucket == durationFilter }
    }

    fun pick(
        candidates: List<OfflineAlternative>,
        lastShownId: String?,
        random: Random = Random.Default,
    ): OfflineAlternative? {
        if (candidates.isEmpty()) return null
        val pool = if (candidates.size > 1 && lastShownId != null) {
            candidates.filter { it.id != lastShownId }.ifEmpty { candidates }
        } else {
            candidates
        }
        return pool[random.nextInt(pool.size)]
    }

    fun normalizeTitle(raw: String): String =
        raw.trim().replace(Regex("\\s+"), " ").take(MAX_CUSTOM_TITLE_LENGTH)

    fun addCustom(
        state: OfflineAlternativesState,
        id: String,
        title: String,
        durationBucket: DurationBucket,
        category: AlternativeCategory,
    ): OfflineAlternativesState {
        val normalized = normalizeTitle(title)
        if (normalized.isEmpty() || id.isBlank()) return state
        if (state.customItems.any { it.id == id }) return state
        return state.copy(
            customItems = state.customItems + StoredCustomAlternative(
                id = id,
                title = normalized,
                durationBucket = durationBucket,
                category = category,
            ),
        )
    }

    fun updateCustom(
        state: OfflineAlternativesState,
        id: String,
        title: String,
        durationBucket: DurationBucket,
        category: AlternativeCategory,
    ): OfflineAlternativesState {
        val normalized = normalizeTitle(title)
        if (normalized.isEmpty()) return state
        val index = state.customItems.indexOfFirst { it.id == id }
        if (index < 0) return state
        val updated = state.customItems.toMutableList()
        updated[index] = updated[index].copy(
            title = normalized,
            durationBucket = durationBucket,
            category = category,
        )
        return state.copy(customItems = updated)
    }

    fun deleteCustom(state: OfflineAlternativesState, id: String): OfflineAlternativesState {
        if (state.customItems.none { it.id == id }) return state
        return state.copy(
            customItems = state.customItems.filterNot { it.id == id },
            completedCounts = state.completedCounts - id,
            lastShownId = state.lastShownId.takeUnless { it == id },
        )
    }

    fun setHidden(
        state: OfflineAlternativesState,
        presetId: String,
        hidden: Boolean,
    ): OfflineAlternativesState {
        if (presetId !in PRESET_IDS) return state
        val hiddenIds = if (hidden) {
            state.hiddenPresetIds + presetId
        } else {
            state.hiddenPresetIds - presetId
        }
        return state.copy(
            hiddenPresetIds = hiddenIds,
            lastShownId = if (hidden && state.lastShownId == presetId) null else state.lastShownId,
        )
    }

    fun markDone(
        state: OfflineAlternativesState,
        id: String,
        today: String,
    ): OfflineAlternativesState {
        val rolled = rolloverIfNeeded(state, today)
        val exists = assemble(rolled).any { it.id == id && !it.hidden }
        if (!exists) return rolled
        val nextCount = (rolled.completedCounts[id] ?: 0) + 1
        return rolled.copy(
            completionsDate = today,
            completedCounts = rolled.completedCounts + (id to nextCount),
            todayCompleted = rolled.todayCompleted + 1,
            totalCompleted = rolled.totalCompleted + 1,
        )
    }
}
