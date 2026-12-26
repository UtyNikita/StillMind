package com.stillmind.app.domain

import com.stillmind.app.data.prefs.ScreenTimeHistoryStorage
import java.time.LocalDate

class ScreenTimeHistoryRepository(
    private val storage: ScreenTimeHistoryStorage,
    private val today: () -> LocalDate = { LocalDate.now() },
) {
    private val lock = Any()

    fun snapshot(): Map<LocalDate, Int> = synchronized(lock) {
        ScreenTimeHistoryLogic.retain(storage.load(), today())
    }

    fun mergeLive(liveMinutes: Map<LocalDate, Int>): Map<LocalDate, Int> = synchronized(lock) {
        val merged = ScreenTimeHistoryLogic.merge(
            live = liveMinutes,
            cached = storage.load(),
            today = today(),
        )
        storage.save(merged)
        merged
    }
}
