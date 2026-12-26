package com.stillmind.app.domain

import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Locale

class AppLocaleResolutionTest {
    private val german = Locale.GERMANY

    @Test
    fun resolveLocale_overridesGermanSystemLocaleWhenAppLanguageIsSelected() {
        assertEquals("ru", AppLanguage.RUSSIAN.resolveLocale(german).language)
        assertEquals("en", AppLanguage.ENGLISH.resolveLocale(german).language)
        assertEquals("de", AppLanguage.GERMAN.resolveLocale(Locale("ru")).language)
    }

    @Test
    fun resolveLocale_keepsSystemLocaleWhenFollowingDeviceLanguage() {
        assertEquals("de", AppLanguage.SYSTEM.resolveLocale(german).language)
        assertEquals("ru", AppLanguage.SYSTEM.resolveLocale(Locale("ru")).language)
    }
}
