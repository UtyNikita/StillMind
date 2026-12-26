package com.stillmind.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppVersionTest {
    @Test
    fun compare_treatsVPrefixAndMultiDigitPartsNumerically() {
        assertEquals(1, AppVersion.compare("v1.0.10", "1.0.9"))
        assertEquals(-1, AppVersion.compare("1.0.9", "v1.0.10"))
        assertTrue(AppVersion.isNewer("v1.0.10", "1.0.9"))
        assertFalse(AppVersion.isNewer("1.0.9", "v1.0.10"))
    }

    @Test
    fun compare_equalVersionsIgnorePrefixAndPadding() {
        assertEquals(0, AppVersion.compare("v1.0.7", "1.0.7"))
        assertEquals(0, AppVersion.compare("1.0", "1.0.0"))
        assertFalse(AppVersion.isNewer("v1.0.7", "1.0.7"))
        assertFalse(AppVersion.isNewer("1.0.6", "1.0.7"))
    }

    @Test
    fun compare_returnsNullForMalformedStrings() {
        assertNull(AppVersion.compare("", "1.0.1"))
        assertNull(AppVersion.compare("v", "1.0.1"))
        assertNull(AppVersion.compare("1.0.x", "1.0.1"))
        assertNull(AppVersion.compare("abc", "1.0.1"))
        assertNull(AppVersion.compare("1..2", "1.0.1"))
        assertNull(AppVersion.parse("1.0.1-beta"))
        assertFalse(AppVersion.isNewer("not-a-version", "1.0.1"))
        assertFalse(AppVersion.isNewer("1.0.2", "broken"))
    }
}
