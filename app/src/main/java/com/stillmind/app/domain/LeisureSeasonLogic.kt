package com.stillmind.app.domain

import java.time.LocalDate
import java.time.Month

object LeisureSeasonLogic {
    fun current(today: LocalDate): LeisureSeasonWindow = windowFor(idFor(today))

    fun next(today: LocalDate): LeisureSeasonWindow = next(current(today).id)

    fun next(id: LeisureSeasonId): LeisureSeasonWindow = windowFor(nextId(id))

    fun previous(id: LeisureSeasonId): LeisureSeasonWindow = windowFor(previousId(id))

    fun idFor(date: LocalDate): LeisureSeasonId {
        val kind = when (date.month) {
            Month.JANUARY, Month.FEBRUARY, Month.MARCH, Month.APRIL -> LeisureSeasonKind.WINTER_SPRING
            Month.MAY, Month.JUNE, Month.JULY, Month.AUGUST -> LeisureSeasonKind.SUMMER
            else -> LeisureSeasonKind.FALL
        }
        return LeisureSeasonId(year = date.year, kind = kind)
    }

    fun windowFor(id: LeisureSeasonId): LeisureSeasonWindow {
        val start = when (id.kind) {
            LeisureSeasonKind.WINTER_SPRING -> LocalDate.of(id.year, Month.JANUARY, 1)
            LeisureSeasonKind.SUMMER -> LocalDate.of(id.year, Month.MAY, 1)
            LeisureSeasonKind.FALL -> LocalDate.of(id.year, Month.SEPTEMBER, 1)
        }
        val end = when (id.kind) {
            LeisureSeasonKind.WINTER_SPRING -> LocalDate.of(id.year, Month.APRIL, 30)
            LeisureSeasonKind.SUMMER -> LocalDate.of(id.year, Month.AUGUST, 31)
            LeisureSeasonKind.FALL -> LocalDate.of(id.year, Month.DECEMBER, 31)
        }
        return LeisureSeasonWindow(id = id, start = start, endInclusive = end)
    }

    fun nextId(id: LeisureSeasonId): LeisureSeasonId = when (id.kind) {
        LeisureSeasonKind.WINTER_SPRING -> LeisureSeasonId(id.year, LeisureSeasonKind.SUMMER)
        LeisureSeasonKind.SUMMER -> LeisureSeasonId(id.year, LeisureSeasonKind.FALL)
        LeisureSeasonKind.FALL -> LeisureSeasonId(id.year + 1, LeisureSeasonKind.WINTER_SPRING)
    }

    fun previousId(id: LeisureSeasonId): LeisureSeasonId = when (id.kind) {
        LeisureSeasonKind.WINTER_SPRING -> LeisureSeasonId(id.year - 1, LeisureSeasonKind.FALL)
        LeisureSeasonKind.SUMMER -> LeisureSeasonId(id.year, LeisureSeasonKind.WINTER_SPRING)
        LeisureSeasonKind.FALL -> LeisureSeasonId(id.year, LeisureSeasonKind.SUMMER)
    }
}
