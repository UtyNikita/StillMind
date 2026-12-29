package com.stillmind.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OpenAiAndFallbackTest {
    @Test
    fun parseContent_readsAssistantMessage() {
        val raw = """
            {"choices":[{"message":{"role":"assistant","content":"  Спокойный ответ  "}}]}
        """.trimIndent()
        val result = OpenAiResponseParser.parseContent(raw)
        assertTrue(result.isSuccess)
        assertEquals("Спокойный ответ", result.getOrThrow())
    }

    @Test
    fun parseContent_failsOnEmptyOrInvalidJson() {
        assertTrue(OpenAiResponseParser.parseContent("{}").isFailure)
        assertTrue(OpenAiResponseParser.parseContent("not-json").isFailure)
        assertTrue(OpenAiResponseParser.parseContent("""{"choices":[{"message":{"content":"  "}}]}""").isFailure)
    }

    @Test
    fun parseErrorMessage_readsApiError() {
        val raw = """{"error":{"message":"Incorrect API key provided","type":"invalid_request_error"}}"""
        assertEquals("Incorrect API key provided", OpenAiResponseParser.parseErrorMessage(raw))
    }

    @Test
    fun fallback_usesDemoWhenKeyMissing() {
        assertTrue(AiFallback.shouldUseDemo(null))
        assertTrue(AiFallback.shouldUseDemo("  "))
        assertFalse(AiFallback.shouldUseDemo("sk-test"))
        assertTrue(AiFallback.shouldUseDemo(null, null))
        assertTrue(AiFallback.shouldUseDemo("", "  "))
        assertFalse(AiFallback.shouldUseDemo(null, "https://stillmind.example.com"))
        assertFalse(AiFallback.shouldUseDemo("sk-test", "https://stillmind.example.com"))
    }

    @Test
    fun aiSource_prefersPersonalKeyThenServerThenOffline() {
        assertEquals(AiSource.USER_KEY, AiSourceResolver.resolve("sk-test", "https://stillmind.example.com"))
        assertEquals(AiSource.STILLMIND_SERVER, AiSourceResolver.resolve("", "https://stillmind.example.com"))
        assertEquals(AiSource.OFFLINE, AiSourceResolver.resolve(null, ""))
        assertEquals(AiSource.OFFLINE, AiSourceResolver.resolve("  ", null))
    }

    @Test
    fun aiErrorCodes_detectLimitAndUnreachable() {
        assertTrue(AiErrorCodes.isDailyLimit("daily_limit_reached"))
        assertTrue(AiErrorCodes.isDailyLimit("global_budget_exceeded"))
        assertFalse(AiErrorCodes.isDailyLimit("upstream_error"))
        assertTrue(AiErrorCodes.isUnreachable("server_unreachable", "timeout"))
        assertTrue(AiErrorCodes.isUnreachable(null, "failed to connect"))
        assertFalse(AiErrorCodes.isUnreachable("invalid_token", "invalid_token"))
    }

    @Test
    fun fallback_buildsPauseAndDigestText() {
        val pause = AiFallback.pauseText("plain", "try %1${'$'}s", listOf("walk"))
        assertEquals("try walk", pause)
        assertEquals("plain", AiFallback.pauseText("plain", "try %1${'$'}s", emptyList()))

        val digest = AiFallback.digestText(
            header = "Summary",
            lineTemplate = "%1${'$'}s: %2${'$'}d",
            emptyText = "empty",
            groups = listOf(
                NotificationGroup(
                    packageName = "a",
                    appLabel = "Alpha",
                    items = listOf(CapturedNotification(packageName = "a", appLabel = "Alpha", title = "", text = "", postedAt = 1)),
                ),
            ),
        )
        assertEquals("Summary\nAlpha: 1", digest)
        assertEquals(
            "empty",
            AiFallback.digestText("Summary", "%1${'$'}s: %2${'$'}d", "empty", emptyList()),
        )
    }
}
