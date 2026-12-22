package com.stillmind.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NotificationFilterLogicTest {
    private val own = "com.stillmind.app"

    @Test
    fun shouldSilence_onlySelectedAppsWhenFilterIsOn() {
        val settings = FilterSettings(
            enabled = true,
            noisyPackages = setOf("com.noisy"),
        )
        assertTrue(
            NotificationFilterLogic.shouldSilence("com.noisy", own, settings, nowMinutes = 12 * 60),
        )
        assertFalse(
            NotificationFilterLogic.shouldSilence("com.other", own, settings, nowMinutes = 12 * 60),
        )
        assertFalse(
            NotificationFilterLogic.shouldSilence(own, own, settings, nowMinutes = 12 * 60),
        )
    }

    @Test
    fun shouldSilence_respectsDaytimeAndOvernightSchedules() {
        val daytime = FilterSettings(
            enabled = true,
            scheduleEnabled = true,
            startMinutes = 9 * 60,
            endMinutes = 18 * 60,
            noisyPackages = setOf("com.noisy"),
        )
        assertTrue(NotificationFilterLogic.shouldSilence("com.noisy", own, daytime, 10 * 60))
        assertFalse(NotificationFilterLogic.shouldSilence("com.noisy", own, daytime, 8 * 60))
        assertFalse(NotificationFilterLogic.shouldSilence("com.noisy", own, daytime, 18 * 60))

        val overnight = daytime.copy(startMinutes = 22 * 60, endMinutes = 7 * 60)
        assertTrue(NotificationFilterLogic.shouldSilence("com.noisy", own, overnight, 23 * 60))
        assertTrue(NotificationFilterLogic.shouldSilence("com.noisy", own, overnight, 6 * 60))
        assertFalse(NotificationFilterLogic.shouldSilence("com.noisy", own, overnight, 12 * 60))
    }

    @Test
    fun groupByApp_sortsByCountThenKeepsNewestFirst() {
        val items = listOf(
            CapturedNotification(1, "b", "Beta", "t1", "x", 10),
            CapturedNotification(2, "a", "Alpha", "t2", "y", 30),
            CapturedNotification(3, "a", "Alpha", "t3", "z", 20),
        )
        val groups = NotificationFilterLogic.groupByApp(items)
        assertEquals(listOf("a", "b"), groups.map { it.packageName })
        assertEquals(listOf(30L, 20L), groups.first().items.map { it.postedAt })
        assertEquals(2, groups.first().items.size)
    }
}
