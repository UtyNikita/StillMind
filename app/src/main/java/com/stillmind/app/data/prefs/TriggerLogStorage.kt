package com.stillmind.app.data.prefs

import com.stillmind.app.domain.TriggerLogEntry

interface TriggerLogStorage {
    fun load(): List<TriggerLogEntry>
    fun save(entries: List<TriggerLogEntry>)
}

class InMemoryTriggerLogStorage(
    initial: List<TriggerLogEntry> = emptyList(),
) : TriggerLogStorage {
    @Volatile
    var stored: List<TriggerLogEntry> = initial
        private set

    override fun load(): List<TriggerLogEntry> = stored

    override fun save(entries: List<TriggerLogEntry>) {
        stored = entries
    }
}
