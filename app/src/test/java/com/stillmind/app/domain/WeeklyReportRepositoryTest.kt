package com.stillmind.app.domain

import com.stillmind.app.data.prefs.InMemoryWeeklyReportStorage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WeeklyReportRepositoryTest {
    @Test
    fun save_persistsLatestReportAndTimestamp() {
        val storage = InMemoryWeeklyReportStorage()
        val repository = WeeklyReportRepository(storage, clock = { 1_700_000_000_000L })

        val stored = repository.save("  calm weekly note  ", fromAi = false)

        assertEquals("calm weekly note", stored.text)
        assertEquals(1_700_000_000_000L, stored.generatedAtEpochMs)
        assertFalse(stored.fromAi)
        assertEquals(stored, repository.snapshot())
        assertEquals(stored, storage.stored)

        val next = WeeklyReportRepository(storage, clock = { 1_700_000_100_000L })
            .save("AI weekly note", fromAi = true)
        assertTrue(next.fromAi)
        assertEquals("AI weekly note", storage.stored?.text)
    }
}
