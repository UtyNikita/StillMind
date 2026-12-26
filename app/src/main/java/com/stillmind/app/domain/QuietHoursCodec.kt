package com.stillmind.app.domain

import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

object QuietHoursCodec {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun encode(windows: List<QuietHoursWindow>): String = json.encodeToString(windows)

    fun decode(raw: String?): List<QuietHoursWindow> {
        if (raw == null) return QuietHoursLogic.defaultWindows()
        return runCatching {
            json.decodeFromString<List<QuietHoursWindow>>(raw).map(QuietHoursLogic::sanitizeWindow)
        }.getOrElse { QuietHoursLogic.defaultWindows() }
    }
}
