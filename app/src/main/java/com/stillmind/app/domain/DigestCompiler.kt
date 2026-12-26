package com.stillmind.app.domain

object DigestCompiler {
    suspend fun compile(
        items: List<DigestItem>,
        copy: DigestCopy,
        hasApiKey: Boolean,
        complete: suspend (systemPrompt: String, userPrompt: String) -> String?,
    ): CompiledDigest {
        val fallback = DigestSummary.localText(
            header = copy.fallbackHeader,
            lineTemplate = copy.fallbackLine,
            emptyText = copy.fallbackEmpty,
            items = items,
        )
        if (items.isEmpty() || !hasApiKey) {
            return CompiledDigest(
                summary = fallback,
                fromAi = false,
                itemCount = items.size,
                items = items,
            )
        }
        val aiText = runCatching {
            complete(copy.systemPrompt, DigestPrompt.userPrompt(copy.userPromptTemplate, items))
        }.getOrNull()?.trim().orEmpty()
        return if (aiText.isNotBlank()) {
            CompiledDigest(
                summary = aiText,
                fromAi = true,
                itemCount = items.size,
                items = items,
            )
        } else {
            CompiledDigest(
                summary = fallback,
                fromAi = false,
                itemCount = items.size,
                items = items,
            )
        }
    }
}
