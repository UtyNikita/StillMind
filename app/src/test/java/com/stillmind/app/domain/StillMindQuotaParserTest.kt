package com.stillmind.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

class StillMindQuotaParserTest {
    @Test
    fun fromHeaders_readsRemainingLimitAndReset() {
        val quota = StillMindQuotaParser.fromHeaders(
            mapOf(
                "X-StillMind-Remaining" to "32",
                "x-stillmind-limit" to "40",
                "X-StillMind-Reset" to "2026-12-30T00:00:00Z",
            ),
        )
        assertNotNull(quota)
        assertEquals(32, quota!!.remaining)
        assertEquals(40, quota.limit)
        assertEquals(Instant.parse("2026-12-30T00:00:00Z").toEpochMilli(), quota.resetAtEpochMillis)
    }

    @Test
    fun fromHeaders_requiresRemainingAndLimit() {
        assertNull(StillMindQuotaParser.fromHeaders(mapOf("X-StillMind-Remaining" to "3")))
        assertNull(StillMindQuotaParser.fromHeaders(emptyMap()))
        assertNull(
            StillMindQuotaParser.fromHeaders(
                mapOf(
                    "X-StillMind-Remaining" to "-1",
                    "X-StillMind-Limit" to "40",
                ),
            ),
        )
    }

    @Test
    fun fromJson_readsQuotaPayload() {
        val quota = StillMindQuotaParser.fromJson(
            """{"remaining":8,"limit":40,"used":32,"reset":"2026-12-30T00:00:00+01:00"}""",
        )
        assertNotNull(quota)
        assertEquals(8, quota!!.remaining)
        assertEquals(40, quota.limit)
        assertEquals(Instant.parse("2026-12-29T23:00:00Z").toEpochMilli(), quota.resetAtEpochMillis)
    }

    @Test
    fun fromJson_ignoresInvalidPayload() {
        assertNull(StillMindQuotaParser.fromJson("{}"))
        assertNull(StillMindQuotaParser.fromJson("not-json"))
        assertNull(StillMindQuotaParser.fromJson("""{"remaining":2}"""))
    }

    @Test
    fun parseReset_acceptsEpochSecondsAndMillis() {
        assertEquals(1_700_000_000_000L, StillMindQuotaParser.parseReset("1700000000"))
        assertEquals(1_700_000_000_000L, StillMindQuotaParser.parseReset("1700000000000"))
        assertNull(StillMindQuotaParser.parseReset(" "))
    }
}

class SettingsAiCardStateTest {
    private val quota = StillMindQuota(
        remaining = 32,
        limit = 40,
        resetAtEpochMillis = 2_000L,
    )

    @Test
    fun serverSourceShowsFreshQuota() {
        val state = SettingsAiCardState.from(
            source = AiSource.STILLMIND_SERVER,
            quota = quota,
            nowEpochMillis = 1_000L,
        )
        assertTrue(state.showServerCheck)
        assertTrue(state.showQuota)
        assertEquals(32, state.remaining)
        assertEquals(40, state.limit)
        assertEquals(2_000L, state.resetAtEpochMillis)
        assertFalse(state.advancedStartsExpanded)
    }

    @Test
    fun ownKeyAndOfflineHideQuota() {
        val ownKey = SettingsAiCardState.from(AiSource.USER_KEY, quota, nowEpochMillis = 1_000L)
        assertFalse(ownKey.showQuota)
        assertFalse(ownKey.showServerCheck)
        assertNull(ownKey.remaining)

        val offline = SettingsAiCardState.from(AiSource.OFFLINE, quota, nowEpochMillis = 1_000L)
        assertFalse(offline.showQuota)
        assertNull(offline.limit)
    }

    @Test
    fun staleQuotaIsHiddenUntilRefresh() {
        val state = SettingsAiCardState.from(
            source = AiSource.STILLMIND_SERVER,
            quota = quota,
            nowEpochMillis = 2_000L,
        )
        assertFalse(state.showQuota)
        assertNull(state.remaining)
    }
}

class OnboardingPagesTest {
    @Test
    fun apiKeyStepStaysOnlyWhenProxyUrlIsEmpty() {
        assertTrue(OnboardingPages.includeApiKeyStep(null))
        assertTrue(OnboardingPages.includeApiKeyStep(""))
        assertTrue(OnboardingPages.includeApiKeyStep("  "))
        assertFalse(OnboardingPages.includeApiKeyStep("https://stillmind.example.com"))
    }
}
