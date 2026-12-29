package com.stillmind.app.domain

object CoachHistoryLogic {
    const val MAX_RECENT_MESSAGES = 20
    const val MAX_SUMMARY_CHARS = 600
    const val MAX_STORED_MESSAGES = 200

    fun window(
        messages: List<CoachMessage>,
        maxRecent: Int = MAX_RECENT_MESSAGES,
    ): Pair<String, List<CoachMessage>> {
        val conversational = messages.filter { it.role != CoachRole.SYSTEM && !it.error }
        if (conversational.size <= maxRecent) {
            return "" to conversational
        }
        val older = conversational.dropLast(maxRecent)
        val recent = conversational.takeLast(maxRecent)
        return summarize(older) to recent
    }

    fun retain(messages: List<CoachMessage>): List<CoachMessage> {
        if (messages.size <= MAX_STORED_MESSAGES) return messages
        return messages.takeLast(MAX_STORED_MESSAGES)
    }

    fun summarize(older: List<CoachMessage>): String {
        if (older.isEmpty()) return ""
        val lines = older.map { message ->
            val who = if (message.role == CoachRole.USER) "U" else "C"
            val snippet = message.text.replace('\n', ' ').trim().take(80)
            "$who: $snippet"
        }
        val joined = lines.joinToString(" | ")
        return if (joined.length <= MAX_SUMMARY_CHARS) joined else joined.take(MAX_SUMMARY_CHARS - 1) + "…"
    }

    fun mergeSummary(previous: String, incoming: String): String {
        val combined = listOf(previous.trim(), incoming.trim()).filter { it.isNotEmpty() }.joinToString(" | ")
        if (combined.isEmpty()) return ""
        return if (combined.length <= MAX_SUMMARY_CHARS) combined else combined.takeLast(MAX_SUMMARY_CHARS)
    }
}
