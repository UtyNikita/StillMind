package com.stillmind.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class LeisureSeasonLogicTest {
    @Test
    fun boundaries_doNotOverlapAndCoverTheYear() {
        assertEquals(LeisureSeasonKind.WINTER_SPRING, LeisureSeasonLogic.idFor(LocalDate.of(2026, 1, 1)).kind)
        assertEquals(LeisureSeasonKind.WINTER_SPRING, LeisureSeasonLogic.idFor(LocalDate.of(2026, 4, 30)).kind)
        assertEquals(LeisureSeasonKind.SUMMER, LeisureSeasonLogic.idFor(LocalDate.of(2026, 5, 1)).kind)
        assertEquals(LeisureSeasonKind.SUMMER, LeisureSeasonLogic.idFor(LocalDate.of(2026, 8, 31)).kind)
        assertEquals(LeisureSeasonKind.FALL, LeisureSeasonLogic.idFor(LocalDate.of(2026, 9, 1)).kind)
        assertEquals(LeisureSeasonKind.FALL, LeisureSeasonLogic.idFor(LocalDate.of(2026, 12, 31)).kind)
        assertEquals(2027, LeisureSeasonLogic.next(LocalDate.of(2026, 12, 31)).id.year)
        assertEquals(LeisureSeasonKind.WINTER_SPRING, LeisureSeasonLogic.next(LocalDate.of(2026, 12, 31)).id.kind)
    }

    @Test
    fun windows_useInclusiveSeasonDates() {
        val winter = LeisureSeasonLogic.windowFor(LeisureSeasonId(2026, LeisureSeasonKind.WINTER_SPRING))
        assertEquals(LocalDate.of(2026, 1, 1), winter.start)
        assertEquals(LocalDate.of(2026, 4, 30), winter.endInclusive)
        assertTrue(winter.contains(LocalDate.of(2026, 4, 30)))
        assertFalse(winter.contains(LocalDate.of(2026, 5, 1)))

        val summer = LeisureSeasonLogic.current(LocalDate.of(2026, 7, 4))
        assertEquals(LocalDate.of(2026, 5, 1), summer.start)
        assertEquals(LocalDate.of(2026, 8, 31), summer.endInclusive)

        val fall = LeisureSeasonLogic.current(LocalDate.of(2026, 12, 27))
        assertEquals(LocalDate.of(2026, 9, 1), fall.start)
        assertEquals(LocalDate.of(2026, 12, 31), fall.endInclusive)
        assertEquals(5, fall.daysLeft(LocalDate.of(2026, 12, 27)))
        assertEquals(1, fall.daysLeft(LocalDate.of(2026, 12, 31)))
    }

    @Test
    fun nextSeason_fromAprilMovesToSummer() {
        val next = LeisureSeasonLogic.next(LocalDate.of(2026, 4, 30))
        assertEquals(LeisureSeasonId(2026, LeisureSeasonKind.SUMMER), next.id)
        assertEquals(LocalDate.of(2026, 5, 1), next.start)
    }
}
