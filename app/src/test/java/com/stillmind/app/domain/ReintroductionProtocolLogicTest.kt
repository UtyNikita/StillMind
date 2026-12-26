package com.stillmind.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

class ReintroductionProtocolLogicTest {
    @Test
    fun readiness_preparesBeforeDay30AndHighlightsOnDay30OrCompleted() {
        assertEquals(
            ReintroductionReadiness.PREPARING,
            ReintroductionProtocolLogic.readiness(ChallengePhase.NOT_CONFIGURED, 0),
        )
        assertEquals(
            ReintroductionReadiness.PREPARING,
            ReintroductionProtocolLogic.readiness(ChallengePhase.ACTIVE, 1),
        )
        assertEquals(
            ReintroductionReadiness.PREPARING,
            ReintroductionProtocolLogic.readiness(ChallengePhase.ACTIVE, 29),
        )
        assertEquals(
            ReintroductionReadiness.READY,
            ReintroductionProtocolLogic.readiness(ChallengePhase.ACTIVE, 30),
        )
        assertEquals(
            ReintroductionReadiness.READY,
            ReintroductionProtocolLogic.readiness(ChallengePhase.COMPLETED, 30),
        )
    }

    @Test
    fun vagueRules_areDetectedAgainstConcreteOperatingProcedures() {
        assertTrue(ReintroductionProtocolLogic.isVagueUsageRule("use less"))
        assertTrue(ReintroductionProtocolLogic.isVagueUsageRule("пользоваться меньше"))
        assertTrue(ReintroductionProtocolLogic.isVagueUsageRule("weniger nutzen"))
        assertTrue(ReintroductionProtocolLogic.isVagueUsageRule("sometimes"))
        assertFalse(ReintroductionProtocolLogic.isVagueUsageRule("19:00–19:30 on laptop"))
        assertFalse(ReintroductionProtocolLogic.isVagueUsageRule("Only after 19:00 for 30 min"))
    }

    @Test
    fun summaryAndFallback_useLocalizedCopy() {
        val rules = listOf(
            rule(
                name = "YouTube",
                value = "Learning",
                bestWay = true,
                usage = "19:00–19:30 on laptop",
                decision = ReintroductionDecision.REINTRODUCE,
            ),
            rule(
                name = "Instagram",
                value = "Friends",
                bestWay = false,
                usage = "",
                decision = ReintroductionDecision.DROP,
            ),
            rule(
                name = "Reddit",
                value = "",
                bestWay = true,
                usage = "use less",
                decision = ReintroductionDecision.UNDECIDED,
            ),
        )

        listOf("values", "values-ru", "values-de").forEach { folder ->
            val strings = loadStrings(folder)
            val summary = ReintroductionProtocolLogic.formatSummary(rules, summaryLabels(strings))
            assertTrue(folder, summary.startsWith(strings.getValue("reintro_summary_title")))
            assertTrue(folder, summary.contains(strings.getValue("reintro_summary_returned")))
            assertTrue(folder, summary.contains("YouTube: 19:00–19:30 on laptop"))
            assertTrue(folder, summary.contains(strings.getValue("reintro_summary_dropped")))
            assertTrue(folder, summary.contains("Instagram"))
            assertTrue(folder, summary.contains(strings.getValue("reintro_summary_undecided")))
            assertTrue(folder, summary.contains(strings.getValue("reintro_summary_best_no")))

            val fallback = ReintroductionProtocolLogic.ruleCheckFallback(rules, ruleCheckLabels(strings))
            assertTrue(folder, fallback.contains(strings.getValue("reintro_check_fallback_header")))
            assertTrue(folder, fallback.contains("YouTube"))
            assertTrue(folder, fallback.contains("19:00–19:30 on laptop"))
            assertTrue(folder, fallback.contains("Instagram"))
            assertTrue(folder, fallback.contains("Reddit"))
            assertFalse(folder, fallback.contains(strings.getValue("reintro_check_fallback_empty")))
            assertEquals(
                strings.getValue("reintro_check_fallback_empty"),
                ReintroductionProtocolLogic.ruleCheckFallback(emptyList(), ruleCheckLabels(strings)),
            )
        }
    }

    @Test
    fun localizedFallback_flagsVagueReturnedRules() {
        val vague = listOf(
            rule(
                name = "YouTube",
                value = "Learning",
                bestWay = true,
                usage = "use less",
                decision = ReintroductionDecision.REINTRODUCE,
            ),
        )
        listOf("values", "values-ru", "values-de").forEach { folder ->
            val strings = loadStrings(folder)
            val fallback = ReintroductionProtocolLogic.ruleCheckFallback(vague, ruleCheckLabels(strings))
            val expected = strings.getValue("reintro_check_fallback_vague").format("YouTube", "use less")
            assertTrue(folder, fallback.contains(expected))
            assertTrue(folder, fallback.contains("19:00"))
        }
    }

    private fun rule(
        name: String,
        value: String,
        bestWay: Boolean,
        usage: String,
        decision: ReintroductionDecision,
    ) = ServiceReintroductionRule(
        id = name.lowercase(),
        serviceName = name,
        valueServed = value,
        isBestWay = bestWay,
        usageRule = usage,
        decision = decision,
        updatedAtMillis = 1L,
    )

    private fun summaryLabels(strings: Map<String, String>) = ReintroductionSummaryLabels(
        title = strings.getValue("reintro_summary_title"),
        returnedHeader = strings.getValue("reintro_summary_returned"),
        droppedHeader = strings.getValue("reintro_summary_dropped"),
        undecidedHeader = strings.getValue("reintro_summary_undecided"),
        serviceRuleLine = strings.getValue("reintro_summary_rule_line"),
        valueLine = strings.getValue("reintro_summary_value_line"),
        bestWayYes = strings.getValue("reintro_summary_best_yes"),
        bestWayNo = strings.getValue("reintro_summary_best_no"),
        emptyRule = strings.getValue("reintro_summary_empty_rule"),
        emptyValue = strings.getValue("reintro_summary_empty_value"),
        emptySection = strings.getValue("reintro_summary_empty_section"),
    )

    private fun ruleCheckLabels(strings: Map<String, String>) = ReintroductionRuleCheckLabels(
        header = strings.getValue("reintro_check_fallback_header"),
        empty = strings.getValue("reintro_check_fallback_empty"),
        vagueLine = strings.getValue("reintro_check_fallback_vague"),
        concreteLine = strings.getValue("reintro_check_fallback_concrete"),
        missingRuleLine = strings.getValue("reintro_check_fallback_missing_rule"),
        dropLine = strings.getValue("reintro_check_fallback_drop"),
        undecidedLine = strings.getValue("reintro_check_fallback_undecided"),
        notBestWayLine = strings.getValue("reintro_check_fallback_not_best"),
        closing = strings.getValue("reintro_check_fallback_closing"),
    )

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
}
