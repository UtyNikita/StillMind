package com.stillmind.app.data.prefs

import com.stillmind.app.domain.DailyBehaviorPoint

interface DailyBehaviorHistoryStorage {
    fun load(): List<DailyBehaviorPoint>
    fun save(points: List<DailyBehaviorPoint>)
}

class InMemoryDailyBehaviorHistoryStorage(
    initial: List<DailyBehaviorPoint> = emptyList(),
) : DailyBehaviorHistoryStorage {
    @Volatile
    var stored: List<DailyBehaviorPoint> = initial
        private set

    override fun load(): List<DailyBehaviorPoint> = stored

    override fun save(points: List<DailyBehaviorPoint>) {
        stored = points
    }
}
