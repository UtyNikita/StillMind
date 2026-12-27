package com.stillmind.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate

class LeisurePlanCodecTest {
    @Test
    fun encodeAndDecode_roundTripSeasonGoalsBlocksAndReminder() {
        val state = LeisurePlanState(
            seasonalPlans = listOf(
                SeasonalPlan(
                    season = LeisureSeasonId(2026, LeisureSeasonKind.FALL),
                    goals = listOf(
                        SeasonalGoal(
                            id = "g1",
                            title = "Read four books",
                            description = "Paper books only",
                            strategies = listOf("Read 20 pages", "Library visit"),
                            targetCount = 4,
                            manualProgress = 1,
                            progressMode = GoalProgressMode.MANUAL,
                        ),
                    ),
                    reviewText = "A calm season.",
                    reviewFromAi = false,
                    reviewGeneratedAtEpochMs = 42L,
                ),
            ),
            weeklyBlocks = listOf(
                WeeklyLeisureBlock(
                    id = "b1",
                    date = LocalDate.of(2026, 12, 27),
                    startHour = 18,
                    startMinute = 0,
                    durationMinutes = 45,
                    activity = "Chess",
                    goalId = "g1",
                    completed = true,
                ),
            ),
            reminder = WeeklyPlanReminderSettings(
                enabled = true,
                dayOfWeek = DayOfWeek.SUNDAY,
                hour = 19,
                minute = 0,
            ),
        )
        val decoded = LeisurePlanCodec.decode(LeisurePlanCodec.encode(state))
        assertEquals(state, decoded)
    }

    @Test
    fun decode_ignoresBrokenPayloadAndInvalidEntries() {
        assertEquals(LeisurePlanState(), LeisurePlanCodec.decode(""))
        assertEquals(LeisurePlanState(), LeisurePlanCodec.decode("{not json"))
        val decoded = LeisurePlanCodec.decode(
            """
            {
              "seasonalPlans":[{"seasonKey":"2026_FALL","goals":[{"id":"","title":"Nope"},{"id":"g1","title":"Walk"}]}],
              "weeklyBlocks":[{"id":"b1","date":"bad","startHour":18,"startMinute":0,"activity":"Chess"}],
              "reminder":{"enabled":false,"dayOfWeek":1,"hour":8,"minute":15}
            }
            """.trimIndent(),
        )
        assertEquals(1, decoded.seasonalPlans.size)
        assertEquals("Walk", decoded.seasonalPlans.single().goals.single().title)
        assertTrue(decoded.weeklyBlocks.isEmpty())
        assertEquals(false, decoded.reminder.enabled)
        assertEquals(DayOfWeek.MONDAY, decoded.reminder.dayOfWeek)
        assertEquals(8, decoded.reminder.hour)
        assertEquals(15, decoded.reminder.minute)
    }
}
