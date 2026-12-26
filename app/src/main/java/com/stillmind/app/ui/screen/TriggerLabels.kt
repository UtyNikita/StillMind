package com.stillmind.app.ui.screen

import android.content.Context
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.stillmind.app.R
import com.stillmind.app.domain.RelapseTrigger
import com.stillmind.app.domain.TimeOfDayBucket
import com.stillmind.app.util.AppLocale

@StringRes
fun triggerLabelRes(trigger: RelapseTrigger): Int = when (trigger) {
    RelapseTrigger.BOREDOM -> R.string.trigger_boredom
    RelapseTrigger.FATIGUE -> R.string.trigger_fatigue
    RelapseTrigger.STRESS -> R.string.trigger_stress
    RelapseTrigger.HABIT -> R.string.trigger_habit
    RelapseTrigger.PROCRASTINATION -> R.string.trigger_procrastination
}

@StringRes
fun triggerSuggestionRes(trigger: RelapseTrigger): Int = when (trigger) {
    RelapseTrigger.BOREDOM -> R.string.review_suggestion_boredom
    RelapseTrigger.FATIGUE -> R.string.review_suggestion_fatigue
    RelapseTrigger.STRESS -> R.string.review_suggestion_stress
    RelapseTrigger.HABIT -> R.string.review_suggestion_habit
    RelapseTrigger.PROCRASTINATION -> R.string.review_suggestion_procrastination
}

@StringRes
fun timeOfDayLabelRes(bucket: TimeOfDayBucket): Int = when (bucket) {
    TimeOfDayBucket.MORNING -> R.string.trigger_time_morning
    TimeOfDayBucket.AFTERNOON -> R.string.trigger_time_afternoon
    TimeOfDayBucket.EVENING -> R.string.trigger_time_evening
    TimeOfDayBucket.NIGHT -> R.string.trigger_time_night
}

@Composable
fun triggerLabel(trigger: RelapseTrigger): String = stringResource(triggerLabelRes(trigger))

fun triggerLabel(context: Context, trigger: RelapseTrigger): String =
    AppLocale.wrap(context).getString(triggerLabelRes(trigger))

fun timeOfDayLabel(context: Context, bucket: TimeOfDayBucket): String =
    AppLocale.wrap(context).getString(timeOfDayLabelRes(bucket))
