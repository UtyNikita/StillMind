package com.stillmind.app.domain

import java.time.LocalDate
import java.time.LocalDateTime
import kotlin.random.Random

object StillMindWidgetStateBuilder {
    fun challenge(startDate: LocalDate?, today: LocalDate): WidgetChallengeState {
        return when (ChallengeProgress.phase(startDate, today)) {
            ChallengePhase.NOT_CONFIGURED,
            ChallengePhase.NOT_STARTED,
            -> WidgetChallengeState.NotStarted
            ChallengePhase.ACTIVE -> WidgetChallengeState.InProgress(
                day = ChallengeProgress.displayDay(requireNotNull(startDate), today),
            )
            ChallengePhase.COMPLETED -> WidgetChallengeState.Completed()
        }
    }

    fun screenTimeMinutes(usageAccessGranted: Boolean, minutes: Int?): Int? {
        if (!usageAccessGranted) return null
        return (minutes ?: 0).coerceAtLeast(0)
    }

    fun quietHoursUntil(settings: QuietHoursSettings, now: LocalDateTime): LocalDateTime? {
        val status = QuietHoursLogic.status(settings, now)
        return (status as? QuietHoursStatus.Active)?.endsAt
    }

    fun currentAlternative(state: OfflineAlternativesState): OfflineAlternative? {
        val visible = OfflineAlternativesLogic.visible(state)
        if (visible.isEmpty()) return null
        return visible.firstOrNull { it.id == state.lastShownId } ?: visible.first()
    }

    fun needsFreshAlternative(state: OfflineAlternativesState): Boolean {
        val visible = OfflineAlternativesLogic.visible(state)
        if (visible.isEmpty()) return false
        val lastShownId = state.lastShownId ?: return true
        return visible.none { it.id == lastShownId }
    }

    fun shuffleAlternative(
        state: OfflineAlternativesState,
        random: Random = Random.Default,
    ): OfflineAlternative? {
        return OfflineAlternativesLogic.pick(
            candidates = OfflineAlternativesLogic.visible(state),
            lastShownId = state.lastShownId,
            random = random,
        )
    }

    fun build(
        challengeStartDate: LocalDate?,
        today: LocalDate,
        usageAccessGranted: Boolean,
        todayScreenTimeMinutes: Int?,
        quietHours: QuietHoursSettings,
        now: LocalDateTime,
        alternatives: OfflineAlternativesState,
        alternative: OfflineAlternative? = currentAlternative(alternatives),
        plannedBlockLabel: String? = null,
    ): StillMindWidgetState {
        val rolled = OfflineAlternativesLogic.rolloverIfNeeded(alternatives, today.toString())
        val resolvedAlternative = alternative?.takeIf { candidate ->
            OfflineAlternativesLogic.visible(rolled).any { it.id == candidate.id }
        } ?: currentAlternative(rolled)
        return StillMindWidgetState(
            challenge = challenge(challengeStartDate, today),
            screenTimeMinutes = screenTimeMinutes(usageAccessGranted, todayScreenTimeMinutes),
            quietHoursUntil = quietHoursUntil(quietHours, now),
            alternative = resolvedAlternative,
            todayOfflineSwitches = rolled.todayCompleted.coerceAtLeast(0),
            plannedBlockLabel = plannedBlockLabel?.takeIf { it.isNotBlank() },
        )
    }
}
