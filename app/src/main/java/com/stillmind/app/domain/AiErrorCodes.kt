package com.stillmind.app.domain

object AiErrorCodes {
    const val DAILY_LIMIT_REACHED = "daily_limit_reached"
    const val DEVICE_TOKEN_LIMIT = "device_token_limit"
    const val GLOBAL_BUDGET_EXCEEDED = "global_budget_exceeded"
    const val IP_RATE_LIMITED = "ip_rate_limited"
    const val SERVER_UNREACHABLE = "server_unreachable"
    const val INVALID_TOKEN = "invalid_token"
    const val UPSTREAM_ERROR = "upstream_error"

    fun isDailyLimit(code: String?): Boolean =
        code == DAILY_LIMIT_REACHED ||
            code == DEVICE_TOKEN_LIMIT ||
            code == GLOBAL_BUDGET_EXCEEDED ||
            code == IP_RATE_LIMITED

    fun isUnreachable(code: String?, reason: String?): Boolean {
        if (code == SERVER_UNREACHABLE) return true
        val text = reason.orEmpty().lowercase()
        return text.contains("unable to resolve") ||
            text.contains("failed to connect") ||
            text.contains("timeout") ||
            text.contains("network") ||
            text == "network"
    }
}
