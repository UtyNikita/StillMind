package com.stillmind.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

class WeeklyReportCopyTest {
    @Test
    fun promptAndFallback_useLocalizedNumbersInThreeLanguages() {
        listOf("values", "values-ru", "values-de").forEach { folder ->
            val strings = loadStrings(folder)
            val facts = WeeklyReportFacts(
                totalLabel = "12 h",
                averageLabel = "1 h 45 min",
                trendLabel = "-18%",
                topAppsLabel = "Video 3 h",
                pauseClosed = 4,
                pauseContinued = 2,
                alternativesCompleted = 5,
                topTriggerLabel = strings.getValue("trigger_boredom"),
                peakTimeLabel = strings.getValue("trigger_time_evening"),
                screenTimeAvailable = true,
                trendDeltaPercent = -18,
                leisurePlanned = 6,
                leisureCompleted = 4,
                leisureGoalSummary = "Read: 2",
            )
            val prompt = WeeklyReportCopy.userPrompt(
                template = strings.getValue("ai_user_weekly"),
                facts = facts,
                noneLabel = strings.getValue("ai_none"),
            )
            assertTrue(folder, prompt.contains("12 h"))
            assertTrue(folder, prompt.contains("1 h 45 min"))
            assertTrue(folder, prompt.contains("-18%"))
            assertTrue(folder, prompt.contains("Video 3 h"))
            assertTrue(folder, prompt.contains("4"))
            assertTrue(folder, prompt.contains("5"))
            assertTrue(folder, prompt.contains(strings.getValue("trigger_boredom")))
            assertTrue(folder, prompt.contains(strings.getValue("trigger_time_evening")))
            assertTrue(folder, prompt.contains("4"))
            assertTrue(folder, prompt.contains("6"))
            assertTrue(folder, prompt.contains("Read: 2"))

            val fallback = WeeklyReportCopy.fallback(facts, templates(strings))
            assertTrue(folder, fallback.contains("1."))
            assertTrue(folder, fallback.contains("1 h 45 min"))
            assertTrue(folder, fallback.contains("-18%"))
            assertTrue(folder, fallback.contains(strings.getValue("trigger_boredom")))
            assertTrue(folder, fallback.contains("4"))
            assertTrue(folder, fallback.contains("5"))
            assertTrue(folder, fallback.contains("2.") || fallback.contains("2 "))
            assertTrue(folder, fallback.contains("3.") || fallback.contains("3 "))
            assertTrue(folder, fallback.contains("4"))
            assertTrue(folder, fallback.contains("6"))
            assertTrue(folder, fallback.contains("Read: 2"))
        }
    }

    @Test
    fun fallback_handlesMissingTrendAndMissingTriggers() {
        listOf("values", "values-ru", "values-de").forEach { folder ->
            val strings = loadStrings(folder)
            val facts = WeeklyReportFacts(
                totalLabel = "8 h",
                averageLabel = "1 h 10 min",
                trendLabel = strings.getValue("screen_trends_delta_unavailable"),
                topAppsLabel = strings.getValue("ai_none"),
                pauseClosed = 0,
                pauseContinued = 1,
                alternativesCompleted = 0,
                topTriggerLabel = null,
                peakTimeLabel = null,
                screenTimeAvailable = true,
                trendDeltaPercent = null,
                leisurePlanned = 0,
                leisureCompleted = 0,
            )
            val fallback = WeeklyReportCopy.fallback(facts, templates(strings))
            assertTrue(folder, fallback.contains("1 h 10 min"))
            assertTrue(folder, fallback.contains("8 h"))
            assertFalse(folder, fallback.contains(strings.getValue("trigger_boredom")))
            val unknown = strings.getValue("weekly_fallback_improved_unknown")
                .format("1 h 10 min", "8 h")
            assertEquals(folder, unknown, fallback.substringBefore("\n\n"))
            assertTrue(folder, fallback.contains(strings.getValue("weekly_fallback_leisure_none").substringAfter("\n")))
        }
    }

    @Test
    fun fallback_withoutScreenTime_usesPauseAndAlternativeCounts() {
        val strings = loadStrings("values")
        val facts = WeeklyReportFacts(
            totalLabel = "0 min",
            averageLabel = "0 min",
            trendLabel = "—",
            topAppsLabel = "none",
            pauseClosed = 3,
            pauseContinued = 1,
            alternativesCompleted = 2,
            topTriggerLabel = null,
            peakTimeLabel = null,
            screenTimeAvailable = false,
            trendDeltaPercent = null,
            leisurePlanned = 0,
            leisureCompleted = 0,
        )
        val fallback = WeeklyReportCopy.fallback(facts, templates(strings))
        assertTrue(fallback.contains("3"))
        assertTrue(fallback.contains("1"))
        assertTrue(fallback.contains("2"))
        assertTrue(fallback.startsWith("1. What improved"))
    }

    private fun templates(strings: Map<String, String>) = WeeklyReportTemplates(
        improvedDown = strings.getValue("weekly_fallback_improved_down"),
        improvedUp = strings.getValue("weekly_fallback_improved_up"),
        improvedFlat = strings.getValue("weekly_fallback_improved_flat"),
        improvedUnknown = strings.getValue("weekly_fallback_improved_unknown"),
        improvedNoScreen = strings.getValue("weekly_fallback_improved_no_screen"),
        patternWithTrigger = strings.getValue("weekly_fallback_pattern_trigger"),
        patternWithoutTrigger = strings.getValue("weekly_fallback_pattern_no_trigger"),
        focus = strings.getValue("weekly_fallback_focus"),
        leisure = strings.getValue("weekly_fallback_leisure"),
        leisureNone = strings.getValue("weekly_fallback_leisure_none"),
        noneLabel = strings.getValue("ai_none"),
    )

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
