package com.stillmind.app.data.prefs

import com.stillmind.app.domain.CoachChatState

interface CoachChatStorage {
    fun load(): CoachChatState
    fun save(state: CoachChatState)
}

class InMemoryCoachChatStorage(
    initial: CoachChatState = CoachChatState(),
) : CoachChatStorage {
    @Volatile
    var stored: CoachChatState = initial
        private set

    override fun load(): CoachChatState = stored

    override fun save(state: CoachChatState) {
        stored = state
    }
}
