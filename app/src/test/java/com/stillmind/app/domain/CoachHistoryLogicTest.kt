package com.stillmind.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CoachHistoryLogicTest {
    @Test
    fun window_keepsLastTwentyAndSummarizesOlder() {
        val messages = (1..25).map { index ->
            CoachMessage(
                id = "m$index",
                role = if (index % 2 == 0) CoachRole.ASSISTANT else CoachRole.USER,
                text = "message $index",
                createdAtMillis = index.toLong(),
            )
        }
        val (summary, recent) = CoachHistoryLogic.window(messages)
        assertEquals(20, recent.size)
        assertEquals("message 6", recent.first().text)
        assertEquals("message 25", recent.last().text)
        assertTrue(summary.contains("message 1"))
        assertTrue(summary.length <= CoachHistoryLogic.MAX_SUMMARY_CHARS)
    }

    @Test
    fun window_returnsAllWhenShort() {
        val messages = listOf(
            CoachMessage("1", CoachRole.USER, "hello", 1),
            CoachMessage("2", CoachRole.ASSISTANT, "hi", 2),
        )
        val (summary, recent) = CoachHistoryLogic.window(messages)
        assertEquals("", summary)
        assertEquals(2, recent.size)
    }

    @Test
    fun retain_capsStoredHistory() {
        val messages = (1..250).map { index ->
            CoachMessage("m$index", CoachRole.USER, "t$index", index.toLong())
        }
        val retained = CoachHistoryLogic.retain(messages)
        assertEquals(CoachHistoryLogic.MAX_STORED_MESSAGES, retained.size)
        assertEquals("t51", retained.first().text)
    }
}
