package com.stillmind.app.domain

import com.stillmind.app.data.prefs.InMemoryOfflineAlternativesStorage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class OfflineAlternativesStoreTest {
    @Test
    fun defaultPresets_arePresentAndCoverRequestedDurations() {
        val store = store()
        val items = store.alternatives()
        assertEquals(10, items.size)
        assertTrue(items.all { !it.isCustom && !it.hidden })
        assertEquals(OfflineAlternativesLogic.PRESET_IDS, items.map { it.id }.toSet())
        assertEquals(4, items.count { it.durationBucket == DurationBucket.QUICK_5_MIN })
        assertEquals(3, items.count { it.durationBucket == DurationBucket.MEDIUM_15_MIN })
        assertEquals(3, items.count { it.durationBucket == DurationBucket.LONG_30_PLUS })
        assertTrue(items.any { it.id == "read_5_pages" })
        assertTrue(items.any { it.id == "review_flashcards" })
        assertTrue(items.any { it.id == "quick_stretch" })
        assertTrue(items.any { it.id == "water_and_window" })
        assertTrue(items.any { it.id == "chess_puzzles" })
        assertTrue(items.any { it.id == "short_walk" })
        assertTrue(items.any { it.id == "write_three_thoughts" })
        assertTrue(items.any { it.id == "deep_reading" })
        assertTrue(items.any { it.id == "call_someone_close" })
        assertTrue(items.any { it.id == "cook_or_tidy" })
    }

    @Test
    fun customItems_canBeAddedEditedAndDeleted() {
        var nextId = 0
        val store = store(idFactory = { "custom_${++nextId}" })
        val added = store.addCustom("  Sketch a plant  ", DurationBucket.MEDIUM_15_MIN, AlternativeCategory.CREATIVE)
        assertNotNull(added)
        assertEquals("custom_1", added!!.id)
        assertEquals("Sketch a plant", added.customTitle)
        assertTrue(added.isCustom)
        assertEquals(11, store.alternatives().size)

        assertTrue(
            store.updateCustom(
                id = "custom_1",
                title = "Sketch a leaf",
                durationBucket = DurationBucket.QUICK_5_MIN,
                category = AlternativeCategory.MIND,
            ),
        )
        val edited = store.alternatives().first { it.id == "custom_1" }
        assertEquals("Sketch a leaf", edited.customTitle)
        assertEquals(DurationBucket.QUICK_5_MIN, edited.durationBucket)
        assertEquals(AlternativeCategory.MIND, edited.category)

        assertTrue(store.deleteCustom("custom_1"))
        assertTrue(store.alternatives().none { it.id == "custom_1" })
        assertFalse(store.deleteCustom("custom_1"))
        assertNull(store.addCustom("   ", DurationBucket.QUICK_5_MIN, AlternativeCategory.BODY))
    }

    @Test
    fun durationFilter_limitsCandidatesAndPicks() {
        val store = store(random = Random(7))
        val fiveMin = OfflineAlternativesLogic.candidates(store.snapshot(), DurationBucket.QUICK_5_MIN)
        assertEquals(4, fiveMin.size)
        assertTrue(fiveMin.all { it.durationBucket == DurationBucket.QUICK_5_MIN })

        repeat(12) {
            val picked = store.pick(DurationBucket.LONG_30_PLUS)
            assertNotNull(picked)
            assertEquals(DurationBucket.LONG_30_PLUS, picked!!.durationBucket)
        }
    }

    @Test
    fun pick_avoidsImmediateRepeatWhenMoreThanOneCandidateExists() {
        val store = store(random = Random(3))
        var previous = store.pick()
        assertNotNull(previous)
        repeat(40) {
            val next = store.pick()
            assertNotNull(next)
            assertNotEquals(previous!!.id, next!!.id)
            previous = next
        }
    }

    @Test
    fun pick_canRepeatWhenOnlyOneCandidateRemains() {
        val store = store()
        OfflineAlternativesLogic.PRESET_IDS.filter { it != "short_walk" }.forEach { store.setHidden(it, true) }
        val first = store.pick(DurationBucket.MEDIUM_15_MIN)
        val second = store.pick(DurationBucket.MEDIUM_15_MIN)
        assertEquals("short_walk", first?.id)
        assertEquals("short_walk", second?.id)
    }

    @Test
    fun hiddenBuiltIns_areExcludedUntilRestored() {
        val store = store()
        assertTrue(store.setHidden("deep_reading", true))
        assertTrue(store.visibleAlternatives().none { it.id == "deep_reading" })
        assertTrue(store.alternatives().any { it.id == "deep_reading" && it.hidden })
        assertTrue(store.setHidden("deep_reading", false))
        assertTrue(store.visibleAlternatives().any { it.id == "deep_reading" })
        assertFalse(store.setHidden("custom_missing", true))
    }

    @Test
    fun dailyCompletionCounter_incrementsAndResetsOnDateChange() {
        var today = "2026-12-26"
        val store = store(today = { today })
        val picked = store.pick()!!
        assertTrue(store.markDone(picked.id))
        assertTrue(store.markDone(picked.id))
        assertEquals(2, store.snapshot().todayCompleted)
        assertEquals(2, store.snapshot().totalCompleted)
        assertEquals(2, store.alternatives().first { it.id == picked.id }.completedCount)

        today = "2026-12-27"
        val rolled = store.snapshot()
        assertEquals("2026-12-27", rolled.completionsDate)
        assertEquals(0, rolled.todayCompleted)
        assertEquals(2, rolled.totalCompleted)
        assertEquals(2, store.alternatives().first { it.id == picked.id }.completedCount)

        assertTrue(store.markDone(picked.id))
        assertEquals(1, store.snapshot().todayCompleted)
        assertEquals(3, store.snapshot().totalCompleted)
    }

    @Test
    fun pick_returnsNullWhenNothingVisibleMatchesFilter() {
        val store = store()
        OfflineAlternativesLogic.PRESETS
            .filter { it.durationBucket == DurationBucket.QUICK_5_MIN }
            .forEach { store.setHidden(it.id, true) }
        assertNull(store.pick(DurationBucket.QUICK_5_MIN))
        assertNotNull(store.pick(DurationBucket.MEDIUM_15_MIN))
    }

    private fun store(
        today: () -> String = { "2026-12-26" },
        random: Random = Random(1),
        idFactory: () -> String = { "custom_fixed" },
    ): OfflineAlternativesStore {
        return OfflineAlternativesStore(
            storage = InMemoryOfflineAlternativesStorage(),
            today = today,
            random = random,
            idFactory = idFactory,
        )
    }
}
