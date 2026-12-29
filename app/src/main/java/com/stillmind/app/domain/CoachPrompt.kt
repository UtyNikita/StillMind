package com.stillmind.app.domain

object CoachPrompt {
    fun systemPrompt(
        base: String,
        modeInstruction: String,
        contextSummary: String,
        olderSummary: String,
        crisis: Boolean,
        crisisInstruction: String,
        suggestionInstruction: String,
    ): String {
        return buildString {
            append(base.trim())
            if (modeInstruction.isNotBlank()) {
                append("\n")
                append(modeInstruction.trim())
            }
            append("\n")
            append(suggestionInstruction.trim())
            append("\nContext: ")
            append(contextSummary)
            if (olderSummary.isNotBlank()) {
                append("\nEarlier chat: ")
                append(olderSummary)
            }
            if (crisis) {
                append("\n")
                append(crisisInstruction.trim())
            }
        }
    }
}
