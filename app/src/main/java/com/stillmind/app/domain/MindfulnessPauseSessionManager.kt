package com.stillmind.app.domain

import com.stillmind.app.data.prefs.MindfulnessPauseStorage
import java.time.LocalDate

class MindfulnessPauseSessionManager(
    private val storage: MindfulnessPauseStorage,
    private val clock: () -> Long = { System.currentTimeMillis() },
    private val today: () -> String = { LocalDate.now().toString() },
    private val onDailyCounts: ((date: String, closed: Int, continued: Int) -> Unit)? = null,
) {
    private val lock = Any()
    private var lastIntercept: LastPauseIntercept? = null

    fun snapshot(): MindfulnessPauseState = synchronized(lock) { currentState() }

    fun lastIntercept(): LastPauseIntercept? = synchronized(lock) { lastIntercept }

    fun setEnabled(enabled: Boolean) {
        synchronized(lock) {
            persist(currentState().copy(enabled = enabled))
        }
    }

    fun setMonitoredPackages(packages: Set<String>) {
        synchronized(lock) {
            persist(currentState().copy(monitoredPackages = packages))
        }
    }

    fun setPauseDurationSeconds(seconds: Int) {
        synchronized(lock) {
            persist(
                currentState().copy(
                    pauseDurationSeconds = MindfulnessPauseLogic.normalizeDuration(seconds),
                ),
            )
        }
    }

    fun evaluateLaunch(
        packageName: String,
        ownPackage: String,
        launcherPackages: Set<String>,
    ): PauseInterceptDecision = synchronized(lock) {
        val now = clock()
        val state = currentState()
        val previous = lastIntercept
        if (previous != null && previous.packageName != packageName && packageName != ownPackage) {
            lastIntercept = null
        }
        val shouldIntercept = MindfulnessPauseLogic.shouldIntercept(
            packageName = packageName,
            ownPackage = ownPackage,
            launcherPackages = launcherPackages,
            state = state,
            nowEpochMs = now,
            lastIntercept = lastIntercept,
        )
        if (!shouldIntercept) return PauseInterceptDecision.Skip

        val attemptNumber = (state.attemptsByPackage[packageName] ?: 0) + 1
        persist(
            state.copy(
                countersDate = today(),
                attemptsByPackage = state.attemptsByPackage + (packageName to attemptNumber),
            ),
        )
        lastIntercept = LastPauseIntercept(packageName = packageName, atEpochMs = now)
        PauseInterceptDecision.Intercept(
            packageName = packageName,
            attemptNumber = attemptNumber,
            pauseDurationSeconds = state.pauseDurationSeconds,
        )
    }

    fun recordPrevented() {
        synchronized(lock) {
            val state = currentState()
            val next = state.copy(
                countersDate = today(),
                preventedCount = state.preventedCount + 1,
            )
            persist(next)
            onDailyCounts?.invoke(next.countersDate, next.preventedCount, next.continuedCount)
        }
    }

    fun grantTimedAllowance(packageName: String, minutes: Int) {
        synchronized(lock) {
            val now = clock()
            val state = currentState()
            val next = state.copy(
                countersDate = today(),
                allowedUntilEpochMs = state.allowedUntilEpochMs + (
                    packageName to MindfulnessPauseLogic.allowanceUntil(now, minutes)
                ),
                continuedCount = state.continuedCount + 1,
            )
            persist(next)
            onDailyCounts?.invoke(next.countersDate, next.preventedCount, next.continuedCount)
        }
    }

    fun attemptsToday(packageName: String): Int =
        snapshot().attemptsByPackage[packageName] ?: 0

    private fun currentState(): MindfulnessPauseState {
        val raw = storage.load()
        val loaded = raw.copy(
            pauseDurationSeconds = MindfulnessPauseLogic.normalizeDuration(raw.pauseDurationSeconds),
        )
        val rolled = MindfulnessPauseLogic.rolloverIfNeeded(loaded, today())
        if (rolled != loaded && loaded.countersDate.isNotBlank()) {
            onDailyCounts?.invoke(loaded.countersDate, loaded.preventedCount, loaded.continuedCount)
        }
        val pruned = MindfulnessPauseLogic.pruneExpiredAllowances(rolled, clock())
        if (pruned != loaded) persist(pruned)
        if (pruned.countersDate.isNotBlank()) {
            onDailyCounts?.invoke(pruned.countersDate, pruned.preventedCount, pruned.continuedCount)
        }
        return pruned
    }

    private fun persist(state: MindfulnessPauseState) {
        storage.save(state)
    }
}
