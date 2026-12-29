package com.stillmind.app.domain

object CoachContextSummary {
    fun build(snapshot: CoachContextSnapshot): String {
        val rules = snapshot.challengeRules.take(6).joinToString("; ").ifBlank { "none" }
        val activities = snapshot.challengeActivities.take(4).joinToString("; ").ifBlank { "none" }
        val apps = snapshot.limitedApps.take(6).joinToString("; ").ifBlank { "none" }
        val screen = snapshot.recentScreenMinutes.takeLast(7).joinToString(", ") { (day, minutes) ->
            "$day=${minutes}m"
        }.ifBlank { "unavailable" }
        val triggers = snapshot.topTriggers.take(3).joinToString("; ").ifBlank { "none" }
        val goals = snapshot.seasonalGoals.take(4).joinToString("; ").ifBlank { "none" }
        val blocks = snapshot.weekBlocks.take(8).joinToString("; ").ifBlank { "none" }
        val reintro = snapshot.reintroductionDecisions.take(6).joinToString("; ").ifBlank { "none" }
        val day = snapshot.challengeDay?.toString() ?: "not started"
        return buildString {
            append("lang=").append(snapshot.languageTag)
            append("; challenge=").append(snapshot.challengePhase)
            append(" day=").append(day)
            append("; rules=").append(rules)
            append("; offline=").append(activities)
            append("; limitedApps=").append(apps)
            append("; screen=").append(screen)
            append("; pauses today closed=").append(snapshot.todayPauseClosed)
            append(" continued=").append(snapshot.todayPauseContinued)
            append("; triggers=").append(triggers)
            append("; seasonGoals=").append(goals)
            append("; week=").append(snapshot.weekCompleted).append('/').append(snapshot.weekPlanned)
            append(" blocks=").append(blocks)
            append("; reintro=").append(reintro)
        }
    }
}
