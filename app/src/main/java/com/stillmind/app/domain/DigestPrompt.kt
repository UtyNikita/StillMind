package com.stillmind.app.domain

object DigestPrompt {
    const val MAX_ITEMS_PER_APP = 12

    fun groupedPayload(items: List<DigestItem>): String {
        return DigestSummary.groups(items).joinToString(separator = "\n\n") { group ->
            val lines = group.items.take(MAX_ITEMS_PER_APP).joinToString("\n") { item ->
                val title = item.title.ifBlank { item.appLabel }
                val snippet = item.text.trim()
                if (snippet.isBlank()) "- $title" else "- $title: $snippet"
            }
            "${group.appLabel} (${group.items.size})\n$lines"
        }
    }

    fun userPrompt(template: String, items: List<DigestItem>): String {
        return template.format(groupedPayload(items))
    }
}
