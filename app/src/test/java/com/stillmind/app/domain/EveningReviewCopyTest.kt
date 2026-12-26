package com.stillmind.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

class EveningReviewCopyTest {
    @Test
    fun promptAndFallback_includeLocalizedTriggersWhenPresent() {
        listOf("values", "values-ru", "values-de").forEach { folder ->
            val strings = loadStrings(folder)
            val facts = TriggerReviewFacts(
                todayCount = 2,
                todayBreakdown = EveningReviewCopy.formatBreakdown(
                    counts = mapOf(
                        RelapseTrigger.BOREDOM to 1,
                        RelapseTrigger.STRESS to 1,
                    ),
                    labelFor = { trigger -> triggerLabel(strings, trigger) },
                    itemTemplate = strings.getValue("trigger_breakdown_item"),
                    noneLabel = strings.getValue("ai_none"),
                ),
                topTriggerLabel = strings.getValue("trigger_boredom"),
                peakTimeLabel = strings.getValue("trigger_time_evening"),
            )
            val prompt = EveningReviewCopy.userPrompt(
                basePrompt = strings.getValue("ai_user_review").format("1 h", "Mail", "none", "kept"),
                triggerSection = EveningReviewCopy.triggerSection(
                    withTriggersTemplate = strings.getValue("ai_user_review_triggers"),
                    withoutTriggers = strings.getValue("ai_user_review_triggers_none"),
                    facts = facts,
                    noneLabel = strings.getValue("ai_none"),
                ),
            )
            assertTrue(folder, prompt.contains(strings.getValue("trigger_boredom")))
            assertTrue(folder, prompt.contains(strings.getValue("trigger_time_evening")))
            assertFalse(folder, prompt.contains(strings.getValue("ai_user_review_triggers_none")))

            val fallback = EveningReviewCopy.fallback(
                baseFallback = strings.getValue("review_fallback").format("1 h", strings.getValue("review_fallback_kept")),
                triggerFallback = EveningReviewCopy.triggerFallback(
                    template = strings.getValue("review_fallback_triggers"),
                    facts = facts,
                    suggestion = strings.getValue("review_suggestion_boredom"),
                    noneLabel = strings.getValue("ai_none"),
                ),
            )
            assertTrue(folder, fallback.contains(strings.getValue("trigger_boredom")))
            assertTrue(folder, fallback.contains(strings.getValue("review_suggestion_boredom")))
            assertTrue(folder, fallback.contains("2"))
        }
    }

    @Test
    fun promptAndFallback_stayNeutralWhenNoTriggersLogged() {
        listOf("values", "values-ru", "values-de").forEach { folder ->
            val strings = loadStrings(folder)
            val facts = TriggerReviewFacts(
                todayCount = 0,
                todayBreakdown = strings.getValue("ai_none"),
                topTriggerLabel = null,
                peakTimeLabel = null,
            )
            val prompt = EveningReviewCopy.userPrompt(
                basePrompt = strings.getValue("ai_user_review").format("20 min", "none", "none", "none"),
                triggerSection = EveningReviewCopy.triggerSection(
                    withTriggersTemplate = strings.getValue("ai_user_review_triggers"),
                    withoutTriggers = strings.getValue("ai_user_review_triggers_none"),
                    facts = facts,
                    noneLabel = strings.getValue("ai_none"),
                ),
            )
            assertTrue(folder, prompt.contains(strings.getValue("ai_user_review_triggers_none")))
            assertFalse(folder, prompt.contains(strings.getValue("trigger_boredom")))

            val fallback = EveningReviewCopy.fallback(
                baseFallback = strings.getValue("review_fallback").format("20 min", strings.getValue("review_fallback_none")),
                triggerFallback = EveningReviewCopy.triggerFallback(
                    template = strings.getValue("review_fallback_triggers"),
                    facts = facts,
                    suggestion = strings.getValue("review_suggestion_generic"),
                    noneLabel = strings.getValue("ai_none"),
                ),
            )
            assertEquals(folder, strings.getValue("review_fallback").format("20 min", strings.getValue("review_fallback_none")), fallback)
            assertFalse(folder, fallback.contains(strings.getValue("review_suggestion_boredom")))
        }
    }

    private fun triggerLabel(strings: Map<String, String>, trigger: RelapseTrigger): String = when (trigger) {
        RelapseTrigger.BOREDOM -> strings.getValue("trigger_boredom")
        RelapseTrigger.FATIGUE -> strings.getValue("trigger_fatigue")
        RelapseTrigger.STRESS -> strings.getValue("trigger_stress")
        RelapseTrigger.HABIT -> strings.getValue("trigger_habit")
        RelapseTrigger.PROCRASTINATION -> strings.getValue("trigger_procrastination")
    }

    private fun loadStrings(folder: String): Map<String, String> {
        val file = listOf(
            File("src/main/res/$folder/strings.xml"),
            File("app/src/main/res/$folder/strings.xml"),
        ).first { it.isFile }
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
}
