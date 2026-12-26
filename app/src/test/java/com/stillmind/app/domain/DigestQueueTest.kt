package com.stillmind.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DigestQueueTest {
    private val own = "com.stillmind.app"

    @Test
    fun append_skipsOwnPackageAndBlankPackages() {
        val existing = listOf(item("com.mail", postedAt = 1))
        val skippedOwn = DigestQueue.append(existing, item(own, postedAt = 2), own)
        val skippedBlank = DigestQueue.append(existing, item("  ", postedAt = 3), own)
        assertEquals(existing, skippedOwn)
        assertEquals(existing, skippedBlank)
        assertFalse(DigestQueue.shouldEnqueue(digestEnabled = true, packageName = own, ownPackage = own))
        assertFalse(DigestQueue.shouldEnqueue(digestEnabled = false, packageName = "com.mail", ownPackage = own))
        assertTrue(DigestQueue.shouldEnqueue(digestEnabled = true, packageName = "com.mail", ownPackage = own))
    }

    @Test
    fun append_truncatesTitleAndSnippetAndKeepsNewestWhenCapped() {
        val longTitle = "T".repeat(120)
        val longSnippet = "S".repeat(200)
        val first = DigestQueue.append(
            existing = emptyList(),
            incoming = DigestItem(
                packageName = "com.mail",
                appLabel = "Mail",
                title = longTitle,
                snippet = longSnippet,
                postedAt = 1,
            ),
            ownPackage = own,
        ).single()
        assertEquals(DigestQueue.MAX_TITLE_CHARS + 1, first.title.length)
        assertTrue(first.title.endsWith("…"))
        assertEquals(DigestQueue.MAX_SNIPPET_CHARS + 1, first.snippet.length)
        assertTrue(first.snippet.endsWith("…"))

        val filled = (1..DigestQueue.MAX_ITEMS).map { index ->
            item("com.mail", postedAt = index.toLong(), title = "n$index")
        }
        val capped = DigestQueue.append(
            existing = filled,
            incoming = item("com.chat", postedAt = 1_000, title = "newest"),
            ownPackage = own,
        )
        assertEquals(DigestQueue.MAX_ITEMS, capped.size)
        assertEquals("newest", capped.last().title)
        assertFalse(capped.any { it.title == "n1" })
        assertTrue(capped.any { it.title == "n2" })
    }

    @Test
    fun clear_returnsEmptyQueue() {
        val filled = listOf(item("com.mail", postedAt = 1), item("com.chat", postedAt = 2))
        assertEquals(2, filled.size)
        assertTrue(DigestQueue.clear().isEmpty())
    }

    @Test
    fun truncate_doesNotSplitSurrogatePairs() {
        val emoji = "Hi 👋 there"
        val truncated = DigestQueue.truncate(emoji, 4)
        assertFalse(truncated.contains('\uD83D') && !truncated.contains("👋"))
        assertTrue(truncated.endsWith("…") || truncated.length <= 5)
    }

    private fun item(
        packageName: String,
        postedAt: Long,
        title: String = "Title",
    ) = DigestItem(
        packageName = packageName,
        appLabel = packageName,
        title = title,
        snippet = "Snippet",
        postedAt = postedAt,
    )
}
