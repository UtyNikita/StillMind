package com.stillmind.app.domain

import com.stillmind.app.data.prefs.InMemoryTriggerLogStorage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneOffset

class TriggerLogRepositoryTest {
    private val zone = ZoneOffset.UTC
    private val today = LocalDate.of(2026, 12, 26)

    @Test
    fun log_persistsOneTapEntryWithOptionalPackageAndNote() {
        val store = InMemoryTriggerLogStorage()
        val repo = repository(store, now = millis(today, 9, 15), idFactory = { "one" })

        val entry = repo.log(
            trigger = RelapseTrigger.BOREDOM,
            appPackage = "  com.example.social  ",
            note = "  opened without thinking  ",
        )

        assertEquals("one", entry.id)
        assertEquals(RelapseTrigger.BOREDOM, entry.trigger)
        assertEquals("com.example.social", entry.appPackage)
        assertEquals("opened without thinking", entry.note)
        assertEquals(listOf(entry), repo.snapshot())
        assertEquals(listOf(entry), store.stored)
    }

    @Test
    fun undoLatest_andClear_removeHistory() {
        var nextId = 0
        val repo = repository(idFactory = { "id-${++nextId}" }, now = millis(today, 10, 0))
        repo.log(RelapseTrigger.STRESS)
        val second = repo.log(RelapseTrigger.FATIGUE)

        val undone = repo.undoLatest()
        assertEquals(second.id, undone?.id)
        assertEquals(1, repo.snapshot().size)
        assertEquals(RelapseTrigger.STRESS, repo.snapshot().single().trigger)

        assertTrue(repo.delete(repo.snapshot().single().id))
        assertFalse(repo.delete("missing"))
        repo.log(RelapseTrigger.HABIT)
        repo.clear()
        assertTrue(repo.snapshot().isEmpty())
        assertNull(repo.undoLatest())
    }

    @Test
    fun retain_keepsAtLeast30DaysAndCapsAt200Newest() {
        var now = millis(today, 12, 0)
        var nextId = 0
        val store = InMemoryTriggerLogStorage()
        val repo = repository(store, clock = { now }, idFactory = { "id-${++nextId}" })

        repo.log(RelapseTrigger.HABIT)
        now = millis(today.minusDays(29), 8, 0)
        repo.log(RelapseTrigger.STRESS)
        now = millis(today.minusDays(30), 8, 0)
        repo.log(RelapseTrigger.BOREDOM)
        now = millis(today, 12, 0)

        val retained = repo.snapshot()
        assertEquals(2, retained.size)
        assertTrue(retained.any { it.trigger == RelapseTrigger.HABIT })
        assertTrue(retained.any { it.trigger == RelapseTrigger.STRESS })
        assertTrue(retained.none { it.trigger == RelapseTrigger.BOREDOM })

        repeat(TriggerLogLogic.MAX_ENTRIES + 5) {
            now += 1_000
            repo.log(RelapseTrigger.PROCRASTINATION)
        }
        assertEquals(TriggerLogLogic.MAX_ENTRIES, repo.snapshot().size)
        assertEquals(TriggerLogLogic.MAX_ENTRIES, store.stored.size)
    }

    @Test
    fun todayAndLast7Days_filterByCalendarWindow() {
        var now = millis(today.minusDays(8), 11, 0)
        val repo = repository(clock = { now })
        repo.log(RelapseTrigger.BOREDOM)

        now = millis(today.minusDays(6), 11, 0)
        repo.log(RelapseTrigger.FATIGUE)
        now = millis(today, 21, 0)
        repo.log(RelapseTrigger.STRESS)
        repo.log(RelapseTrigger.STRESS)

        assertEquals(2, repo.entriesToday().size)
        assertTrue(repo.entriesToday().all { it.trigger == RelapseTrigger.STRESS })
        assertEquals(3, repo.entriesLast7Days().size)
        assertTrue(repo.entriesLast7Days().none { it.trigger == RelapseTrigger.BOREDOM })
    }

    @Test
    fun analytics_computesTopTriggerAndPeakTimeOfDay() {
        var now = millis(today, 8, 0)
        val repo = repository(clock = { now })
        repo.log(RelapseTrigger.BOREDOM)
        now = millis(today, 13, 0)
        repo.log(RelapseTrigger.STRESS)
        now = millis(today, 19, 0)
        repo.log(RelapseTrigger.STRESS)
        now = millis(today, 23, 30)
        repo.log(RelapseTrigger.HABIT)
        now = millis(today.minusDays(2), 19, 10)
        repo.log(RelapseTrigger.STRESS)
        now = millis(today, 23, 45)

        val todayStats = repo.analyticsToday()
        assertEquals(4, todayStats.total)
        assertEquals(1, todayStats.counts[RelapseTrigger.BOREDOM])
        assertEquals(2, todayStats.counts[RelapseTrigger.STRESS])
        assertEquals(RelapseTrigger.STRESS, todayStats.topTrigger)
        assertEquals(TimeOfDayBucket.MORNING, TriggerLogLogic.timeOfDay(millis(today, 8, 0), zone))
        assertEquals(TimeOfDayBucket.AFTERNOON, TriggerLogLogic.timeOfDay(millis(today, 13, 0), zone))
        assertEquals(TimeOfDayBucket.EVENING, TriggerLogLogic.timeOfDay(millis(today, 19, 0), zone))
        assertEquals(TimeOfDayBucket.NIGHT, TriggerLogLogic.timeOfDay(millis(today, 23, 30), zone))
        assertEquals(TimeOfDayBucket.NIGHT, TriggerLogLogic.timeOfDay(millis(today, 5, 59), zone))

        val weekStats = repo.analyticsLast7Days()
        assertEquals(5, weekStats.total)
        assertEquals(RelapseTrigger.STRESS, weekStats.topTrigger)
        assertEquals(TimeOfDayBucket.EVENING, weekStats.peakTimeOfDay)
    }

    @Test
    fun analytics_emptyHistoryHasNoTopOrPeak() {
        val repo = repository()
        assertEquals(TriggerAnalytics.EMPTY, repo.analyticsToday())
        assertNull(repo.analyticsLast7Days().topTrigger)
        assertNull(repo.analyticsLast7Days().peakTimeOfDay)
    }

    private fun repository(
        storage: InMemoryTriggerLogStorage = InMemoryTriggerLogStorage(),
        now: Long = millis(today, 12, 0),
        clock: () -> Long = { now },
        id: String? = null,
        idFactory: (() -> String)? = null,
    ): TriggerLogRepository {
        var nextId = 0
        return TriggerLogRepository(
            storage = storage,
            clock = clock,
            zoneId = { zone },
            idFactory = idFactory ?: { id ?: "id-${++nextId}" },
        )
    }

    private fun millis(date: LocalDate, hour: Int, minute: Int): Long =
        LocalDateTime.of(date, java.time.LocalTime.of(hour, minute))
            .toInstant(zone)
            .toEpochMilli()
}
