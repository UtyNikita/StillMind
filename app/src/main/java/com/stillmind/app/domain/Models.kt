package com.stillmind.app.domain

import java.time.LocalDate

data class ChallengeConfig(
    val startDate: LocalDate,
    val rules: List<String>,
    val offlineActivities: List<String>,
    val limitedApps: List<String>,
)

data class DailyCheckIn(
    val date: LocalDate,
    val keptRules: Boolean,
    val note: String,
)

data class CapturedNotification(
    val id: Long = 0,
    val packageName: String,
    val appLabel: String,
    val title: String,
    val text: String,
    val postedAt: Long,
)

data class NotificationGroup(
    val packageName: String,
    val appLabel: String,
    val items: List<CapturedNotification>,
)

data class InstalledApp(
    val packageName: String,
    val label: String,
)

data class AppUsage(
    val packageName: String,
    val label: String,
    val totalMs: Long,
    val limited: Boolean,
)

data class DayUsage(
    val date: LocalDate,
    val totalMs: Long,
)

data class FilterSettings(
    val enabled: Boolean = false,
    val scheduleEnabled: Boolean = false,
    val startMinutes: Int = 9 * 60,
    val endMinutes: Int = 18 * 60,
    val noisyPackages: Set<String> = emptySet(),
)

data class CoachCheckInSettings(
    val enabled: Boolean = false,
    val hour: Int = 20,
    val minute: Int = 30,
)

data class ReminderSettings(
    val enabled: Boolean = true,
    val morningHour: Int = 8,
    val morningMinute: Int = 30,
    val eveningHour: Int = 21,
    val eveningMinute: Int = 0,
    val digestHour: Int = 18,
    val digestMinute: Int = 0,
)

enum class ChallengePhase {
    NOT_CONFIGURED,
    NOT_STARTED,
    ACTIVE,
    COMPLETED,
}

data class ChallengeSnapshot(
    val config: ChallengeConfig?,
    val phase: ChallengePhase,
    val currentDay: Int,
    val streak: Int,
    val todayCheckIn: DailyCheckIn?,
)
