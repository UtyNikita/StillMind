package com.stillmind.app.domain

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DigestCompilerTest {
    private val copy = DigestCopy(
        systemPrompt = "Reply in English with 2-4 lines.",
        userPromptTemplate = "Grouped notifications:\n%1\$s",
        fallbackHeader = "Short digest without AI:",
        fallbackLine = "%1\$s: %2\$d",
        fallbackEmpty = "No notifications in the digest yet.",
    )

    private val items = listOf(
        DigestItem(1, "chat", "Chat", "Ping", "Hello", 20),
        DigestItem(2, "mail", "Mail", "Invoice", "Due today", 10),
        DigestItem(3, "chat", "Chat", "Ping 2", "Still here", 30),
    )

    @Test
    fun localFallback_groupsByAppCount() {
        val text = DigestSummary.localText(
            header = copy.fallbackHeader,
            lineTemplate = copy.fallbackLine,
            emptyText = copy.fallbackEmpty,
            items = items,
        )
        assertEquals("Short digest without AI:\nChat: 2\nMail: 1", text)
        assertEquals(
            copy.fallbackEmpty,
            DigestSummary.localText(copy.fallbackHeader, copy.fallbackLine, copy.fallbackEmpty, emptyList()),
        )
    }

    @Test
    fun compile_usesAiWhenKeyAndCallSucceed() = runTest {
        var capturedSystem = ""
        var capturedUser = ""
        val compiled = DigestCompiler.compile(
            items = items,
            copy = copy,
            hasApiKey = true,
            complete = { system, user ->
                capturedSystem = system
                capturedUser = user
                "Two useful notes, the rest can wait."
            },
        )
        assertTrue(compiled.fromAi)
        assertEquals("Two useful notes, the rest can wait.", compiled.summary)
        assertEquals(copy.systemPrompt, capturedSystem)
        assertTrue(capturedUser.contains("Chat (2)"))
        assertTrue(capturedUser.contains("Mail (1)"))
        assertTrue(capturedUser.contains("Invoice: Due today"))
        assertEquals(3, compiled.itemCount)
    }

    @Test
    fun compile_fallsBackWhenKeyMissingOrApiFails() = runTest {
        val missingKey = DigestCompiler.compile(
            items = items,
            copy = copy,
            hasApiKey = false,
            complete = { _, _ -> "should not be used" },
        )
        assertFalse(missingKey.fromAi)
        assertEquals("Short digest without AI:\nChat: 2\nMail: 1", missingKey.summary)

        val failed = DigestCompiler.compile(
            items = items,
            copy = copy,
            hasApiKey = true,
            complete = { _, _ -> null },
        )
        assertFalse(failed.fromAi)
        assertEquals(missingKey.summary, failed.summary)

        val threw = DigestCompiler.compile(
            items = items,
            copy = copy,
            hasApiKey = true,
            complete = { _, _ -> error("network") },
        )
        assertFalse(threw.fromAi)
        assertEquals(missingKey.summary, threw.summary)
    }

    @Test
    fun prompt_includesGroupedAppsAndActiveLanguageInstruction() {
        val payload = DigestPrompt.groupedPayload(items)
        assertTrue(payload.contains("Chat (2)"))
        assertTrue(payload.contains("- Ping: Hello"))
        val user = DigestPrompt.userPrompt(copy.userPromptTemplate, items)
        assertTrue(user.startsWith("Grouped notifications:"))
        assertTrue(copy.systemPrompt.contains("English"))
    }
}
