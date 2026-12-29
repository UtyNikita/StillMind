package com.stillmind.app.domain

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CoachCrisisDetectorTest {
    @Test
    fun detectsEnglishRussianGermanAndUkrainianSignals() {
        assertTrue(CoachCrisisDetector.containsCrisisSignal("I want to kill myself"))
        assertTrue(CoachCrisisDetector.containsCrisisSignal("думаю о суициде"))
        assertTrue(CoachCrisisDetector.containsCrisisSignal("Ich will sterben"))
        assertTrue(CoachCrisisDetector.containsCrisisSignal("хочу померти"))
        assertTrue(CoachCrisisDetector.containsCrisisSignal("self-harm thoughts"))
    }

    @Test
    fun ignoresOrdinaryChallengeTalk() {
        assertFalse(CoachCrisisDetector.containsCrisisSignal("I slipped and opened Instagram"))
        assertFalse(CoachCrisisDetector.containsCrisisSignal("Хочу меньше сидеть в телефоне"))
        assertFalse(CoachCrisisDetector.containsCrisisSignal("Ich möchte weniger scrollen"))
        assertFalse(CoachCrisisDetector.containsCrisisSignal(""))
    }
}
