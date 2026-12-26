package com.stillmind.app.widget

import android.content.Context
import com.stillmind.app.R
import com.stillmind.app.domain.StillMindWidgetCopy

object StillMindWidgetCopyFactory {
    fun from(context: Context): StillMindWidgetCopy = StillMindWidgetCopy(
        challengeStart = context.getString(R.string.widget_challenge_start),
        challengeDay = context.getString(R.string.widget_challenge_day),
        challengeCompleted = context.getString(R.string.widget_challenge_completed),
        screenMissing = context.getString(R.string.widget_screen_missing),
        screenHoursMinutes = context.getString(R.string.widget_screen_hours_minutes),
        screenMinutesOnly = context.getString(R.string.widget_screen_minutes_only),
        quietUntil = context.getString(R.string.widget_quiet_until),
        offlineEmpty = context.getString(R.string.widget_offline_empty),
        offlineSwitches = context.getString(R.string.widget_offline_switches),
    )
}
