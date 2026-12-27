package com.stillmind.app.data.prefs

import android.content.Context
import com.stillmind.app.domain.LeisurePlanCodec
import com.stillmind.app.domain.LeisurePlanState

class PrefsLeisurePlanStorage(context: Context) : LeisurePlanStorage {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    override fun load(): LeisurePlanState = LeisurePlanCodec.decode(prefs.getString(KEY_STATE, "").orEmpty())

    override fun save(state: LeisurePlanState) {
        prefs.edit()
            .putString(KEY_STATE, LeisurePlanCodec.encode(state))
            .commit()
    }

    companion object {
        const val PREFS_NAME = "stillmind_leisure_plan"
        private const val KEY_STATE = "state"
    }
}
