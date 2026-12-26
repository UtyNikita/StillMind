package com.stillmind.app.domain

object DigestQueue {
    const val MAX_ITEMS = 100
    const val MAX_TITLE_CHARS = 80
    const val MAX_SNIPPET_CHARS = 140

    fun shouldEnqueue(
        digestEnabled: Boolean,
        packageName: String,
        ownPackage: String,
    ): Boolean {
        if (!digestEnabled) return false
        if (packageName.isBlank()) return false
        if (packageName == ownPackage) return false
        return true
    }

    fun fromCaptured(
        packageName: String,
        appLabel: String,
        title: String,
        text: String,
        postedAt: Long,
    ): DigestItem = DigestItem(
        packageName = packageName,
        appLabel = appLabel.ifBlank { packageName },
        title = truncate(title, MAX_TITLE_CHARS),
        snippet = truncate(text, MAX_SNIPPET_CHARS),
        postedAt = postedAt,
    )

    fun append(
        existing: List<DigestItem>,
        incoming: DigestItem,
        ownPackage: String,
        maxItems: Int = MAX_ITEMS,
    ): List<DigestItem> {
        if (!shouldEnqueue(digestEnabled = true, packageName = incoming.packageName, ownPackage = ownPackage)) {
            return existing
        }
        val sanitized = incoming.copy(
            appLabel = incoming.appLabel.ifBlank { incoming.packageName },
            title = truncate(incoming.title, MAX_TITLE_CHARS),
            snippet = truncate(incoming.snippet, MAX_SNIPPET_CHARS),
        )
        return cap(existing + sanitized, maxItems)
    }

    fun cap(items: List<DigestItem>, maxItems: Int = MAX_ITEMS): List<DigestItem> {
        if (items.size <= maxItems) return items
        return items
            .sortedWith(compareByDescending<DigestItem> { it.postedAt }.thenByDescending { it.id })
            .take(maxItems)
            .sortedWith(compareBy<DigestItem> { it.postedAt }.thenBy { it.id })
    }

    fun clear(): List<DigestItem> = emptyList()

    fun truncate(value: String, maxChars: Int): String {
        val trimmed = value.trim()
        if (maxChars <= 0) return ""
        if (trimmed.length <= maxChars) return trimmed
        var end = maxChars
        if (end < trimmed.length && trimmed[end - 1].isHighSurrogate() && trimmed[end].isLowSurrogate()) {
            end -= 1
        }
        return trimmed.substring(0, end).trimEnd() + "…"
    }
}
