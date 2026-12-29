package com.stillmind.app.domain

import com.stillmind.app.AppContainer
import java.time.LocalDate
import java.time.ZoneId

object CoachContextCollector {
    suspend fun snapshot(
        container: AppContainer,
        languageTag: String,
        triggerLabel: (RelapseTrigger) -> String,
        today: LocalDate = LocalDate.now(),
    ): CoachContextSnapshot {
        val challenge = container.repository.challengeNow()
        val phase = ChallengeProgress.phase(challenge?.startDate, today)
        val day = challenge?.let { ChallengeProgress.displayDay(it.startDate, today) }
        val history = container.screenTimeHistory.snapshot()
        val live = runCatching { container.usageStatsReader.lastNDaysMinutes(7) }.getOrDefault(emptyMap())
        val merged = if (live.isNotEmpty()) {
            container.screenTimeHistory.mergeLive(live)
        } else {
            history
        }
        val recentScreen = (6 downTo 0).map { offset ->
            val date = today.minusDays(offset.toLong())
            date.toString() to (merged[date] ?: 0)
        }
        val pause = container.pauseSessionManager.snapshot()
        val triggers = TriggerLogLogic.summarize(
            TriggerLogLogic.entriesForLast7Days(
                entries = container.triggerLogRepository.snapshot(),
                nowMillis = System.currentTimeMillis(),
                zoneId = ZoneId.systemDefault(),
            ),
            ZoneId.systemDefault(),
        )
        val topTriggers = triggers.counts.entries
            .filter { it.value > 0 }
            .sortedByDescending { it.value }
            .take(3)
            .map { "${triggerLabel(it.key)}:${it.value}" }
        val season = LeisureSeasonLogic.current(today)
        val plan = container.leisurePlanRepository.snapshot()
        val seasonal = LeisurePlanLogic.planFor(plan, season.id)
        val weekStart = LeisurePlanLogic.weekStart(today)
        val weekBlocks = LeisurePlanLogic.blocksInWeek(plan.weeklyBlocks, weekStart)
        val summary = LeisurePlanLogic.weeklySummary(plan.weeklyBlocks, weekStart)
        val reintro = container.reintroductionProtocolRepository.snapshot().map { rule ->
            "${rule.serviceName}:${rule.decision.name}"
        }
        return CoachContextSnapshot(
            languageTag = languageTag,
            challengeDay = if (phase == ChallengePhase.NOT_CONFIGURED) null else day,
            challengePhase = phase.name,
            challengeRules = challenge?.rules.orEmpty(),
            challengeActivities = challenge?.offlineActivities.orEmpty(),
            limitedApps = challenge?.limitedApps.orEmpty(),
            recentScreenMinutes = recentScreen,
            todayPauseClosed = pause.preventedCount,
            todayPauseContinued = pause.continuedCount,
            topTriggers = topTriggers,
            seasonalGoals = seasonal.goals.map { goal ->
                val strategies = goal.strategies.take(2).joinToString("/")
                if (strategies.isBlank()) goal.title else "${goal.title}[$strategies]"
            },
            weekBlocks = weekBlocks.map { block ->
                val mark = if (block.completed) "done" else "open"
                "${block.date} ${LeisurePlanLogic.formatBlockTime(block)} ${block.activity} $mark"
            },
            weekCompleted = summary.completed,
            weekPlanned = summary.planned,
            reintroductionDecisions = reintro,
        )
    }
}
