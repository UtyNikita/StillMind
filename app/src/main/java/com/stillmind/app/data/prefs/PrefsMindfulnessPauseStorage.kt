package com.stillmind.app.data.prefs

import android.content.Context
import com.stillmind.app.domain.MindfulnessPauseLogic
import com.stillmind.app.domain.MindfulnessPauseState

class PrefsMindfulnessPauseStorage(context: Context) : MindfulnessPauseStorage {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    override fun load(): MindfulnessPauseState {
        return MindfulnessPauseState(
            enabled = prefs.getBoolean(KEY_ENABLED, false),
            monitoredPackages = prefs.getStringSet(KEY_PACKAGES, emptySet())?.toSet().orEmpty(),
            pauseDurationSeconds = MindfulnessPauseLogic.normalizeDuration(
                prefs.getInt(KEY_DURATION, MindfulnessPauseLogic.DEFAULT_PAUSE_SECONDS),
            ),
            allowedUntilEpochMs = decodeLongMap(prefs.getString(KEY_ALLOWED, "").orEmpty()),
            countersDate = prefs.getString(KEY_COUNTERS_DATE, "").orEmpty(),
            attemptsByPackage = decodeIntMap(prefs.getString(KEY_ATTEMPTS, "").orEmpty()),
            preventedCount = prefs.getInt(KEY_PREVENTED, 0),
            continuedCount = prefs.getInt(KEY_CONTINUED, 0),
        )
    }

    override fun save(state: MindfulnessPauseState) {
        prefs.edit()
            .putBoolean(KEY_ENABLED, state.enabled)
            .putStringSet(KEY_PACKAGES, state.monitoredPackages)
            .putInt(KEY_DURATION, MindfulnessPauseLogic.normalizeDuration(state.pauseDurationSeconds))
            .putString(KEY_ALLOWED, encodeLongMap(state.allowedUntilEpochMs))
            .putString(KEY_COUNTERS_DATE, state.countersDate)
            .putString(KEY_ATTEMPTS, encodeIntMap(state.attemptsByPackage))
            .putInt(KEY_PREVENTED, state.preventedCount)
            .putInt(KEY_CONTINUED, state.continuedCount)
            .commit()
    }

    companion object {
        const val PREFS_NAME = "stillmind_mindfulness_pause"
        private const val KEY_ENABLED = "enabled"
        private const val KEY_PACKAGES = "monitored_packages"
        private const val KEY_DURATION = "pause_duration_seconds"
        private const val KEY_ALLOWED = "allowed_until"
        private const val KEY_COUNTERS_DATE = "counters_date"
        private const val KEY_ATTEMPTS = "attempts_by_package"
        private const val KEY_PREVENTED = "prevented_count"
        private const val KEY_CONTINUED = "continued_count"

        internal fun encodeLongMap(values: Map<String, Long>): String =
            values.entries.joinToString(separator = "\n") { "${it.key}=${it.value}" }

        internal fun encodeIntMap(values: Map<String, Int>): String =
            values.entries.joinToString(separator = "\n") { "${it.key}=${it.value}" }

        internal fun decodeLongMap(raw: String): Map<String, Long> {
            if (raw.isBlank()) return emptyMap()
            return raw.lineSequence().mapNotNull { line ->
                val separator = line.lastIndexOf('=')
                if (separator <= 0) return@mapNotNull null
                val key = line.substring(0, separator)
                val value = line.substring(separator + 1).toLongOrNull() ?: return@mapNotNull null
                key to value
            }.toMap()
        }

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
