package com.stillmind.app.domain

object OnboardingLogic {
    fun gate(
        record: OnboardingRecord,
        hasExistingUserData: Boolean,
    ): LaunchGate {
        if (record.replayRequested) return LaunchGate.FULL_ONBOARDING
        if (!record.completed) {
            return if (hasExistingUserData) LaunchGate.WHATS_NEW else LaunchGate.FULL_ONBOARDING
        }
        if (!record.whatsNewSeen) return LaunchGate.WHATS_NEW
        return LaunchGate.NONE
    }

    fun afterCompletingOnboarding(): OnboardingRecord = OnboardingRecord(
        completed = true,
        whatsNewSeen = true,
        replayRequested = false,
    )

    fun afterSeeingWhatsNew(previous: OnboardingRecord): OnboardingRecord = previous.copy(
        completed = true,
        whatsNewSeen = true,
        replayRequested = false,
    )

    fun requestReplay(previous: OnboardingRecord): OnboardingRecord = previous.copy(
        replayRequested = true,
    )
}
