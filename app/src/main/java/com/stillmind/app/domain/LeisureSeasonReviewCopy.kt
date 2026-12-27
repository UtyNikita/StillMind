package com.stillmind.app.domain

data class LeisureSeasonReviewTemplates(
    val header: String,
    val goalLine: String,
    val goalLineNoTarget: String,
    val empty: String,
    val suggestion: String,
    val noneLabel: String,
)

object LeisureSeasonReviewCopy {
    fun userPrompt(
        template: String,
        seasonLabel: String,
        goalsSummary: String,
        noneLabel: String,
    ): String = template.format(seasonLabel, goalsSummary.ifBlank { noneLabel })

    fun goalsSummary(
        plan: SeasonalPlan,
        blocks: List<WeeklyLeisureBlock>,
        season: LeisureSeasonWindow,
        lineTemplate: String,
        noneLabel: String,
    ): String {
        if (plan.goals.isEmpty()) return noneLabel
        return plan.goals.joinToString(separator = "\n") { goal ->
            val progress = LeisurePlanLogic.goalProgress(goal, blocks, season)
            val strategies = goal.strategies.joinToString().ifBlank { noneLabel }
            val target = goal.targetCount?.toString() ?: noneLabel
            lineTemplate.format(goal.title, progress.current, target, strategies, progress.completedLinkedBlocks)
        }
    }

    fun fallback(
        plan: SeasonalPlan,
        blocks: List<WeeklyLeisureBlock>,
        season: LeisureSeasonWindow,
        templates: LeisureSeasonReviewTemplates,
    ): String {
        if (plan.goals.isEmpty()) return templates.empty
        val lines = plan.goals.map { goal ->
            val progress = LeisurePlanLogic.goalProgress(goal, blocks, season)
            if (goal.targetCount != null) {
                templates.goalLine.format(goal.title, progress.current, goal.targetCount)
            } else {
                templates.goalLineNoTarget.format(goal.title, progress.current, progress.completedLinkedBlocks)
            }
        }
        return listOf(templates.header, lines.joinToString(separator = "\n"), templates.suggestion)
            .joinToString(separator = "\n\n")
    }
}
