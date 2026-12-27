package com.stillmind.app.domain

import com.stillmind.app.data.prefs.InMemoryOfflineAlternativesStorage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.time.LocalDate
import java.time.LocalDateTime
import javax.xml.parsers.DocumentBuilderFactory
import kotlin.random.Random

class StillMindWidgetStateBuilderTest {
    private val today = LocalDate.of(2026, 12, 26)
    private val mondayMorning = LocalDateTime.of(2026, 12, 21, 9, 0)
    private val mondayAfternoon = LocalDateTime.of(2026, 12, 21, 14, 0)

    @Test
    fun challenge_coversNotStartedInProgressAndCompleted() {
        assertEquals(
            WidgetChallengeState.NotStarted,
            StillMindWidgetStateBuilder.challenge(null, today),
        )
        assertEquals(
            WidgetChallengeState.NotStarted,
            StillMindWidgetStateBuilder.challenge(today.plusDays(2), today),
        )
        assertEquals(
            WidgetChallengeState.InProgress(day = 5),
            StillMindWidgetStateBuilder.challenge(today.minusDays(4), today),
        )
        assertEquals(
            WidgetChallengeState.Completed(),
            StillMindWidgetStateBuilder.challenge(today.minusDays(30), today),
        )
    }

    @Test
    fun screenTime_isMissingWithoutUsageAccessAndPresentWhenGranted() {
        assertNull(StillMindWidgetStateBuilder.screenTimeMinutes(usageAccessGranted = false, minutes = 102))
        assertEquals(102, StillMindWidgetStateBuilder.screenTimeMinutes(usageAccessGranted = true, minutes = 102))
        assertEquals(0, StillMindWidgetStateBuilder.screenTimeMinutes(usageAccessGranted = true, minutes = null))
        assertEquals("—", StillMindWidgetFormatter.formatScreenTime(null, englishCopy()))
        assertEquals("1 h 42 m", StillMindWidgetFormatter.formatScreenTime(102, englishCopy()))
        assertEquals("42 m", StillMindWidgetFormatter.formatScreenTime(42, englishCopy()))
    }

    @Test
    fun quietHours_showUntilTimeOnlyWhileActive() {
        val enabled = QuietHoursSettings(enabled = true)
        val until = StillMindWidgetStateBuilder.quietHoursUntil(enabled, mondayMorning)
        assertEquals(LocalDateTime.of(2026, 12, 21, 13, 0), until)
        assertEquals("Quiet until 13:00", StillMindWidgetFormatter.formatQuietUntil(until, englishCopy()))

        assertNull(StillMindWidgetStateBuilder.quietHoursUntil(enabled, mondayAfternoon))
        assertNull(StillMindWidgetFormatter.formatQuietUntil(null, englishCopy()))
        assertNull(
            StillMindWidgetStateBuilder.quietHoursUntil(
                QuietHoursSettings(enabled = false),
                mondayMorning,
            ),
        )
    }

    @Test
    fun offlineAlternative_keepsLastShownAndShuffleAvoidsImmediateRepeat() {
        val store = OfflineAlternativesStore(
            storage = InMemoryOfflineAlternativesStorage(),
            today = { today.toString() },
            random = Random(11),
        )
        val first = store.pick()
        assertNotNull(first)
        val snapshot = store.snapshot()
        assertEquals(first!!.id, StillMindWidgetStateBuilder.currentAlternative(snapshot)?.id)
        assertTrue(!StillMindWidgetStateBuilder.needsFreshAlternative(snapshot))

        var previous = first!!
        repeat(20) {
            val next = StillMindWidgetStateBuilder.shuffleAlternative(store.snapshot(), Random(it + 3))
            assertNotNull(next)
            assertNotEquals(previous.id, next!!.id)
            val picked = store.pick()
            assertNotNull(picked)
            previous = picked!!
        }
    }

    @Test
    fun shuffle_canRepeatWhenOnlyOneVisibleAlternativeRemains() {
        val store = OfflineAlternativesStore(
            storage = InMemoryOfflineAlternativesStorage(),
            today = { today.toString() },
            random = Random(1),
        )
        OfflineAlternativesLogic.PRESET_IDS.filter { it != "read_5_pages" }.forEach { store.setHidden(it, true) }
        val first = StillMindWidgetStateBuilder.shuffleAlternative(store.snapshot(), Random(2))
        val second = StillMindWidgetStateBuilder.shuffleAlternative(
            store.snapshot().copy(lastShownId = first?.id),
            Random(3),
        )
        assertEquals("read_5_pages", first?.id)
        assertEquals("read_5_pages", second?.id)
    }

    @Test
    fun build_rollsTodaySwitchesAndHidesZeroCount() {
        val alternatives = OfflineAlternativesState(
            lastShownId = "read_5_pages",
            completionsDate = "2026-12-25",
            todayCompleted = 4,
        )
        val state = StillMindWidgetStateBuilder.build(
            challengeStartDate = today.minusDays(4),
            today = today,
            usageAccessGranted = true,
            todayScreenTimeMinutes = 102,
            quietHours = QuietHoursSettings(enabled = true),
            now = mondayMorning,
            alternatives = alternatives,
        )
        assertEquals(WidgetChallengeState.InProgress(5), state.challenge)
        assertEquals(102, state.screenTimeMinutes)
        assertEquals("read_5_pages", state.alternative?.id)
        assertEquals(0, state.todayOfflineSwitches)
        assertNull(StillMindWidgetFormatter.formatOfflineSwitches(state.todayOfflineSwitches, englishCopy()))
        assertEquals("2 offline today", StillMindWidgetFormatter.formatOfflineSwitches(2, englishCopy()))
    }

    @Test
    fun localizedFormatting_usesEnglishRussianAndGermanCopy() {
        val inProgress = StillMindWidgetState(
            challenge = WidgetChallengeState.InProgress(5),
            screenTimeMinutes = 102,
            quietHoursUntil = LocalDateTime.of(2026, 12, 21, 13, 0),
            alternative = OfflineAlternativesLogic.assemble(OfflineAlternativesState()).first { it.id == "read_5_pages" },
            todayOfflineSwitches = 2,
            plannedBlockLabel = null,
        )
        val completed = inProgress.copy(challenge = WidgetChallengeState.Completed())
        val notStarted = inProgress.copy(
            challenge = WidgetChallengeState.NotStarted,
            screenTimeMinutes = null,
            quietHoursUntil = null,
            todayOfflineSwitches = 0,
        )

        val english = StillMindWidgetFormatter.format(inProgress, copyFrom("values"), "Read 5 pages of a book")
        assertEquals("Day 5 / 30", english.challengeLabel)
        assertEquals("1 h 42 m", english.screenTimeLabel)
        assertEquals("Quiet until 13:00", english.quietHoursLabel)
        assertEquals("Read 5 pages of a book", english.alternativeTitle)
        assertEquals("2 offline today", english.offlineSwitchesLabel)
        assertEquals("30/30 Completed", StillMindWidgetFormatter.formatChallenge(completed.challenge, copyFrom("values")))
        val englishIdle = StillMindWidgetFormatter.format(notStarted, copyFrom("values"), null)
        assertEquals("Start 30-day challenge", englishIdle.challengeLabel)
        assertEquals("—", englishIdle.screenTimeLabel)
        assertNull(englishIdle.quietHoursLabel)
        assertEquals("Add a calm offline alternative in StillMind", englishIdle.alternativeTitle)

        val russian = StillMindWidgetFormatter.format(inProgress, copyFrom("values-ru"), "Прочитать 5 страниц книги")
        assertEquals("День 5 / 30", russian.challengeLabel)
        assertEquals("1 ч 42 м", russian.screenTimeLabel)
        assertEquals("Тихо до 13:00", russian.quietHoursLabel)
        assertEquals("2 офлайн сегодня", russian.offlineSwitchesLabel)
        assertEquals("30/30 Завершено", StillMindWidgetFormatter.formatChallenge(completed.challenge, copyFrom("values-ru")))
        assertEquals("Начать 30-дневный челлендж", StillMindWidgetFormatter.formatChallenge(notStarted.challenge, copyFrom("values-ru")))

        val german = StillMindWidgetFormatter.format(inProgress, copyFrom("values-de"), "5 Seiten eines Buches lesen")
        assertEquals("Tag 5 / 30", german.challengeLabel)
        assertEquals("1 Std. 42 Min.", german.screenTimeLabel)
        assertEquals("Ruhe bis 13:00", german.quietHoursLabel)
        assertEquals("2 offline heute", german.offlineSwitchesLabel)
        assertEquals("30/30 Abgeschlossen", StillMindWidgetFormatter.formatChallenge(completed.challenge, copyFrom("values-de")))
        assertEquals("30-Tage-Challenge starten", StillMindWidgetFormatter.formatChallenge(notStarted.challenge, copyFrom("values-de")))
    }

    private fun englishCopy(): StillMindWidgetCopy = copyFrom("values")

    private fun copyFrom(folder: String): StillMindWidgetCopy {
        val strings = loadStrings(folder)
        return StillMindWidgetCopy(
            challengeStart = strings.getValue("widget_challenge_start"),
            challengeDay = strings.getValue("widget_challenge_day"),
            challengeCompleted = strings.getValue("widget_challenge_completed"),
            screenMissing = strings.getValue("widget_screen_missing"),
            screenHoursMinutes = strings.getValue("widget_screen_hours_minutes"),
            screenMinutesOnly = strings.getValue("widget_screen_minutes_only"),
            quietUntil = strings.getValue("widget_quiet_until"),
            offlineEmpty = strings.getValue("widget_offline_empty"),
            offlineSwitches = strings.getValue("widget_offline_switches"),
            plannedBlock = strings.getValue("widget_planned_block"),
        )
    }

    private fun loadStrings(folder: String): Map<String, String> {
        val file = listOf(
            File("src/main/res/$folder/strings.xml"),
            File("app/src/main/res/$folder/strings.xml"),
        ).firstOrNull { it.isFile } ?: error("Missing strings.xml for $folder")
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
