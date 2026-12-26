package com.stillmind.app.data.prefs

import com.stillmind.app.domain.MindfulnessPauseState

interface MindfulnessPauseStorage {
    fun load(): MindfulnessPauseState
    fun save(state: MindfulnessPauseState)
}

class InMemoryMindfulnessPauseStorage(
    initial: MindfulnessPauseState = MindfulnessPauseState(),
) : MindfulnessPauseStorage {
    @Volatile
    var stored: MindfulnessPauseState = initial
        private set

    override fun load(): MindfulnessPauseState = stored

    override fun save(state: MindfulnessPauseState) {
        stored = state
    }
}
