package com.stillmind.app.data.prefs

import android.content.Context
import com.stillmind.app.domain.OnboardingRecord
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class OnboardingStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val _record = MutableStateFlow(read())
    val record: StateFlow<OnboardingRecord> = _record.asStateFlow()

    fun snapshot(): OnboardingRecord = _record.value

    fun save(record: OnboardingRecord) {
        prefs.edit()
            .putBoolean(KEY_COMPLETED, record.completed)
            .putBoolean(KEY_WHATS_NEW, record.whatsNewSeen)
            .putBoolean(KEY_REPLAY, record.replayRequested)
            .apply()
        _record.value = record
    }

    private fun read(): OnboardingRecord = OnboardingRecord(
        completed = prefs.getBoolean(KEY_COMPLETED, false),
        whatsNewSeen = prefs.getBoolean(KEY_WHATS_NEW, false),
        replayRequested = prefs.getBoolean(KEY_REPLAY, false),
    )

    companion object {
        const val PREFS_NAME = "stillmind_onboarding"
        private const val KEY_COMPLETED = "completed"
        private const val KEY_WHATS_NEW = "whats_new_seen"
        private const val KEY_REPLAY = "replay_requested"
    }
}
