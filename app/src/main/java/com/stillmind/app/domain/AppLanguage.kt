package com.stillmind.app.domain

import java.util.Locale

enum class AppLanguage(val languageTag: String?) {
    SYSTEM(null),
    RUSSIAN("ru"),
    ENGLISH("en"),
    GERMAN("de"),
    ;

    fun resolveLocale(systemLocale: Locale): Locale {
        val tag = languageTag ?: return systemLocale
        return Locale.forLanguageTag(tag)
    }

    companion object {
        fun fromLanguageTags(tags: String?): AppLanguage {
            val first = tags
                ?.split(',')
                ?.firstOrNull()
                ?.trim()
                .orEmpty()
            if (first.isEmpty()) return SYSTEM
            val language = first.substringBefore('-').lowercase()
            return entries.firstOrNull { it.languageTag == language } ?: SYSTEM
        }
    }
}
