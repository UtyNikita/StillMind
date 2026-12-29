package com.stillmind.app.domain

import android.content.Context
import com.stillmind.app.R
import com.stillmind.app.util.AppLocale

object CoachCopyFactory {
    fun fallbackCopy(context: Context): CoachFallbackCopy {
        val localized = AppLocale.wrap(context)
        return CoachFallbackCopy(
            questions = listOf(
                localized.getString(R.string.coach_fallback_q1),
                localized.getString(R.string.coach_fallback_q2),
                localized.getString(R.string.coach_fallback_q3),
                localized.getString(R.string.coach_fallback_q4),
            ),
            challengeSetupPrompt = localized.getString(R.string.coach_fallback_challenge_setup),
            planSetupPrompt = localized.getString(R.string.coach_fallback_plan_setup),
            crisisReply = localized.getString(R.string.coach_crisis_local_reply),
            missingKeyHint = localized.getString(R.string.coach_fallback_missing_key),
            defaultRules = listOf(
                localized.getString(R.string.rule_example_1),
                localized.getString(R.string.rule_example_2),
                localized.getString(R.string.rule_example_3),
                localized.getString(R.string.rule_example_4),
            ),
            defaultActivities = listOf(
                localized.getString(R.string.activity_example_1),
                localized.getString(R.string.activity_example_2),
                localized.getString(R.string.activity_example_3),
            ),
            defaultGoalTitles = listOf(
                localized.getString(R.string.coach_fallback_goal_1),
                localized.getString(R.string.coach_fallback_goal_2),
            ),
            defaultStrategies = listOf(
                localized.getString(R.string.coach_fallback_strategy_1),
                localized.getString(R.string.coach_fallback_strategy_2),
            ),
        )
    }
}
