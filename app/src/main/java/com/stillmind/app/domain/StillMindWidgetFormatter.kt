package com.stillmind.app.domain

import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

object StillMindWidgetFormatter {
    private val quietTimeFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")

    fun format(
        state: StillMindWidgetState,
        copy: StillMindWidgetCopy,
        alternativeTitle: String?,
    ): StillMindWidgetDisplay {
        return StillMindWidgetDisplay(
            challengeLabel = formatChallenge(state.challenge, copy),
            challengeProgress = state.challengeProgress,
            challengeProgressMax = state.challengeProgressMax,
            screenTimeLabel = formatScreenTime(state.screenTimeMinutes, copy),
            quietHoursLabel = formatQuietUntil(state.quietHoursUntil, copy),
            alternativeTitle = state.plannedBlockLabel?.takeIf { it.isNotBlank() }
                ?: alternativeTitle?.takeIf { it.isNotBlank() }
                ?: copy.offlineEmpty,
            offlineSwitchesLabel = formatOfflineSwitches(state.todayOfflineSwitches, copy),
        )
    }

    fun formatChallenge(challenge: WidgetChallengeState, copy: StillMindWidgetCopy): String {
        return when (challenge) {
            WidgetChallengeState.NotStarted -> copy.challengeStart
            is WidgetChallengeState.InProgress -> format(copy.challengeDay, challenge.day, challenge.totalDays)
            is WidgetChallengeState.Completed -> format(copy.challengeCompleted, challenge.totalDays, challenge.totalDays)
        }
    }

    fun formatScreenTime(minutes: Int?, copy: StillMindWidgetCopy): String {
        if (minutes == null) return copy.screenMissing
        val (hours, remainder) = ScreenTimeFormatter.hoursAndMinutesFromMinutes(minutes)
        return if (hours > 0) {
            format(copy.screenHoursMinutes, hours, remainder)
        } else {
            format(copy.screenMinutesOnly, remainder)
        }
    }

    fun formatQuietUntil(endsAt: LocalDateTime?, copy: StillMindWidgetCopy): String? {
        if (endsAt == null) return null
        return format(copy.quietUntil, endsAt.format(quietTimeFormatter))
    }

    fun formatOfflineSwitches(count: Int, copy: StillMindWidgetCopy): String? {
        if (count <= 0) return null
        return format(copy.offlineSwitches, count)
    }

    private fun format(template: String, vararg args: Any): String =
        String.format(Locale.ROOT, template, *args)
}
