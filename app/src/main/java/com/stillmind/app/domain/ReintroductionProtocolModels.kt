package com.stillmind.app.domain

enum class ReintroductionDecision {
    UNDECIDED,
    REINTRODUCE,
    DROP,
}

enum class ReintroductionReadiness {
    PREPARING,
    READY,
}

data class ServiceReintroductionRule(
    val id: String,
    val serviceName: String,
    val valueServed: String,
    val isBestWay: Boolean,
    val usageRule: String,
    val decision: ReintroductionDecision,
    val updatedAtMillis: Long,
)

data class ReintroductionDecisionCounts(
    val reintroduced: Int = 0,
    val dropped: Int = 0,
    val undecided: Int = 0,
) {
    val total: Int get() = reintroduced + dropped + undecided
}

data class SuggestedReintroductionService(
    val key: String,
    val canonicalName: String,
)

data class ReintroductionSummaryLabels(
    val title: String,
    val returnedHeader: String,
    val droppedHeader: String,
    val undecidedHeader: String,
    val serviceRuleLine: String,
    val valueLine: String,
    val bestWayYes: String,
    val bestWayNo: String,
    val emptyRule: String,
    val emptyValue: String,
    val emptySection: String,
)

data class ReintroductionRuleCheckLabels(
    val header: String,
    val empty: String,
    val vagueLine: String,
    val concreteLine: String,
    val missingRuleLine: String,
    val dropLine: String,
    val undecidedLine: String,
    val notBestWayLine: String,
    val closing: String,
)
