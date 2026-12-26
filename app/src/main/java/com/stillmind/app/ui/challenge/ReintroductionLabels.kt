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
    context.getString(suggestedServiceLabelRes(service))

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
    context.getString(reintroductionDecisionLabelRes(decision))

@StringRes
fun reintroductionReadinessLabelRes(readiness: ReintroductionReadiness): Int = when (readiness) {
    ReintroductionReadiness.READY -> R.string.reintro_status_ready
    ReintroductionReadiness.PREPARING -> R.string.reintro_status_preparing
}

fun summaryLabels(context: Context): ReintroductionSummaryLabels = ReintroductionSummaryLabels(
    title = context.getString(R.string.reintro_summary_title),
    returnedHeader = context.getString(R.string.reintro_summary_returned),
    droppedHeader = context.getString(R.string.reintro_summary_dropped),
    undecidedHeader = context.getString(R.string.reintro_summary_undecided),
    serviceRuleLine = context.getString(R.string.reintro_summary_rule_line),
    valueLine = context.getString(R.string.reintro_summary_value_line),
    bestWayYes = context.getString(R.string.reintro_summary_best_yes),
    bestWayNo = context.getString(R.string.reintro_summary_best_no),
    emptyRule = context.getString(R.string.reintro_summary_empty_rule),
    emptyValue = context.getString(R.string.reintro_summary_empty_value),
    emptySection = context.getString(R.string.reintro_summary_empty_section),
)

fun ruleCheckLabels(context: Context): ReintroductionRuleCheckLabels = ReintroductionRuleCheckLabels(
    header = context.getString(R.string.reintro_check_fallback_header),
    empty = context.getString(R.string.reintro_check_fallback_empty),
    vagueLine = context.getString(R.string.reintro_check_fallback_vague),
    concreteLine = context.getString(R.string.reintro_check_fallback_concrete),
    missingRuleLine = context.getString(R.string.reintro_check_fallback_missing_rule),
    dropLine = context.getString(R.string.reintro_check_fallback_drop),
    undecidedLine = context.getString(R.string.reintro_check_fallback_undecided),
    notBestWayLine = context.getString(R.string.reintro_check_fallback_not_best),
    closing = context.getString(R.string.reintro_check_fallback_closing),
)
