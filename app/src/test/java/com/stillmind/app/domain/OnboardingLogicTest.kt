package com.stillmind.app.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class OnboardingLogicTest {
    @Test
    fun firstRunWithoutExistingDataShowsFullOnboarding() {
        val gate = OnboardingLogic.gate(
            record = OnboardingRecord(),
            hasExistingUserData = false,
        )
        assertEquals(LaunchGate.FULL_ONBOARDING, gate)
    }

    @Test
    fun existingUsersUpdatingTheAppSeeWhatsNew() {
        val gate = OnboardingLogic.gate(
            record = OnboardingRecord(completed = false, whatsNewSeen = false),
            hasExistingUserData = true,
        )
        assertEquals(LaunchGate.WHATS_NEW, gate)
    }

    @Test
    fun completedOnboardingDoesNotShowAgain() {
        val gate = OnboardingLogic.gate(
            record = OnboardingLogic.afterCompletingOnboarding(),
            hasExistingUserData = true,
        )
        assertEquals(LaunchGate.NONE, gate)
    }

    @Test
    fun replayFromSettingsShowsFullIntro() {
        val gate = OnboardingLogic.gate(
            record = OnboardingLogic.requestReplay(OnboardingLogic.afterCompletingOnboarding()),
            hasExistingUserData = true,
        )
        assertEquals(LaunchGate.FULL_ONBOARDING, gate)
    }

    @Test
    fun whatsNewAfterOnboardingFlagWithoutSeeingNotes() {
        val gate = OnboardingLogic.gate(
            record = OnboardingRecord(completed = true, whatsNewSeen = false),
            hasExistingUserData = false,
        )
        assertEquals(LaunchGate.WHATS_NEW, gate)
    }
}
