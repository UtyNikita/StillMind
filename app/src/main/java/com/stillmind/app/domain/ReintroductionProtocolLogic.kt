package com.stillmind.app.domain

object ReintroductionProtocolLogic {
    const val MAX_SERVICE_NAME_LENGTH = 40
    const val MAX_VALUE_LENGTH = 160
    const val MAX_USAGE_RULE_LENGTH = 160

    val SUGGESTED_SERVICES: List<SuggestedReintroductionService> = listOf(
        SuggestedReintroductionService("youtube", "YouTube"),
        SuggestedReintroductionService("instagram", "Instagram"),
        SuggestedReintroductionService("tiktok", "TikTok"),
        SuggestedReintroductionService("telegram", "Telegram"),
        SuggestedReintroductionService("reddit", "Reddit"),
        SuggestedReintroductionService("x", "X"),
        SuggestedReintroductionService("gaming", "Gaming"),
    )

    private val VAGUE_PHRASES = listOf(
        "use less",
        "less often",
        "sometimes",
        "when i want",
        "when i feel like",
        "try to",
        "a bit",
        "be careful",
        "limit myself",
        "use sparingly",
        "not too much",
        "as little as possible",
        "меньше",
        "поменьше",
        "иногда",
        "когда захочу",
        "когда захочется",
        "постараюсь",
        "постараться",
        "не слишком",
        "аккуратнее",
        "weniger",
        "manchmal",
        "wenn ich will",
        "wenn ich lust",
        "versuchen",
        "nicht zu viel",
        "vorsichtig",
        "so wenig wie möglich",
    )

    private val TIME_PATTERN = Regex("""\b\d{1,2}[:.]\d{2}\b""")
    private val DURATION_PATTERN = Regex(
        """\b\d+\s*(min|mins|minute|minutes|мин|минут|минуты|минута|minuten|minute)\b""",
        RegexOption.IGNORE_CASE,
    )
    private val PLACE_HINTS = listOf(
        "laptop",
        "computer",
        "desktop",
        "desk",
        "home",
        "office",
        "phone",
        "tablet",
        "ноутбук",
        "компьютер",
        "стол",
        "дом",
        "офис",
        "телефон",
        "планшет",
        "rechner",
        "laptop",
        "schreibtisch",
        "zuhause",
        "büro",
        "handy",
        "telefon",
    )

    fun normalizeServiceName(raw: String): String =
        raw.trim().replace(Regex("\\s+"), " ").take(MAX_SERVICE_NAME_LENGTH)

    fun normalizeValue(raw: String): String =
        raw.trim().replace(Regex("\\s+"), " ").take(MAX_VALUE_LENGTH)

    fun normalizeUsageRule(raw: String): String =
        raw.trim().replace(Regex("\\s+"), " ").take(MAX_USAGE_RULE_LENGTH)

    fun namesMatch(left: String, right: String): Boolean =
        normalizeServiceName(left).equals(normalizeServiceName(right), ignoreCase = true)

    fun counts(rules: List<ServiceReintroductionRule>): ReintroductionDecisionCounts {
        return ReintroductionDecisionCounts(
            reintroduced = rules.count { it.decision == ReintroductionDecision.REINTRODUCE },
            dropped = rules.count { it.decision == ReintroductionDecision.DROP },
            undecided = rules.count { it.decision == ReintroductionDecision.UNDECIDED },
        )
    }

    fun readiness(phase: ChallengePhase, currentDay: Int): ReintroductionReadiness {
        return if (phase == ChallengePhase.COMPLETED || currentDay >= ChallengeProgress.DURATION_DAYS) {
            ReintroductionReadiness.READY
        } else {
            ReintroductionReadiness.PREPARING
        }
    }

    fun isSuggestedAdded(
        rules: List<ServiceReintroductionRule>,
        suggested: SuggestedReintroductionService,
        localizedName: String,
    ): Boolean {
        return rules.any { rule ->
            namesMatch(rule.serviceName, suggested.canonicalName) || namesMatch(rule.serviceName, localizedName)
        }
    }

    fun remainingSuggestions(
        rules: List<ServiceReintroductionRule>,
        localizedNameFor: (SuggestedReintroductionService) -> String,
    ): List<SuggestedReintroductionService> {
        return SUGGESTED_SERVICES.filterNot { suggested ->
            isSuggestedAdded(rules, suggested, localizedNameFor(suggested))
        }
    }

    fun add(
        rules: List<ServiceReintroductionRule>,
        id: String,
        serviceName: String,
        valueServed: String,
        isBestWay: Boolean,
        usageRule: String,
        decision: ReintroductionDecision,
        updatedAtMillis: Long,
    ): List<ServiceReintroductionRule> {
        val name = normalizeServiceName(serviceName)
        if (name.isEmpty() || id.isBlank()) return rules
        if (rules.any { it.id == id || namesMatch(it.serviceName, name) }) return rules
        return rules + ServiceReintroductionRule(
            id = id,
            serviceName = name,
            valueServed = normalizeValue(valueServed),
            isBestWay = isBestWay,
            usageRule = normalizeUsageRule(usageRule),
            decision = decision,
            updatedAtMillis = updatedAtMillis,
        )
    }

    fun update(
        rules: List<ServiceReintroductionRule>,
        id: String,
        serviceName: String,
        valueServed: String,
        isBestWay: Boolean,
        usageRule: String,
        decision: ReintroductionDecision,
        updatedAtMillis: Long,
    ): List<ServiceReintroductionRule> {
        val name = normalizeServiceName(serviceName)
        if (name.isEmpty()) return rules
        val index = rules.indexOfFirst { it.id == id }
        if (index < 0) return rules
        if (rules.any { it.id != id && namesMatch(it.serviceName, name) }) return rules
        val updated = rules.toMutableList()
        updated[index] = updated[index].copy(
            serviceName = name,
            valueServed = normalizeValue(valueServed),
            isBestWay = isBestWay,
            usageRule = normalizeUsageRule(usageRule),
            decision = decision,
            updatedAtMillis = updatedAtMillis,
        )
        return updated
    }

    fun delete(rules: List<ServiceReintroductionRule>, id: String): List<ServiceReintroductionRule> {
        if (rules.none { it.id == id }) return rules
        return rules.filterNot { it.id == id }
    }

    fun isVagueUsageRule(rule: String): Boolean {
        val normalized = normalizeUsageRule(rule).lowercase()
        if (normalized.isEmpty()) return true
        if (VAGUE_PHRASES.any { normalized.contains(it) }) return true
        val hasTime = TIME_PATTERN.containsMatchIn(normalized)
        val hasDuration = DURATION_PATTERN.containsMatchIn(normalized)
        val hasPlace = PLACE_HINTS.any { hint -> normalized.contains(hint) }
        return !(hasTime || hasDuration || hasPlace)
    }

    fun formatSummary(
        rules: List<ServiceReintroductionRule>,
        labels: ReintroductionSummaryLabels,
    ): String {
        val sections = listOf(
            labels.returnedHeader to rules.filter { it.decision == ReintroductionDecision.REINTRODUCE },
            labels.droppedHeader to rules.filter { it.decision == ReintroductionDecision.DROP },
            labels.undecidedHeader to rules.filter { it.decision == ReintroductionDecision.UNDECIDED },
        )
        val body = sections.joinToString(separator = "\n\n") { (header, items) ->
            val lines = if (items.isEmpty()) {
                labels.emptySection
            } else {
                items.joinToString(separator = "\n") { rule -> formatRuleBlock(rule, labels) }
            }
            "$header\n$lines"
        }
        return "${labels.title}\n\n$body"
    }

    fun formatRulesForPrompt(rules: List<ServiceReintroductionRule>): String {
        if (rules.isEmpty()) return ""
        return rules.joinToString(separator = "\n") { rule ->
            val value = rule.valueServed.ifBlank { "-" }
            val usage = rule.usageRule.ifBlank { "-" }
            "${rule.serviceName} | ${rule.decision.name} | value=$value | bestWay=${rule.isBestWay} | rule=$usage"
        }
    }

    fun ruleCheckFallback(
        rules: List<ServiceReintroductionRule>,
        labels: ReintroductionRuleCheckLabels,
    ): String {
        if (rules.isEmpty()) return labels.empty
        val lines = mutableListOf(labels.header)
        rules.forEach { rule ->
            when (rule.decision) {
                ReintroductionDecision.DROP -> lines += labels.dropLine.format(rule.serviceName)
                ReintroductionDecision.UNDECIDED -> lines += labels.undecidedLine.format(rule.serviceName)
                ReintroductionDecision.REINTRODUCE -> {
                    when {
                        rule.usageRule.isBlank() -> lines += labels.missingRuleLine.format(rule.serviceName)
                        isVagueUsageRule(rule.usageRule) ->
                            lines += labels.vagueLine.format(rule.serviceName, rule.usageRule)
                        else -> lines += labels.concreteLine.format(rule.serviceName, rule.usageRule)
                    }
                }
            }
            if (!rule.isBestWay && rule.decision != ReintroductionDecision.DROP) {
                lines += labels.notBestWayLine.format(rule.serviceName)
            }
        }
        lines += labels.closing
        return lines.joinToString(separator = "\n")
    }

    private fun formatRuleBlock(
        rule: ServiceReintroductionRule,
        labels: ReintroductionSummaryLabels,
    ): String {
        val usage = rule.usageRule.ifBlank { labels.emptyRule }
        val value = rule.valueServed.ifBlank { labels.emptyValue }
        val bestWay = if (rule.isBestWay) labels.bestWayYes else labels.bestWayNo
        return buildString {
            append(labels.serviceRuleLine.format(rule.serviceName, usage))
            append('\n')
            append(labels.valueLine.format(value))
            append('\n')
            append(bestWay)
        }
    }
}
