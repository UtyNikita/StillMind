package com.stillmind.app.domain

import com.stillmind.app.data.prefs.InMemoryDailyBehaviorHistoryStorage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import java.time.LocalDate

class DailyBehaviorHistoryTest {
    private val today = LocalDate.of(2026, 12, 26)

    @Test
    fun lastSevenDays_sumsPauseAndAlternativeCounts() {
        val storage = InMemoryDailyBehaviorHistoryStorage()
        val repository = DailyBehaviorHistoryRepository(storage, today = { today })
        repository.recordPause(today, closed = 2, continued = 1)
        repository.recordAlternatives(today, completed = 3)
        repository.recordPause(today.minusDays(3), closed = 1, continued = 0)
        repository.recordAlternatives(today.minusDays(6), completed = 2)
        repository.recordPause(today.minusDays(8), closed = 9, continued = 9)

        val totals = repository.last7Days()
        assertEquals(3, totals.pauseClosed)
        assertEquals(1, totals.pauseContinued)
        assertEquals(5, totals.alternativesCompleted)
    }

    @Test
    fun retain_dropsDaysOlderThanThirty() {
        val retained = DailyBehaviorHistoryLogic.retain(
            points = listOf(
                DailyBehaviorPoint(today, pauseClosed = 1),
                DailyBehaviorPoint(today.minusDays(29), alternativesCompleted = 2),
                DailyBehaviorPoint(today.minusDays(30), pauseContinued = 4),
            ),
            today = today,
        )
        assertEquals(2, retained.size)
        assertFalse(retained.any { it.date == today.minusDays(30) })
    }
}
