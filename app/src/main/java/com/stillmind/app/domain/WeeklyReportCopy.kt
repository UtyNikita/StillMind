package com.stillmind.app.domain

data class WeeklyReportFacts(
    val totalLabel: String,
    val averageLabel: String,
    val trendLabel: String,
    val topAppsLabel: String,
    val pauseClosed: Int,
    val pauseContinued: Int,
    val alternativesCompleted: Int,
    val topTriggerLabel: String?,
    val peakTimeLabel: String?,
    val screenTimeAvailable: Boolean,
    val trendDeltaPercent: Int?,
    val leisurePlanned: Int = 0,
    val leisureCompleted: Int = 0,
    val leisureGoalSummary: String = "",
) {
    val trendImproved: Boolean?
        get() = trendDeltaPercent?.takeIf { it != 0 }?.let { it < 0 }
}

data class WeeklyReportTemplates(
    val improvedDown: String,
    val improvedUp: String,
    val improvedFlat: String,
    val improvedUnknown: String,
    val improvedNoScreen: String,
    val patternWithTrigger: String,
    val patternWithoutTrigger: String,
    val focus: String,
    val leisure: String,
    val leisureNone: String,
    val noneLabel: String,
)

object WeeklyReportCopy {
    fun userPrompt(template: String, facts: WeeklyReportFacts, noneLabel: String): String {
        return template.format(
            facts.totalLabel,
            facts.averageLabel,
            facts.trendLabel,
            facts.topAppsLabel.ifBlank { noneLabel },
            facts.pauseClosed,
            facts.pauseContinued,
            facts.alternativesCompleted,
            facts.topTriggerLabel ?: noneLabel,
            facts.peakTimeLabel ?: noneLabel,
            facts.leisureCompleted,
            facts.leisurePlanned,
            facts.leisureGoalSummary.ifBlank { noneLabel },
        )
    }

    fun fallback(facts: WeeklyReportFacts, templates: WeeklyReportTemplates): String {
        val improved = improvedSection(facts, templates)
        val pattern = patternSection(facts, templates)
        val focus = templates.focus.format(
            facts.averageLabel,
            facts.topTriggerLabel ?: templates.noneLabel,
            facts.peakTimeLabel ?: templates.noneLabel,
        )
        val leisure = leisureSection(facts, templates)
        return listOf(improved, pattern, focus, leisure).joinToString(separator = "\n\n")
    }

    private fun improvedSection(facts: WeeklyReportFacts, templates: WeeklyReportTemplates): String {
        if (!facts.screenTimeAvailable) {
            return templates.improvedNoScreen.format(
                facts.pauseClosed,
                facts.pauseContinued,
                facts.alternativesCompleted,
            )
        }
        return when (facts.trendImproved) {
            true -> templates.improvedDown.format(facts.averageLabel, facts.trendLabel, facts.totalLabel)
            false -> templates.improvedUp.format(facts.averageLabel, facts.trendLabel, facts.totalLabel)
            null -> if (facts.trendDeltaPercent == 0) {
                templates.improvedFlat.format(facts.averageLabel, facts.totalLabel)
            } else {
                templates.improvedUnknown.format(facts.averageLabel, facts.totalLabel)
            }
        }
    }

    private fun leisureSection(facts: WeeklyReportFacts, templates: WeeklyReportTemplates): String {
        if (facts.leisurePlanned <= 0) return templates.leisureNone
        return templates.leisure.format(
            facts.leisureCompleted,
            facts.leisurePlanned,
            facts.leisureGoalSummary.ifBlank { templates.noneLabel },
        )
    }

    private fun patternSection(facts: WeeklyReportFacts, templates: WeeklyReportTemplates): String {
        val topApps = facts.topAppsLabel.ifBlank { templates.noneLabel }
        return if (facts.topTriggerLabel.isNullOrBlank()) {
            templates.patternWithoutTrigger.format(
                topApps,
                facts.pauseClosed,
                facts.pauseContinued,
                facts.alternativesCompleted,
            )
        } else {
            templates.patternWithTrigger.format(
                topApps,
                facts.topTriggerLabel,
                facts.peakTimeLabel ?: templates.noneLabel,
                facts.pauseClosed,
                facts.pauseContinued,
                facts.alternativesCompleted,
            )
        }
    }
}
