package com.stillmind.app.data.prefs

import com.stillmind.app.domain.LeisurePlanState

interface LeisurePlanStorage {
    fun load(): LeisurePlanState
    fun save(state: LeisurePlanState)
}

class InMemoryLeisurePlanStorage(
    initial: LeisurePlanState = LeisurePlanState(),
) : LeisurePlanStorage {
    @Volatile
    var stored: LeisurePlanState = initial
        private set

    override fun load(): LeisurePlanState = stored

    override fun save(state: LeisurePlanState) {
        stored = state
    }
}
