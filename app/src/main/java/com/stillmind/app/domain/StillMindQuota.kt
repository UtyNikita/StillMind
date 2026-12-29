package com.stillmind.app.domain

data class StillMindQuota(
    val remaining: Int,
    val limit: Int,
    val resetAtEpochMillis: Long? = null,
) {
    fun isFresh(nowEpochMillis: Long = System.currentTimeMillis()): Boolean {
        val resetAt = resetAtEpochMillis ?: return remaining >= 0 && limit > 0
        return resetAt > nowEpochMillis && remaining >= 0 && limit > 0
    }
}

object StillMindQuotaParser {
    const val HEADER_REMAINING = "X-StillMind-Remaining"
    const val HEADER_LIMIT = "X-StillMind-Limit"
    const val HEADER_RESET = "X-StillMind-Reset"

    fun fromHeaders(headers: Map<String, String>): StillMindQuota? {
        val remaining = header(headers, HEADER_REMAINING)?.toIntOrNull() ?: return null
        val limit = header(headers, HEADER_LIMIT)?.toIntOrNull() ?: return null
        return sanitize(remaining, limit, parseReset(header(headers, HEADER_RESET)))
    }

    fun fromJson(raw: String): StillMindQuota? {
        val remaining = jsonInt(raw, "remaining") ?: return null
        val limit = jsonInt(raw, "limit") ?: return null
        return sanitize(remaining, limit, parseReset(jsonString(raw, "reset")))
    }

    fun parseReset(raw: String?): Long? {
        val value = raw?.trim().orEmpty()
        if (value.isEmpty()) return null
        value.toLongOrNull()?.let { number ->
            return if (number < 10_000_000_000L) number * 1000 else number
        }
        return runCatching { java.time.Instant.parse(value).toEpochMilli() }.getOrNull()
            ?: runCatching { java.time.OffsetDateTime.parse(value).toInstant().toEpochMilli() }.getOrNull()
            ?: runCatching {
                java.time.LocalDateTime.parse(value).atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
            }.getOrNull()
    }

    private fun sanitize(remaining: Int, limit: Int, resetAt: Long?): StillMindQuota? {
        if (limit <= 0 || remaining < 0) return null
        return StillMindQuota(
            remaining = remaining.coerceAtMost(limit),
            limit = limit,
            resetAtEpochMillis = resetAt,
        )
    }

    private fun header(headers: Map<String, String>, name: String): String? {
        headers[name]?.let { return it }
        return headers.entries.firstOrNull { it.key.equals(name, ignoreCase = true) }?.value
    }

    private fun jsonInt(raw: String, key: String): Int? {
        val match = Regex("\"$key\"\\s*:\\s*(-?\\d+)").find(raw) ?: return null
        return match.groupValues[1].toIntOrNull()
    }

    private fun jsonString(raw: String, key: String): String? {
        val match = Regex("\"$key\"\\s*:\\s*\"([^\"]+)\"").find(raw) ?: return null
        return match.groupValues[1]
    }
}

data class SettingsAiCardState(
    val source: AiSource,
    val showServerCheck: Boolean,
    val showQuota: Boolean,
    val remaining: Int?,
    val limit: Int?,
    val resetAtEpochMillis: Long?,
    val advancedStartsExpanded: Boolean = false,
) {
    companion object {
        fun from(
            source: AiSource,
            quota: StillMindQuota?,
            nowEpochMillis: Long = System.currentTimeMillis(),
        ): SettingsAiCardState {
            val fresh = quota?.takeIf { it.isFresh(nowEpochMillis) }
            val showQuota = source == AiSource.STILLMIND_SERVER && fresh != null
            return SettingsAiCardState(
                source = source,
                showServerCheck = source == AiSource.STILLMIND_SERVER,
                showQuota = showQuota,
                remaining = fresh?.remaining.takeIf { showQuota },
                limit = fresh?.limit.takeIf { showQuota },
                resetAtEpochMillis = fresh?.resetAtEpochMillis.takeIf { showQuota },
            )
        }
    }
}

object OnboardingPages {
    fun includeApiKeyStep(proxyUrl: String?): Boolean = proxyUrl.isNullOrBlank()
}
