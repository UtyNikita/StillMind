package com.stillmind.app.data.prefs

import android.content.Context
import com.stillmind.app.domain.AlternativeCategory
import com.stillmind.app.domain.DurationBucket
import com.stillmind.app.domain.OfflineAlternativesState
import com.stillmind.app.domain.StoredCustomAlternative
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

class PrefsOfflineAlternativesStorage(context: Context) : OfflineAlternativesStorage {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val json = Json { ignoreUnknownKeys = true }

    override fun load(): OfflineAlternativesState {
        return OfflineAlternativesState(
            customItems = decodeCustom(prefs.getString(KEY_CUSTOM, "").orEmpty()),
            hiddenPresetIds = prefs.getStringSet(KEY_HIDDEN, emptySet())?.toSet().orEmpty(),
            completedCounts = decodeIntMap(prefs.getString(KEY_COMPLETED, "").orEmpty()),
            lastShownId = prefs.getString(KEY_LAST_SHOWN, null)?.takeIf { it.isNotBlank() },
            completionsDate = prefs.getString(KEY_COMPLETIONS_DATE, "").orEmpty(),
            todayCompleted = prefs.getInt(KEY_TODAY, 0).coerceAtLeast(0),
            totalCompleted = prefs.getInt(KEY_TOTAL, 0).coerceAtLeast(0),
        )
    }

    override fun save(state: OfflineAlternativesState) {
        prefs.edit()
            .putString(KEY_CUSTOM, encodeCustom(state.customItems))
            .putStringSet(KEY_HIDDEN, state.hiddenPresetIds)
            .putString(KEY_COMPLETED, encodeIntMap(state.completedCounts))
            .putString(KEY_LAST_SHOWN, state.lastShownId.orEmpty())
            .putString(KEY_COMPLETIONS_DATE, state.completionsDate)
            .putInt(KEY_TODAY, state.todayCompleted.coerceAtLeast(0))
            .putInt(KEY_TOTAL, state.totalCompleted.coerceAtLeast(0))
            .commit()
    }

    private fun encodeCustom(items: List<StoredCustomAlternative>): String {
        val payload = items.map {
            StoredCustomDto(
                id = it.id,
                title = it.title,
                durationBucket = it.durationBucket.name,
                category = it.category.name,
            )
        }
        return json.encodeToString(payload)
    }

    private fun decodeCustom(raw: String): List<StoredCustomAlternative> {
        if (raw.isBlank()) return emptyList()
        val decoded = runCatching { json.decodeFromString<List<StoredCustomDto>>(raw) }.getOrDefault(emptyList())
        return decoded.mapNotNull { dto ->
            val duration = runCatching { DurationBucket.valueOf(dto.durationBucket) }.getOrNull() ?: return@mapNotNull null
            val category = runCatching { AlternativeCategory.valueOf(dto.category) }.getOrNull() ?: return@mapNotNull null
            val title = dto.title.trim()
            if (dto.id.isBlank() || title.isEmpty()) return@mapNotNull null
            StoredCustomAlternative(
                id = dto.id,
                title = title,
                durationBucket = duration,
                category = category,
            )
        }
    }

    companion object {
        const val PREFS_NAME = "stillmind_offline_alternatives"
        private const val KEY_CUSTOM = "custom_items"
        private const val KEY_HIDDEN = "hidden_preset_ids"
        private const val KEY_COMPLETED = "completed_counts"
        private const val KEY_LAST_SHOWN = "last_shown_id"
        private const val KEY_COMPLETIONS_DATE = "completions_date"
        private const val KEY_TODAY = "today_completed"
        private const val KEY_TOTAL = "total_completed"

        internal fun encodeIntMap(values: Map<String, Int>): String =
            values.entries.joinToString(separator = "\n") { "${it.key}=${it.value}" }

        internal fun decodeIntMap(raw: String): Map<String, Int> {
            if (raw.isBlank()) return emptyMap()
            return raw.lineSequence().mapNotNull { line ->
                val separator = line.lastIndexOf('=')
                if (separator <= 0) return@mapNotNull null
                val key = line.substring(0, separator)
                val value = line.substring(separator + 1).toIntOrNull() ?: return@mapNotNull null
                key to value
            }.toMap()
        }
    }
}

@Serializable
private data class StoredCustomDto(
    val id: String,
    val title: String,
    val durationBucket: String,
    val category: String,
)
