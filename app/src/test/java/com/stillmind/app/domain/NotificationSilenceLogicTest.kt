package com.stillmind.app.domain

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime

class NotificationSilenceLogicTest {
    private val own = "com.stillmind.app"
    private val mondayFocus = LocalDateTime.of(2026, 12, 21, 9, 30)
    private val mondayAfternoon = LocalDateTime.of(2026, 12, 21, 15, 0)
    private val tuesdayNight = LocalDateTime.of(2026, 12, 22, 1, 0)

    @Test
    fun quietHours_silenceNonStillMindAppsAndFeedTheSameCapturePath() {
        val quiet = QuietHoursSettings(enabled = true, allowWhitelistedApps = false)
        val filter = FilterSettings(enabled = false)
        assertTrue(
            NotificationSilenceLogic.shouldSilence("com.chat", own, filter, quiet, mondayFocus, exempt = false),
        )
        assertFalse(
            NotificationSilenceLogic.shouldSilence(own, own, filter, quiet, mondayFocus, exempt = false),
        )
        assertFalse(
            NotificationSilenceLogic.shouldSilence("com.chat", own, filter, quiet, mondayAfternoon, exempt = false),
        )
        assertTrue(
            NotificationSilenceLogic.shouldSilence("com.chat", own, filter, quiet, tuesdayNight, exempt = false),
        )
    }

    @Test
    fun quietHours_keepsExemptCriticalAndOngoingNotifications() {
        val quiet = QuietHoursSettings(enabled = true, allowWhitelistedApps = false)
        val filter = FilterSettings()
        assertFalse(
            NotificationSilenceLogic.shouldSilence("com.phone", own, filter, quiet, mondayFocus, exempt = true),
        )
        assertTrue(NotificationExemptions.isExempt(NotificationExemptions.FLAG_ONGOING_EVENT, null))
        assertTrue(NotificationExemptions.isExempt(NotificationExemptions.FLAG_FOREGROUND_SERVICE, null))
        assertTrue(NotificationExemptions.isExempt(0, "call"))
        assertTrue(NotificationExemptions.isExempt(0, "ALARM"))
        assertFalse(NotificationExemptions.isExempt(0, "msg"))
    }

    @Test
    fun quietHours_letsNonNoisyAppsThroughWhenWhitelistIsEnabled() {
        val quiet = QuietHoursSettings(enabled = true, allowWhitelistedApps = true)
        val filter = FilterSettings(noisyPackages = setOf("com.noisy"))
        assertTrue(
            NotificationSilenceLogic.shouldSilence("com.noisy", own, filter, quiet, mondayFocus, exempt = false),
        )
        assertFalse(
            NotificationSilenceLogic.shouldSilence("com.mail", own, filter, quiet, mondayFocus, exempt = false),
        )

        val silenceAll = quiet.copy(allowWhitelistedApps = false)
        assertTrue(
            NotificationSilenceLogic.shouldSilence("com.mail", own, filter, silenceAll, mondayFocus, exempt = false),
        )
    }

    @Test
    fun quietHours_withEmptyNoisyListStillSilencesWhenWhitelistToggleIsOn() {
        val quiet = QuietHoursSettings(enabled = true, allowWhitelistedApps = true)
        val filter = FilterSettings(noisyPackages = emptySet())
        assertTrue(
            NotificationSilenceLogic.shouldSilence("com.mail", own, filter, quiet, mondayFocus, exempt = false),
        )
    }

    @Test
    fun existingFilterStillSilencesOutsideQuietHours() {
        val quiet = QuietHoursSettings(enabled = true, allowWhitelistedApps = false)
        val filter = FilterSettings(
            enabled = true,
            noisyPackages = setOf("com.noisy"),
        )
        assertTrue(
            NotificationSilenceLogic.shouldSilence("com.noisy", own, filter, quiet, mondayAfternoon, exempt = false),
        )
        assertFalse(
            NotificationSilenceLogic.shouldSilence("com.mail", own, filter, quiet, mondayAfternoon, exempt = true),
        )
    }

    @Test
    fun disabledQuietHoursLeavesFilterBehaviorUnchanged() {
        val quiet = QuietHoursSettings(enabled = false)
        val filterOff = FilterSettings(enabled = false, noisyPackages = setOf("com.noisy"))
        assertFalse(
            NotificationSilenceLogic.shouldSilence("com.noisy", own, filterOff, quiet, mondayFocus, exempt = false),
        )
        val filterOn = filterOff.copy(enabled = true)
        assertTrue(
            NotificationSilenceLogic.shouldSilence("com.noisy", own, filterOn, quiet, mondayFocus, exempt = false),
        )
    }
}
