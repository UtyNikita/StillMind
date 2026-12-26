package com.stillmind.app.ui.challenge

import android.content.Context
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.stillmind.app.R
import com.stillmind.app.domain.ReintroductionDecision
import com.stillmind.app.domain.ReintroductionProtocolLogic
import com.stillmind.app.domain.ReintroductionReadiness
import com.stillmind.app.domain.ReintroductionRuleCheckLabels
import com.stillmind.app.domain.ReintroductionSummaryLabels
import com.stillmind.app.domain.SuggestedReintroductionService
import com.stillmind.app.util.AppLocale

@StringRes
fun suggestedServiceLabelRes(service: SuggestedReintroductionService): Int = when (service.key) {
    "youtube" -> R.string.reintro_service_youtube
    "instagram" -> R.string.reintro_service_instagram
    "tiktok" -> R.string.reintro_service_tiktok
    "telegram" -> R.string.reintro_service_telegram
    "reddit" -> R.string.reintro_service_reddit
    "x" -> R.string.reintro_service_x
    "gaming" -> R.string.reintro_service_gaming
    else -> R.string.reintro_service_gaming
}

@Composable
fun suggestedServiceLabel(service: SuggestedReintroductionService): String =
    stringResource(suggestedServiceLabelRes(service))

fun suggestedServiceLabel(context: Context, service: SuggestedReintroductionService): String =
    AppLocale.wrap(context).getString(suggestedServiceLabelRes(service))

fun displayServiceName(context: Context, serviceName: String): String {
    val suggested = ReintroductionProtocolLogic.SUGGESTED_SERVICES.firstOrNull { item ->
        ReintroductionProtocolLogic.namesMatch(serviceName, item.canonicalName)
    }
    return if (suggested != null) suggestedServiceLabel(context, suggested) else serviceName
}

@Composable
fun displayServiceName(serviceName: String): String {
    val suggested = ReintroductionProtocolLogic.SUGGESTED_SERVICES.firstOrNull { item ->
        ReintroductionProtocolLogic.namesMatch(serviceName, item.canonicalName)
    }
    return if (suggested != null) suggestedServiceLabel(suggested) else serviceName
}

@StringRes
fun reintroductionDecisionLabelRes(decision: ReintroductionDecision): Int = when (decision) {
    ReintroductionDecision.UNDECIDED -> R.string.reintro_decision_undecided
    ReintroductionDecision.REINTRODUCE -> R.string.reintro_decision_reintroduce
    ReintroductionDecision.DROP -> R.string.reintro_decision_drop
}

@Composable
fun reintroductionDecisionLabel(decision: ReintroductionDecision): String =
    stringResource(reintroductionDecisionLabelRes(decision))

fun reintroductionDecisionLabel(context: Context, decision: ReintroductionDecision): String =
    AppLocale.wrap(context).getString(reintroductionDecisionLabelRes(decision))

@StringRes
fun reintroductionReadinessLabelRes(readiness: ReintroductionReadiness): Int = when (readiness) {
    ReintroductionReadiness.READY -> R.string.reintro_status_ready
    ReintroductionReadiness.PREPARING -> R.string.reintro_status_preparing
}

fun summaryLabels(context: Context): ReintroductionSummaryLabels {
    val localized = AppLocale.wrap(context)
    return ReintroductionSummaryLabels(
        title = localized.getString(R.string.reintro_summary_title),
        returnedHeader = localized.getString(R.string.reintro_summary_returned),
        droppedHeader = localized.getString(R.string.reintro_summary_dropped),
        undecidedHeader = localized.getString(R.string.reintro_summary_undecided),
        serviceRuleLine = localized.getString(R.string.reintro_summary_rule_line),
        valueLine = localized.getString(R.string.reintro_summary_value_line),
        bestWayYes = localized.getString(R.string.reintro_summary_best_yes),
        bestWayNo = localized.getString(R.string.reintro_summary_best_no),
        emptyRule = localized.getString(R.string.reintro_summary_empty_rule),
        emptyValue = localized.getString(R.string.reintro_summary_empty_value),
        emptySection = localized.getString(R.string.reintro_summary_empty_section),
    )
}

fun ruleCheckLabels(context: Context): ReintroductionRuleCheckLabels {
    val localized = AppLocale.wrap(context)
    return ReintroductionRuleCheckLabels(
        header = localized.getString(R.string.reintro_check_fallback_header),
        empty = localized.getString(R.string.reintro_check_fallback_empty),
        vagueLine = localized.getString(R.string.reintro_check_fallback_vague),
        concreteLine = localized.getString(R.string.reintro_check_fallback_concrete),
        missingRuleLine = localized.getString(R.string.reintro_check_fallback_missing_rule),
        dropLine = localized.getString(R.string.reintro_check_fallback_drop),
        undecidedLine = localized.getString(R.string.reintro_check_fallback_undecided),
        notBestWayLine = localized.getString(R.string.reintro_check_fallback_not_best),
        closing = localized.getString(R.string.reintro_check_fallback_closing),
    )
}
