package com.stillmind.app.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class AppLanguageTest {
    @Test
    fun fromLanguageTags_mapsSupportedLocalesAndSystemDefault() {
        assertEquals(AppLanguage.SYSTEM, AppLanguage.fromLanguageTags(null))
        assertEquals(AppLanguage.SYSTEM, AppLanguage.fromLanguageTags(""))
        assertEquals(AppLanguage.SYSTEM, AppLanguage.fromLanguageTags("   "))
        assertEquals(AppLanguage.RUSSIAN, AppLanguage.fromLanguageTags("ru"))
        assertEquals(AppLanguage.RUSSIAN, AppLanguage.fromLanguageTags("ru-RU"))
        assertEquals(AppLanguage.ENGLISH, AppLanguage.fromLanguageTags("en-US"))
        assertEquals(AppLanguage.GERMAN, AppLanguage.fromLanguageTags("de-DE,en"))
        assertEquals(AppLanguage.SYSTEM, AppLanguage.fromLanguageTags("fr-FR"))
    }

    @Test
    fun languageTags_matchSwitcherChoices() {
        assertEquals(null, AppLanguage.SYSTEM.languageTag)
        assertEquals("ru", AppLanguage.RUSSIAN.languageTag)
        assertEquals("en", AppLanguage.ENGLISH.languageTag)
        assertEquals("de", AppLanguage.GERMAN.languageTag)
    }
}
