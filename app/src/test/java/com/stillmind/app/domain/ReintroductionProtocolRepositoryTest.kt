package com.stillmind.app.domain

import com.stillmind.app.data.prefs.InMemoryReintroductionProtocolStorage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReintroductionProtocolRepositoryTest {
    @Test
    fun addUpdateAndDelete_persistRules() {
        val storage = InMemoryReintroductionProtocolStorage()
        var nextId = 0
        var now = 1_000L
        val repo = ReintroductionProtocolRepository(
            storage = storage,
            clock = { now },
            idFactory = { "rule-${++nextId}" },
        )

        val added = repo.add(
            serviceName = "  YouTube  ",
            valueServed = "  Long-form learning  ",
            isBestWay = true,
            usageRule = "  19:00–19:30 on laptop  ",
            decision = ReintroductionDecision.REINTRODUCE,
        )
        assertNotNull(added)
        assertEquals("rule-1", added!!.id)
        assertEquals("YouTube", added.serviceName)
        assertEquals("Long-form learning", added.valueServed)
        assertEquals("19:00–19:30 on laptop", added.usageRule)
        assertEquals(ReintroductionDecision.REINTRODUCE, added.decision)
        assertEquals(1_000L, added.updatedAtMillis)
        assertEquals(listOf(added), repo.snapshot())
        assertEquals(listOf(added), storage.stored)

        now = 2_000L
        assertTrue(
            repo.update(
                id = "rule-1",
                serviceName = "YouTube",
                valueServed = "Tutorials",
                isBestWay = false,
                usageRule = "Weekends only, 20 min on laptop",
                decision = ReintroductionDecision.DROP,
            ),
        )
        val updated = repo.snapshot().single()
        assertEquals("Tutorials", updated.valueServed)
        assertFalse(updated.isBestWay)
        assertEquals(ReintroductionDecision.DROP, updated.decision)
        assertEquals(2_000L, updated.updatedAtMillis)
        assertEquals(updated, storage.stored.single())

        assertTrue(repo.delete("rule-1"))
        assertTrue(repo.snapshot().isEmpty())
        assertTrue(storage.stored.isEmpty())
        assertFalse(repo.delete("rule-1"))
    }

    @Test
    fun quickAdd_createsUndecidedDraftAndRejectsDuplicates() {
        var nextId = 0
        val repo = ReintroductionProtocolRepository(
            storage = InMemoryReintroductionProtocolStorage(),
            clock = { 5_000L },
            idFactory = { "svc-${++nextId}" },
        )

        val youtube = repo.quickAdd("YouTube")
        assertNotNull(youtube)
        assertEquals(ReintroductionDecision.UNDECIDED, youtube!!.decision)
        assertEquals("", youtube.usageRule)
        assertNull(repo.quickAdd("youtube"))
        assertNull(repo.add(serviceName = "   "))
        assertEquals(1, repo.snapshot().size)

        val remaining = ReintroductionProtocolLogic.remainingSuggestions(repo.snapshot()) { it.canonicalName }
        assertFalse(remaining.any { it.canonicalName == "YouTube" })
        assertTrue(remaining.any { it.canonicalName == "Instagram" })
        assertTrue(remaining.any { it.canonicalName == "Gaming" })
    }

    @Test
    fun counts_tallyEachDecision() {
        var nextId = 0
        val repo = ReintroductionProtocolRepository(
            storage = InMemoryReintroductionProtocolStorage(),
            idFactory = { "id-${++nextId}" },
        )
        repo.add("YouTube", decision = ReintroductionDecision.REINTRODUCE, usageRule = "19:00-19:30 on laptop")
        repo.add("Instagram", decision = ReintroductionDecision.DROP)
        repo.add("Reddit", decision = ReintroductionDecision.UNDECIDED)
        repo.add("Telegram", decision = ReintroductionDecision.REINTRODUCE, usageRule = "Evenings, 15 min on phone")

        val counts = repo.counts()
        assertEquals(2, counts.reintroduced)
        assertEquals(1, counts.dropped)
        assertEquals(1, counts.undecided)
        assertEquals(4, counts.total)
        assertEquals(counts, ReintroductionProtocolLogic.counts(repo.snapshot()))
    }
}
