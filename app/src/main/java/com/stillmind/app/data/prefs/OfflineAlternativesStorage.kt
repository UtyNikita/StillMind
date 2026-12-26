package com.stillmind.app.data.prefs

import com.stillmind.app.domain.OfflineAlternativesState

interface OfflineAlternativesStorage {
    fun load(): OfflineAlternativesState
    fun save(state: OfflineAlternativesState)
}

class InMemoryOfflineAlternativesStorage(
    initial: OfflineAlternativesState = OfflineAlternativesState(),
) : OfflineAlternativesStorage {
    @Volatile
    var stored: OfflineAlternativesState = initial
        private set

    override fun load(): OfflineAlternativesState = stored

    override fun save(state: OfflineAlternativesState) {
        stored = state
    }
}
