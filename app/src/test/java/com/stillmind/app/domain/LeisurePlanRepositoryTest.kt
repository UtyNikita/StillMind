package com.stillmind.app.domain

import com.stillmind.app.data.prefs.InMemoryLeisurePlanStorage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class LeisurePlanRepositoryTest {
    @Test
    fun goalsAndBlocks_persistThroughStorage() {
        val storage = InMemoryLeisurePlanStorage()
        var nextId = 0
        val repo = LeisurePlanRepository(
            storage = storage,
            idFactory = { "id-${++nextId}" },
        )
        val season = LeisureSeasonId(2026, LeisureSeasonKind.FALL)
        val goal = repo.addGoal(season, "Read four books", targetCount = 4)
        assertNotNull(goal)
        assertTrue(repo.addStrategy(season, goal!!.id, "Read 20 pages"))
        val block = repo.addBlock(
            date = LocalDate.of(2026, 12, 27),
            startHour = 18,
            startMinute = 0,
            durationMinutes = 45,
            activity = "Read 20 pages",
            goalId = goal.id,
        )
        assertNotNull(block)
        repo.setBlockCompleted(block!!.id, true)
        assertEquals(goal.id, storage.stored.seasonalPlans.single().goals.single().id)
        assertEquals(true, storage.stored.weeklyBlocks.single().completed)
        repo.deleteGoal(season, goal.id)
        assertTrue(storage.stored.seasonalPlans.single().goals.isEmpty())
        assertEquals(null, storage.stored.weeklyBlocks.single().goalId)
    }
}
