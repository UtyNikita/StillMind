package com.stillmind.app.domain

data class MindfulnessPauseState(
    val enabled: Boolean = false,
    val monitoredPackages: Set<String> = emptySet(),
    val pauseDurationSeconds: Int = MindfulnessPauseLogic.DEFAULT_PAUSE_SECONDS,
    val allowedUntilEpochMs: Map<String, Long> = emptyMap(),
    val countersDate: String = "",
    val attemptsByPackage: Map<String, Int> = emptyMap(),
    val preventedCount: Int = 0,
    val continuedCount: Int = 0,
) {
    val totalAttemptsToday: Int
        get() = attemptsByPackage.values.sum()
}

data class LastPauseIntercept(
    val packageName: String,
    val atEpochMs: Long,
)

sealed class PauseInterceptDecision {
    data object Skip : PauseInterceptDecision()

    data class Intercept(
        val packageName: String,
        val attemptNumber: Int,
        val pauseDurationSeconds: Int,
    ) : PauseInterceptDecision()
}
