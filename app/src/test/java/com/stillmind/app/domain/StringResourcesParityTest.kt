package com.stillmind.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

class StringResourcesParityTest {
    @Test
    fun englishRussianAndGermanShareKeysAndFormatPlaceholders() {
        val english = loadStrings("values")
        val russian = loadStrings("values-ru")
        val german = loadStrings("values-de")

        assertTrue("English strings.xml is empty", english.isNotEmpty())
        assertEquals("Russian keys differ from English", english.keys, russian.keys)
        assertEquals("German keys differ from English", english.keys, german.keys)

        english.keys.forEach { key ->
            val expected = placeholders(english.getValue(key))
            assertEquals("Russian placeholders differ for $key", expected, placeholders(russian.getValue(key)))
            assertEquals("German placeholders differ for $key", expected, placeholders(german.getValue(key)))
        }
    }

    @Test
    fun aiReviewPromptsAskForTheActiveLanguage() {
        assertTrue(loadStrings("values").getValue("ai_system_review").contains("English"))
        assertTrue(loadStrings("values-ru").getValue("ai_system_review").contains("русск", ignoreCase = true))
        assertTrue(loadStrings("values-de").getValue("ai_system_review").contains("Deutsch"))
        assertTrue(loadStrings("values").getValue("ai_system_digest").contains("English"))
        assertTrue(loadStrings("values-ru").getValue("ai_system_digest").contains("русск", ignoreCase = true))
        assertTrue(loadStrings("values-de").getValue("ai_system_digest").contains("Deutsch"))
        assertTrue(loadStrings("values").getValue("review_fallback").contains("%1\$s"))
        assertTrue(loadStrings("values-ru").getValue("review_fallback").contains("%1\$s"))
        assertTrue(loadStrings("values-de").getValue("review_fallback").contains("%1\$s"))
        assertTrue(loadStrings("values").getValue("ai_system_review").contains("trigger", ignoreCase = true))
        assertTrue(loadStrings("values-ru").getValue("ai_system_review").contains("триггер", ignoreCase = true))
        assertTrue(loadStrings("values-de").getValue("ai_system_review").contains("Auslöser"))
        assertTrue(loadStrings("values").getValue("ai_user_review_triggers").contains("%1\$s"))
        assertTrue(loadStrings("values-ru").getValue("ai_user_review_triggers").contains("%1\$s"))
        assertTrue(loadStrings("values-de").getValue("ai_user_review_triggers").contains("%1\$s"))
        assertTrue(loadStrings("values").getValue("ai_system_reintro_check").contains("English"))
        assertTrue(loadStrings("values-ru").getValue("ai_system_reintro_check").contains("русск", ignoreCase = true))
        assertTrue(loadStrings("values-de").getValue("ai_system_reintro_check").contains("Deutsch"))
        assertTrue(loadStrings("values").getValue("ai_user_reintro_check").contains("%1\$s"))
        assertTrue(loadStrings("values-ru").getValue("ai_user_reintro_check").contains("%1\$s"))
        assertTrue(loadStrings("values-de").getValue("ai_user_reintro_check").contains("%1\$s"))
        assertTrue(loadStrings("values").getValue("reintro_check_fallback_vague").contains("%1\$s"))
        assertTrue(loadStrings("values-ru").getValue("reintro_check_fallback_vague").contains("%2\$s"))
        assertTrue(loadStrings("values-de").getValue("reintro_check_fallback_vague").contains("%2\$s"))
        assertTrue(loadStrings("values").getValue("ai_system_weekly").contains("English"))
        assertTrue(loadStrings("values-ru").getValue("ai_system_weekly").contains("русск", ignoreCase = true))
        assertTrue(loadStrings("values-de").getValue("ai_system_weekly").contains("Deutsch"))
        assertTrue(loadStrings("values").getValue("ai_user_weekly").contains("%9\$s"))
        assertTrue(loadStrings("values-ru").getValue("ai_user_weekly").contains("%9\$s"))
        assertTrue(loadStrings("values-de").getValue("ai_user_weekly").contains("%9\$s"))
        assertTrue(loadStrings("values").getValue("weekly_fallback_focus").contains("%3\$s"))
        assertTrue(loadStrings("values-ru").getValue("weekly_fallback_focus").contains("%3\$s"))
        assertTrue(loadStrings("values-de").getValue("weekly_fallback_focus").contains("%3\$s"))
        assertTrue(loadStrings("values").getValue("ai_system_season_review").contains("English"))
        assertTrue(loadStrings("values-ru").getValue("ai_system_season_review").contains("русск", ignoreCase = true))
        assertTrue(loadStrings("values-de").getValue("ai_system_season_review").contains("Deutsch"))
        assertTrue(loadStrings("values").getValue("ai_system_week_draft").contains("English"))
        assertTrue(loadStrings("values-ru").getValue("ai_system_week_draft").contains("русск", ignoreCase = true))
        assertTrue(loadStrings("values-de").getValue("ai_system_week_draft").contains("Deutsch"))
        assertTrue(loadStrings("values").getValue("ai_system_coach").contains("English"))
        assertTrue(loadStrings("values-ru").getValue("ai_system_coach").contains("русск", ignoreCase = true))
        assertTrue(loadStrings("values-de").getValue("ai_system_coach").contains("Deutsch"))
        assertTrue(loadStrings("values").getValue("ai_system_coach").contains("not a doctor", ignoreCase = true))
        assertTrue(loadStrings("values-ru").getValue("ai_system_coach").contains("не врач"))
        assertTrue(loadStrings("values-de").getValue("ai_system_coach").contains("kein Arzt"))
        assertTrue(loadStrings("values").getValue("coach_crisis_telefonseelsorge").contains("0800 111 0 111"))
        assertTrue(loadStrings("values-ru").getValue("coach_crisis_telefonseelsorge").contains("0800 111 0 111"))
        assertTrue(loadStrings("values-de").getValue("coach_crisis_telefonseelsorge").contains("0800 111 0 111"))
        assertTrue(loadStrings("values").getValue("ai_user_weekly").contains("%12\$s"))
        assertTrue(loadStrings("values-ru").getValue("ai_user_weekly").contains("%12\$s"))
        assertTrue(loadStrings("values-de").getValue("ai_user_weekly").contains("%12\$s"))
        assertEquals("Advanced", loadStrings("values").getValue("settings_advanced"))
        assertEquals("Дополнительно", loadStrings("values-ru").getValue("settings_advanced"))
        assertEquals("Erweitert", loadStrings("values-de").getValue("settings_advanced"))
        assertTrue(loadStrings("values").getValue("ai_daily_limit_reached").contains("Advanced"))
        assertTrue(loadStrings("values-ru").getValue("ai_daily_limit_reached").contains("Дополнительно"))
        assertTrue(loadStrings("values-de").getValue("ai_daily_limit_reached").contains("Erweitert"))
        assertTrue(loadStrings("values").getValue("settings_ai_quota_remaining").contains("%1\$d"))
        assertTrue(loadStrings("values-ru").getValue("settings_ai_quota_remaining").contains("%2\$d"))
        assertTrue(loadStrings("values-de").getValue("settings_ai_quota_remaining").contains("%2\$d"))
        assertTrue(loadStrings("values").getValue("onboarding_ai_body").contains("out of the box"))
        assertTrue(loadStrings("values-ru").getValue("onboarding_ai_body").contains("сразу"))
        assertTrue(loadStrings("values-de").getValue("onboarding_ai_body").contains("sofort"))
    }

    private fun loadStrings(folder: String): Map<String, String> {
        val file = stringsFile(folder)
        val document = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file)
        val nodes = document.getElementsByTagName("string")
        val values = linkedMapOf<String, String>()
        for (index in 0 until nodes.length) {
            val node = nodes.item(index)
            val name = node.attributes?.getNamedItem("name")?.nodeValue ?: continue
            values[name] = node.textContent.orEmpty()
        }
        return values
    }

    private fun stringsFile(folder: String): File {
        val candidates = listOf(
            File("src/main/res/$folder/strings.xml"),
            File("app/src/main/res/$folder/strings.xml"),
        )
        return candidates.firstOrNull { it.isFile }
            ?: error("Missing strings.xml for $folder")
    }

    private fun placeholders(value: String): List<String> =
        PLACEHOLDER.findAll(value).map { it.value }.sorted().toList()

    companion object {
        private val PLACEHOLDER = Regex("%(\\d+\\$)?[sd]")
    }
}
