package com.stillmind.app.domain

import com.stillmind.app.data.prefs.InMemoryMindfulnessPauseStorage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MindfulnessPauseSessionManagerTest {
    private val own = "com.stillmind.app"
    private val youtube = "com.google.android.youtube"
    private val launchers = setOf("com.google.android.apps.nexuslauncher")

    @Test
    fun shouldIntercept_onlyEnabledMonitoredApps() {
        val manager = manager(
            MindfulnessPauseState(
                enabled = true,
                monitoredPackages = setOf(youtube),
            ),
        )
        assertTrue(manager.evaluateLaunch(youtube, own, launchers) is PauseInterceptDecision.Intercept)
        manager.setEnabled(false)
        assertEquals(PauseInterceptDecision.Skip, laterLaunch(manager, "com.instagram.android"))
        manager.setEnabled(true)
        manager.setMonitoredPackages(setOf(youtube))
        assertEquals(PauseInterceptDecision.Skip, laterLaunch(manager, "com.instagram.android"))
    }

    @Test
    fun shouldIntercept_neverTouchesProtectedPackages() {
        val manager = manager(
            MindfulnessPauseState(
                enabled = true,
                monitoredPackages = setOf(
                    own,
                    "com.android.systemui",
                    "com.android.settings",
                    launchers.first(),
                    youtube,
                ),
            ),
        )
        assertEquals(PauseInterceptDecision.Skip, manager.evaluateLaunch(own, own, launchers))
        assertEquals(PauseInterceptDecision.Skip, manager.evaluateLaunch("com.android.systemui", own, launchers))
        assertEquals(PauseInterceptDecision.Skip, manager.evaluateLaunch("com.android.settings", own, launchers))
        assertEquals(PauseInterceptDecision.Skip, manager.evaluateLaunch(launchers.first(), own, launchers))
        assertTrue(manager.evaluateLaunch(youtube, own, launchers) is PauseInterceptDecision.Intercept)
    }

    @Test
    fun timedAllowance_blocksUntilExpiryThenInterceptsAgain() {
        var now = 1_000_000L
        val manager = manager(
            state = MindfulnessPauseState(enabled = true, monitoredPackages = setOf(youtube)),
            clock = { now },
        )
        assertTrue(manager.evaluateLaunch(youtube, own, launchers) is PauseInterceptDecision.Intercept)
        manager.grantTimedAllowance(youtube, MindfulnessPauseLogic.ALLOW_SHORT_MINUTES)

        now += 4 * 60_000L
        assertEquals(PauseInterceptDecision.Skip, manager.evaluateLaunch(youtube, own, launchers))

        now += 2 * 60_000L
        val afterExpiry = manager.evaluateLaunch(youtube, own, launchers)
        assertTrue(afterExpiry is PauseInterceptDecision.Intercept)
        assertEquals(2, (afterExpiry as PauseInterceptDecision.Intercept).attemptNumber)
    }

    @Test
    fun debounce_skipsRepeatLaunchInsideWindow() {
        var now = 5_000L
        val manager = manager(
            state = MindfulnessPauseState(enabled = true, monitoredPackages = setOf(youtube)),
            clock = { now },
        )
        assertTrue(manager.evaluateLaunch(youtube, own, launchers) is PauseInterceptDecision.Intercept)

        now += 400L
        assertEquals(PauseInterceptDecision.Skip, manager.evaluateLaunch(youtube, own, launchers))
        assertEquals(1, manager.attemptsToday(youtube))

        now += MindfulnessPauseLogic.DEBOUNCE_MS
        val second = manager.evaluateLaunch(youtube, own, launchers)
        assertTrue(second is PauseInterceptDecision.Intercept)
        assertEquals(2, (second as PauseInterceptDecision.Intercept).attemptNumber)
    }

    @Test
    fun debounce_clearsAfterLeavingToLauncherSoAQuickReopenStillPauses() {
        var now = 8_000L
        val manager = manager(
            state = MindfulnessPauseState(enabled = true, monitoredPackages = setOf(youtube)),
            clock = { now },
        )
        assertTrue(manager.evaluateLaunch(youtube, own, launchers) is PauseInterceptDecision.Intercept)
        now += 200L
        assertEquals(PauseInterceptDecision.Skip, manager.evaluateLaunch(own, own, launchers))
        now += 200L
        assertEquals(PauseInterceptDecision.Skip, manager.evaluateLaunch(launchers.first(), own, launchers))
        now += 200L
        val reopen = manager.evaluateLaunch(youtube, own, launchers)
        assertTrue(reopen is PauseInterceptDecision.Intercept)
        assertEquals(2, (reopen as PauseInterceptDecision.Intercept).attemptNumber)
    }

    @Test
    fun dailyCounters_resetWhenLocalDateChanges() {
        var today = "2026-12-26"
        val manager = manager(
            state = MindfulnessPauseState(enabled = true, monitoredPackages = setOf(youtube)),
            today = { today },
        )
        manager.evaluateLaunch(youtube, own, launchers)
        manager.recordPrevented()
        manager.grantTimedAllowance(youtube, MindfulnessPauseLogic.ALLOW_LONG_MINUTES)
        assertEquals(1, manager.snapshot().totalAttemptsToday)
        assertEquals(1, manager.snapshot().preventedCount)
        assertEquals(1, manager.snapshot().continuedCount)

        today = "2026-12-27"
        val rolled = manager.snapshot()
        assertEquals("2026-12-27", rolled.countersDate)
        assertEquals(0, rolled.totalAttemptsToday)
        assertEquals(0, rolled.preventedCount)
        assertEquals(0, rolled.continuedCount)
        assertEquals(0, manager.attemptsToday(youtube))
    }

    @Test
    fun preventedAndContinuedCounters_incrementIndependently() {
        var now = 10_000L
        val manager = manager(
            state = MindfulnessPauseState(enabled = true, monitoredPackages = setOf(youtube)),
            clock = { now },
        )
        manager.evaluateLaunch(youtube, own, launchers)
        manager.recordPrevented()
        now += MindfulnessPauseLogic.DEBOUNCE_MS + 1
        manager.evaluateLaunch(youtube, own, launchers)
        manager.grantTimedAllowance(youtube, MindfulnessPauseLogic.ALLOW_SHORT_MINUTES)

        val snapshot = manager.snapshot()
        assertEquals(2, snapshot.totalAttemptsToday)
        assertEquals(1, snapshot.preventedCount)
        assertEquals(1, snapshot.continuedCount)
        assertEquals(2, snapshot.attemptsByPackage[youtube])
    }

    @Test
    fun pauseDuration_defaultsToEightAndAcceptsConfiguredOptions() {
        val manager = manager()
        assertEquals(8, manager.snapshot().pauseDurationSeconds)
        manager.setPauseDurationSeconds(15)
        assertEquals(15, manager.snapshot().pauseDurationSeconds)
        manager.setPauseDurationSeconds(7)
        assertEquals(8, manager.snapshot().pauseDurationSeconds)
    }

    @Test
    fun logic_allowanceIsInactiveAtExactExpiry() {
        assertTrue(MindfulnessPauseLogic.isAllowanceActive(2_000L, 1_999L))
        assertFalse(MindfulnessPauseLogic.isAllowanceActive(2_000L, 2_000L))
        assertFalse(MindfulnessPauseLogic.isAllowanceActive(null, 2_000L))
    }

    private fun laterLaunch(
        manager: MindfulnessPauseSessionManager,
        packageName: String,
    ): PauseInterceptDecision {
        return manager.evaluateLaunch(packageName, own, launchers)
    }

    private fun manager(
        state: MindfulnessPauseState = MindfulnessPauseState(),
        clock: () -> Long = { 1_000L },
        today: () -> String = { "2026-12-26" },
    ): MindfulnessPauseSessionManager {
        return MindfulnessPauseSessionManager(
            storage = InMemoryMindfulnessPauseStorage(state),
            clock = clock,
            today = today,
        )
    }
}
