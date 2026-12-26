package com.stillmind.app.domain

object MindfulnessPauseLogic {
    const val DEFAULT_PAUSE_SECONDS = 8
    const val DEBOUNCE_MS = 1_200L
    const val ALLOW_SHORT_MINUTES = 5
    const val ALLOW_LONG_MINUTES = 15

    val PAUSE_DURATION_OPTIONS = listOf(5, 8, 10, 15)

    private val SYSTEM_UI_PACKAGES = setOf("com.android.systemui")
    private val SETTINGS_PACKAGES = setOf(
        "com.android.settings",
        "com.android.settings.intelligence",
    )

    fun normalizeDuration(seconds: Int): Int =
        if (seconds in PAUSE_DURATION_OPTIONS) seconds else DEFAULT_PAUSE_SECONDS

    fun isProtectedPackage(
        packageName: String,
        ownPackage: String,
        launcherPackages: Set<String>,
    ): Boolean {
        if (packageName.isBlank()) return true
        if (packageName == ownPackage) return true
        if (packageName in launcherPackages) return true
        if (packageName in SYSTEM_UI_PACKAGES) return true
        if (packageName in SETTINGS_PACKAGES) return true
        return false
    }

    fun isAllowanceActive(allowedUntilEpochMs: Long?, nowEpochMs: Long): Boolean {
        val until = allowedUntilEpochMs ?: return false
        return nowEpochMs < until
    }

    fun isDebounced(
        packageName: String,
        lastIntercept: LastPauseIntercept?,
        nowEpochMs: Long,
        debounceMs: Long = DEBOUNCE_MS,
    ): Boolean {
        if (lastIntercept == null) return false
        if (lastIntercept.packageName != packageName) return false
        val elapsed = nowEpochMs - lastIntercept.atEpochMs
        return elapsed in 0 until debounceMs
    }

    fun shouldIntercept(
        packageName: String,
        ownPackage: String,
        launcherPackages: Set<String>,
        state: MindfulnessPauseState,
        nowEpochMs: Long,
        lastIntercept: LastPauseIntercept?,
    ): Boolean {
        if (!state.enabled) return false
        if (isProtectedPackage(packageName, ownPackage, launcherPackages)) return false
        if (packageName !in state.monitoredPackages) return false
        if (isAllowanceActive(state.allowedUntilEpochMs[packageName], nowEpochMs)) return false
        if (isDebounced(packageName, lastIntercept, nowEpochMs)) return false
        return true
    }

    fun rolloverIfNeeded(state: MindfulnessPauseState, today: String): MindfulnessPauseState {
        if (state.countersDate == today) return state
        return state.copy(
            countersDate = today,
            attemptsByPackage = emptyMap(),
            preventedCount = 0,
            continuedCount = 0,
        )
    }

    fun pruneExpiredAllowances(state: MindfulnessPauseState, nowEpochMs: Long): MindfulnessPauseState {
        val active = state.allowedUntilEpochMs.filterValues { nowEpochMs < it }
        return if (active.size == state.allowedUntilEpochMs.size) {
            state
        } else {
            state.copy(allowedUntilEpochMs = active)
        }
    }

    fun allowanceUntil(nowEpochMs: Long, minutes: Int): Long =
        nowEpochMs + minutes.coerceAtLeast(0) * 60_000L
}
