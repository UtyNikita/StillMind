package com.stillmind.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime

class LeisurePlanLogicTest {
    private val season = LeisureSeasonLogic.windowFor(LeisureSeasonId(2026, LeisureSeasonKind.FALL))
    private val weekStart = LocalDate.of(2026, 12, 21)

    @Test
    fun addGoal_enforcesMaxFourAndNormalizesTitle() {
        var plan = SeasonalPlan(season.id)
        repeat(4) { index ->
            plan = LeisurePlanLogic.addGoal(plan, "g$index", "  Goal $index  ")
        }
        assertEquals(4, plan.goals.size)
        assertEquals("Goal 0", plan.goals.first().title)
        val unchanged = LeisurePlanLogic.addGoal(plan, "g5", "Fifth")
        assertEquals(plan, unchanged)
    }

    @Test
    fun goalProgress_usesManualCounterOrCompletedLinkedBlocks() {
        val manual = SeasonalGoal(
            id = "books",
            title = "Read",
            targetCount = 4,
            manualProgress = 2,
            progressMode = GoalProgressMode.MANUAL,
        )
        val derived = manual.copy(id = "chess", progressMode = GoalProgressMode.FROM_WEEKLY_BLOCKS)
        val blocks = listOf(
            block("1", LocalDate.of(2026, 12, 22), "chess", completed = true),
            block("2", LocalDate.of(2026, 12, 23), "chess", completed = true),
            block("3", LocalDate.of(2026, 12, 24), "chess", completed = false),
            block("4", LocalDate.of(2026, 8, 1), "chess", completed = true),
        )
        val manualProgress = LeisurePlanLogic.goalProgress(manual, blocks, season)
        assertEquals(2, manualProgress.current)
        assertEquals(4, manualProgress.target)
        assertEquals(0.5f, manualProgress.fraction)

        val derivedProgress = LeisurePlanLogic.goalProgress(derived, blocks, season)
        assertEquals(2, derivedProgress.current)
        assertEquals(2, derivedProgress.completedLinkedBlocks)
        assertEquals(0.5f, derivedProgress.fraction)
    }

    @Test
    fun weeklySummary_countsCompletedAndPerGoal() {
        val blocks = listOf(
            block("1", LocalDate.of(2026, 12, 21), "g1", completed = true),
            block("2", LocalDate.of(2026, 12, 22), "g1", completed = false),
            block("3", LocalDate.of(2026, 12, 23), "g2", completed = true),
            block("4", LocalDate.of(2026, 12, 28), "g1", completed = true),
        )
        val summary = LeisurePlanLogic.weeklySummary(blocks, weekStart)
        assertEquals(3, summary.planned)
        assertEquals(2, summary.completed)
        assertEquals(1, summary.perGoalCompleted["g1"])
        assertEquals(1, summary.perGoalCompleted["g2"])
        assertEquals(66, summary.adherencePercent)
    }

    @Test
    fun suggestedBlockToday_prefersCurrentThenUpcoming() {
        val blocks = listOf(
            WeeklyLeisureBlock("a", LocalDate.of(2026, 12, 27), 10, 0, 60, "Walk", completed = true),
            WeeklyLeisureBlock("b", LocalDate.of(2026, 12, 27), 18, 0, 45, "Chess"),
            WeeklyLeisureBlock("c", LocalDate.of(2026, 12, 27), 20, 0, 30, "Read"),
        )
        val current = LeisurePlanLogic.suggestedBlockToday(blocks, LocalDateTime.of(2026, 12, 27, 18, 10))
        assertEquals("Chess", current?.activity)
        val upcoming = LeisurePlanLogic.suggestedBlockToday(blocks, LocalDateTime.of(2026, 12, 27, 16, 0))
        assertEquals("Chess", upcoming?.activity)
        val later = LeisurePlanLogic.suggestedBlockToday(blocks, LocalDateTime.of(2026, 12, 27, 19, 0))
        assertEquals("Read", later?.activity)
        assertNull(
            LeisurePlanLogic.suggestedBlockToday(
                blocks.map { it.copy(completed = true) },
                LocalDateTime.of(2026, 12, 27, 18, 0),
            ),
        )
    }

    @Test
    fun weekStart_isMonday() {
        assertEquals(LocalDate.of(2026, 12, 21), LeisurePlanLogic.weekStart(LocalDate.of(2026, 12, 27)))
        assertEquals(7, LeisurePlanLogic.weekDates(weekStart).size)
        assertTrue(LeisurePlanLogic.weekDates(weekStart).first().dayOfWeek.value == 1)
    }

    private fun block(
        id: String,
        date: LocalDate,
        goalId: String,
        completed: Boolean,
    ) = WeeklyLeisureBlock(
        id = id,
        date = date,
        startHour = 19,
        startMinute = 0,
        durationMinutes = 45,
        activity = "Leisure",
        goalId = goalId,
        completed = completed,
    )
}
