package com.stillmind.app.domain

import com.stillmind.app.data.prefs.InMemoryScreenTimeHistoryStorage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class ScreenTimeHistoryTest {
    private val today = LocalDate.of(2026, 12, 26)

    @Test
    fun merge_keepsLargerDailyValueAndPrefersCacheWhenLiveIsTrimmed() {
        val live = mapOf(
            today to 40,
            today.minusDays(1) to 0,
            today.minusDays(2) to 70,
        )
        val cached = mapOf(
            today to 25,
            today.minusDays(1) to 55,
            today.minusDays(3) to 15,
        )

        val merged = ScreenTimeHistoryLogic.merge(live, cached, today)
        assertEquals(40, merged[today])
        assertEquals(55, merged[today.minusDays(1)])
        assertEquals(70, merged[today.minusDays(2)])
        assertEquals(15, merged[today.minusDays(3)])
    }

    @Test
    fun retain_keepsOnlyLastThirtyDays() {
        val values = mapOf(
            today to 10,
            today.minusDays(29) to 20,
            today.minusDays(30) to 30,
            today.plusDays(1) to 40,
        )
        val retained = ScreenTimeHistoryLogic.retain(values, today)
        assertEquals(2, retained.size)
        assertTrue(today in retained)
        assertTrue(today.minusDays(29) in retained)
        assertFalse(today.minusDays(30) in retained)
        assertFalse(today.plusDays(1) in retained)
    }

    @Test
    fun repository_persistsMergedThirtyDayHistory() {
        val storage = InMemoryScreenTimeHistoryStorage(
            mapOf(
                today.minusDays(10) to 80,
                today.minusDays(31) to 99,
            ),
        )
        val repository = ScreenTimeHistoryRepository(storage, today = { today })
        val merged = repository.mergeLive(
            mapOf(
                today to 12,
                today.minusDays(10) to 20,
            ),
        )
        assertEquals(12, merged[today])
        assertEquals(80, merged[today.minusDays(10)])
        assertFalse(today.minusDays(31) in merged)
        assertEquals(merged, storage.stored)
        assertEquals(merged, repository.snapshot())
    }
}
