package com.stillmind.app.widget

import android.content.Context
import com.stillmind.app.R
import com.stillmind.app.domain.StillMindWidgetCopy
import com.stillmind.app.util.AppLocale

object StillMindWidgetCopyFactory {
    fun from(context: Context): StillMindWidgetCopy {
        val localized = AppLocale.wrap(context)
        return StillMindWidgetCopy(
            challengeStart = localized.getString(R.string.widget_challenge_start),
            challengeDay = localized.getString(R.string.widget_challenge_day),
            challengeCompleted = localized.getString(R.string.widget_challenge_completed),
            screenMissing = localized.getString(R.string.widget_screen_missing),
            screenHoursMinutes = localized.getString(R.string.widget_screen_hours_minutes),
            screenMinutesOnly = localized.getString(R.string.widget_screen_minutes_only),
            quietUntil = localized.getString(R.string.widget_quiet_until),
            offlineEmpty = localized.getString(R.string.widget_offline_empty),
            offlineSwitches = localized.getString(R.string.widget_offline_switches),
            plannedBlock = localized.getString(R.string.widget_planned_block),
        )
    }
}
