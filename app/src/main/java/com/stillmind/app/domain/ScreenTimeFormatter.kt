package com.stillmind.app.domain

object ScreenTimeFormatter {
    fun hoursAndMinutes(totalMs: Long): Pair<Int, Int> {
        val totalMinutes = (totalMs / 60_000L).toInt().coerceAtLeast(0)
        return hoursAndMinutesFromMinutes(totalMinutes)
    }

    fun hoursAndMinutesFromMinutes(totalMinutes: Int): Pair<Int, Int> {
        val minutes = totalMinutes.coerceAtLeast(0)
        return minutes / 60 to minutes % 60
    }
}
