package com.stillmind.app.domain

import com.stillmind.app.data.prefs.DailyBehaviorHistoryStorage
import java.time.LocalDate

class DailyBehaviorHistoryRepository(
    private val storage: DailyBehaviorHistoryStorage,
    private val today: () -> LocalDate = { LocalDate.now() },
) {
    private val lock = Any()

    fun snapshot(): List<DailyBehaviorPoint> = synchronized(lock) {
        DailyBehaviorHistoryLogic.retain(storage.load(), today())
    }

    fun recordPause(date: LocalDate, closed: Int, continued: Int) = synchronized(lock) {
        persist(
            DailyBehaviorHistoryLogic.upsert(
                points = storage.load(),
                incoming = DailyBehaviorPoint(
                    date = date,
                    pauseClosed = closed,
                    pauseContinued = continued,
                ),
                today = today(),
            ),
        )
    }

    fun recordAlternatives(date: LocalDate, completed: Int) = synchronized(lock) {
        persist(
            DailyBehaviorHistoryLogic.upsert(
                points = storage.load(),
                incoming = DailyBehaviorPoint(
                    date = date,
                    alternativesCompleted = completed,
                ),
                today = today(),
            ),
        )
    }

    fun last7Days(): WeeklyBehaviorTotals = synchronized(lock) {
        DailyBehaviorHistoryLogic.last7Days(snapshotUnlocked(), today())
    }

    private fun snapshotUnlocked(): List<DailyBehaviorPoint> =
        DailyBehaviorHistoryLogic.retain(storage.load(), today())

    private fun persist(points: List<DailyBehaviorPoint>) {
        storage.save(points)
    }
}
