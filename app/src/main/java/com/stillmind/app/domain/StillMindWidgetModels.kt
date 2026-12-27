package com.stillmind.app.domain

import java.time.LocalDateTime

sealed class WidgetChallengeState {
    data object NotStarted : WidgetChallengeState()

    data class InProgress(
        val day: Int,
        val totalDays: Int = ChallengeProgress.DURATION_DAYS,
    ) : WidgetChallengeState()

    data class Completed(
        val totalDays: Int = ChallengeProgress.DURATION_DAYS,
    ) : WidgetChallengeState()
}

data class StillMindWidgetState(
    val challenge: WidgetChallengeState,
    val screenTimeMinutes: Int?,
    val quietHoursUntil: LocalDateTime?,
    val alternative: OfflineAlternative?,
    val todayOfflineSwitches: Int,
    val plannedBlockLabel: String? = null,
) {
    val challengeProgress: Int
        get() = when (val current = challenge) {
            WidgetChallengeState.NotStarted -> 0
            is WidgetChallengeState.InProgress -> current.day.coerceIn(0, current.totalDays)
            is WidgetChallengeState.Completed -> current.totalDays
        }

    val challengeProgressMax: Int
        get() = when (val current = challenge) {
            WidgetChallengeState.NotStarted -> ChallengeProgress.DURATION_DAYS
            is WidgetChallengeState.InProgress -> current.totalDays
            is WidgetChallengeState.Completed -> current.totalDays
        }
}

data class StillMindWidgetCopy(
    val challengeStart: String,
    val challengeDay: String,
    val challengeCompleted: String,
    val screenMissing: String,
    val screenHoursMinutes: String,
    val screenMinutesOnly: String,
    val quietUntil: String,
    val offlineEmpty: String,
    val offlineSwitches: String,
    val plannedBlock: String,
)

data class StillMindWidgetDisplay(
    val challengeLabel: String,
    val challengeProgress: Int,
    val challengeProgressMax: Int,
    val screenTimeLabel: String,
    val quietHoursLabel: String?,
    val alternativeTitle: String,
    val offlineSwitchesLabel: String?,
)
