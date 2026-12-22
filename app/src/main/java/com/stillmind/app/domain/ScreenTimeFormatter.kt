package com.stillmind.app.domain

object ScreenTimeFormatter {
    fun hoursAndMinutes(totalMs: Long): Pair<Int, Int> {
        val totalMinutes = (totalMs / 60_000L).toInt().coerceAtLeast(0)
        return totalMinutes / 60 to totalMinutes % 60
    }
}
