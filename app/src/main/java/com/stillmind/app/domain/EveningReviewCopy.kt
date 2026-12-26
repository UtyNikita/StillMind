package com.stillmind.app.domain

data class TriggerReviewFacts(
    val todayCount: Int,
    val todayBreakdown: String,
    val topTriggerLabel: String?,
    val peakTimeLabel: String?,
) {
    val hasTriggers: Boolean get() = todayCount > 0 || !topTriggerLabel.isNullOrBlank()
}

object EveningReviewCopy {
    fun userPrompt(
        basePrompt: String,
        triggerSection: String,
    ): String = listOf(basePrompt.trim(), triggerSection.trim())
        .filter { it.isNotEmpty() }
        .joinToString(separator = " ")

    fun triggerSection(
        withTriggersTemplate: String,
        withoutTriggers: String,
        facts: TriggerReviewFacts,
        noneLabel: String,
    ): String {
        if (!facts.hasTriggers) return withoutTriggers
        return withTriggersTemplate.format(
            facts.todayBreakdown.ifBlank { noneLabel },
            facts.topTriggerLabel ?: noneLabel,
            facts.peakTimeLabel ?: noneLabel,
        )
    }

    fun fallback(
        baseFallback: String,
        triggerFallback: String?,
    ): String {
        val extra = triggerFallback?.trim().orEmpty()
        return if (extra.isEmpty()) baseFallback else "$baseFallback $extra"
    }

    fun triggerFallback(
        template: String,
        facts: TriggerReviewFacts,
        suggestion: String,
        noneLabel: String,
    ): String? {
        if (!facts.hasTriggers) return null
        return template.format(
            facts.todayCount,
            facts.todayBreakdown.ifBlank { noneLabel },
            facts.topTriggerLabel ?: noneLabel,
            facts.peakTimeLabel ?: noneLabel,
            suggestion,
        )
    }

    fun formatBreakdown(
        counts: Map<RelapseTrigger, Int>,
        labelFor: (RelapseTrigger) -> String,
        itemTemplate: String,
        noneLabel: String,
    ): String {
        val parts = RelapseTrigger.entries.mapNotNull { trigger ->
            val count = counts[trigger] ?: 0
            if (count <= 0) null else itemTemplate.format(labelFor(trigger), count)
        }
        return parts.joinToString(separator = ", ").ifBlank { noneLabel }
    }
}
