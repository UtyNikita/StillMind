package com.stillmind.app.data.prefs

import android.content.Context
import com.stillmind.app.domain.RelapseTrigger
import com.stillmind.app.domain.TriggerLogEntry
import com.stillmind.app.domain.TriggerLogLogic
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

class PrefsTriggerLogStorage(context: Context) : TriggerLogStorage {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val json = Json { ignoreUnknownKeys = true }

    override fun load(): List<TriggerLogEntry> {
        val raw = prefs.getString(KEY_ENTRIES, "").orEmpty()
        if (raw.isBlank()) return emptyList()
        val decoded = runCatching { json.decodeFromString<List<TriggerLogDto>>(raw) }.getOrDefault(emptyList())
        return decoded.mapNotNull { dto ->
            val trigger = runCatching { RelapseTrigger.valueOf(dto.trigger) }.getOrNull() ?: return@mapNotNull null
            if (dto.id.isBlank() || dto.timestampMillis <= 0L) return@mapNotNull null
            TriggerLogEntry(
                id = dto.id,
                trigger = trigger,
                timestampMillis = dto.timestampMillis,
                appPackage = TriggerLogLogic.sanitizePackage(dto.appPackage),
                note = TriggerLogLogic.sanitizeNote(dto.note),
            )
        }
    }

    override fun save(entries: List<TriggerLogEntry>) {
        val payload = entries.map {
            TriggerLogDto(
                id = it.id,
                trigger = it.trigger.name,
                timestampMillis = it.timestampMillis,
                appPackage = it.appPackage,
                note = it.note,
            )
        }
        prefs.edit()
            .putString(KEY_ENTRIES, json.encodeToString(payload))
            .commit()
    }

    companion object {
        const val PREFS_NAME = "stillmind_trigger_log"
        private const val KEY_ENTRIES = "entries"
    }
}

@Serializable
private data class TriggerLogDto(
    val id: String,
    val trigger: String,
    val timestampMillis: Long,
    val appPackage: String? = null,
    val note: String? = null,
)
