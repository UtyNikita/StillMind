package com.stillmind.app.data.prefs

import java.time.LocalDate

interface ScreenTimeHistoryStorage {
    fun load(): Map<LocalDate, Int>
    fun save(values: Map<LocalDate, Int>)
}

class InMemoryScreenTimeHistoryStorage(
    initial: Map<LocalDate, Int> = emptyMap(),
) : ScreenTimeHistoryStorage {
    @Volatile
    var stored: Map<LocalDate, Int> = initial
        private set

    override fun load(): Map<LocalDate, Int> = stored

    override fun save(values: Map<LocalDate, Int>) {
        stored = values
    }
}
