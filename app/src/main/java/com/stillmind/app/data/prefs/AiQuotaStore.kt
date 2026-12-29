package com.stillmind.app.data.prefs

import android.content.Context
import com.stillmind.app.domain.StillMindQuota

class AiQuotaStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun snapshot(): StillMindQuota? {
        if (!prefs.contains(KEY_REMAINING) || !prefs.contains(KEY_LIMIT)) return null
        val remaining = prefs.getInt(KEY_REMAINING, -1)
        val limit = prefs.getInt(KEY_LIMIT, -1)
        if (remaining < 0 || limit <= 0) return null
        val reset = prefs.getLong(KEY_RESET, 0L).takeIf { it > 0L }
        return StillMindQuota(remaining = remaining, limit = limit, resetAtEpochMillis = reset)
    }

    fun save(quota: StillMindQuota) {
        prefs.edit()
            .putInt(KEY_REMAINING, quota.remaining)
            .putInt(KEY_LIMIT, quota.limit)
            .putLong(KEY_RESET, quota.resetAtEpochMillis ?: 0L)
            .apply()
    }

    companion object {
        const val PREFS_NAME = "stillmind_ai_quota"
        private const val KEY_REMAINING = "remaining"
        private const val KEY_LIMIT = "limit"
        private const val KEY_RESET = "reset_at"
    }
}
