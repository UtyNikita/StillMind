package com.stillmind.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

class ApiKeyMaskerTest {
    @Test
    fun mask_returnsNullForBlankKeys() {
        assertNull(ApiKeyMasker.mask(null))
        assertNull(ApiKeyMasker.mask(""))
        assertNull(ApiKeyMasker.mask("   "))
    }

    @Test
    fun mask_hidesShortKeysCompletely() {
        val shortKey = "sk-short"
        val masked = ApiKeyMasker.mask(shortKey)
        assertEquals("••••••••", masked)
        assertFalse(masked!!.contains(shortKey))
    }

    @Test
    fun mask_keepsOnlyPrefixAndSuffixForStandardKeys() {
        val key = "sk-proj-abcdefghijklmnopqrstuvwxyz"
        val masked = ApiKeyMasker.mask(key)
        assertEquals("sk-...wxyz", masked)
        assertFalse(masked!!.contains(key))
        assertFalse(masked.contains("proj-abcdefghij"))
    }

    @Test
    fun mask_trimsWhitespaceAndNeverReturnsTheFullKey() {
        val key = "  sk-1234567890abcd  "
        val masked = ApiKeyMasker.mask(key)
        assertEquals("sk-...abcd", masked)
        assertFalse(masked == key.trim())
    }
}
