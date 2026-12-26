package com.stillmind.app.domain

import kotlinx.serialization.Serializable
import java.time.LocalDateTime

@Serializable
enum class QuietHoursPreset {
    MORNING_FOCUS,
    SLEEP_NIGHT,
    CUSTOM,
}

@Serializable
data class QuietHoursWindow(
    val id: String,
    val name: String = "",
    val preset: QuietHoursPreset = QuietHoursPreset.CUSTOM,
    val startHour: Int,
    val startMinute: Int,
    val endHour: Int,
    val endMinute: Int,
    val daysOfWeek: Set<Int>,
    val enabled: Boolean = true,
) {
    val startMinutes: Int get() = QuietHoursLogic.toMinutes(startHour, startMinute)
    val endMinutes: Int get() = QuietHoursLogic.toMinutes(endHour, endMinute)
    val isCustom: Boolean get() = preset == QuietHoursPreset.CUSTOM
}

data class QuietHoursSettings(
    val enabled: Boolean = false,
    val allowWhitelistedApps: Boolean = true,
    val windows: List<QuietHoursWindow> = QuietHoursLogic.defaultWindows(),
)

sealed class QuietHoursStatus {
    data object Off : QuietHoursStatus()

    data class Active(
        val window: QuietHoursWindow,
        val endsAt: LocalDateTime,
    ) : QuietHoursStatus()

    data class Inactive(
        val nextWindow: QuietHoursWindow? = null,
        val nextStartsAt: LocalDateTime? = null,
    ) : QuietHoursStatus()
}
