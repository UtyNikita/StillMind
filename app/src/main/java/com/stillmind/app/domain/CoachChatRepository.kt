package com.stillmind.app.domain

import com.stillmind.app.data.prefs.CoachChatStorage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.UUID

class CoachChatRepository(
    private val storage: CoachChatStorage,
    private val clock: () -> Long = { System.currentTimeMillis() },
    private val idFactory: () -> String = { UUID.randomUUID().toString() },
) {
    private val lock = Any()
    private val _state = MutableStateFlow(storage.load())
    val state: StateFlow<CoachChatState> = _state.asStateFlow()

    fun snapshot(): CoachChatState = synchronized(lock) { _state.value }

    fun setMode(mode: CoachMode) = synchronized(lock) {
        persist(_state.value.copy(mode = mode))
    }

    fun append(message: CoachMessage): CoachChatState = synchronized(lock) {
        val nextMessages = CoachHistoryLogic.retain(_state.value.messages + message)
        val (older, _) = CoachHistoryLogic.window(nextMessages)
        val summary = if (older.isBlank()) {
            _state.value.olderSummary
        } else {
            CoachHistoryLogic.mergeSummary(_state.value.olderSummary, older)
        }
        persist(_state.value.copy(messages = nextMessages, olderSummary = summary))
        return _state.value
    }

    fun addUserMessage(text: String, crisis: Boolean): CoachMessage = synchronized(lock) {
        val message = CoachMessage(
            id = idFactory(),
            role = CoachRole.USER,
            text = text.trim(),
            createdAtMillis = clock(),
            fromAi = false,
            crisis = crisis,
        )
        append(message)
        message
    }

    fun addAssistantMessage(
        text: String,
        fromAi: Boolean,
        suggestions: List<CoachSuggestion> = emptyList(),
        crisis: Boolean = false,
        error: Boolean = false,
    ): CoachMessage = synchronized(lock) {
        val message = CoachMessage(
            id = idFactory(),
            role = CoachRole.ASSISTANT,
            text = text.trim(),
            createdAtMillis = clock(),
            fromAi = fromAi,
            crisis = crisis,
            suggestions = suggestions,
            error = error,
        )
        append(message)
        message
    }

    fun markSuggestion(messageId: String, suggestionId: String, status: CoachSuggestionStatus) = synchronized(lock) {
        val next = _state.value.messages.map { message ->
            if (message.id != messageId) {
                message
            } else {
                message.copy(
                    suggestions = message.suggestions.map { suggestion ->
                        if (suggestion.id == suggestionId) suggestion.copy(status = status) else suggestion
                    },
                )
            }
        }
        persist(_state.value.copy(messages = next))
    }

    fun clear() = synchronized(lock) {
        persist(CoachChatState(mode = _state.value.mode))
    }

    fun newId(): String = idFactory()

    private fun persist(state: CoachChatState) {
        storage.save(state)
        _state.value = state
    }
}
