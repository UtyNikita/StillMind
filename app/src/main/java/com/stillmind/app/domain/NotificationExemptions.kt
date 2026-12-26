package com.stillmind.app.domain

object NotificationExemptions {
    const val FLAG_ONGOING_EVENT = 0x00000002
    const val FLAG_FOREGROUND_SERVICE = 0x00000040
    const val CATEGORY_CALL = "call"
    const val CATEGORY_ALARM = "alarm"

    fun isExempt(
        flags: Int,
        category: String?,
    ): Boolean {
        if (flags and FLAG_ONGOING_EVENT != 0) return true
        if (flags and FLAG_FOREGROUND_SERVICE != 0) return true
        val normalized = category?.trim()?.lowercase().orEmpty()
        return normalized == CATEGORY_CALL || normalized == CATEGORY_ALARM
    }
}
