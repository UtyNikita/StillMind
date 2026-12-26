package com.stillmind.app.domain

object ApiKeyMasker {
    private const val SHORT_MASK = "••••••••"

    fun mask(raw: String?): String? {
        val key = raw?.trim().orEmpty()
        if (key.isEmpty()) return null
        if (key.length < 10) return SHORT_MASK
        return key.take(3) + "..." + key.takeLast(4)
    }
}
