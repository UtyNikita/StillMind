package com.stillmind.app.domain

import com.stillmind.app.data.prefs.TriggerLogStorage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.time.ZoneId
import java.util.UUID

class TriggerLogRepository(
    private val storage: TriggerLogStorage,
    private val clock: () -> Long = { System.currentTimeMillis() },
    private val zoneId: () -> ZoneId = { ZoneId.systemDefault() },
    private val idFactory: () -> String = { UUID.randomUUID().toString() },
) {
    private val lock = Any()
    private val _entries = MutableStateFlow(retained(storage.load()))
    val entries: StateFlow<List<TriggerLogEntry>> = _entries.asStateFlow()

    init {
        persist(_entries.value)
    }

    fun snapshot(): List<TriggerLogEntry> = synchronized(lock) { currentEntries() }

    fun log(
        trigger: RelapseTrigger,
        appPackage: String? = null,
        note: String? = null,
    ): TriggerLogEntry = synchronized(lock) {
        val entry = TriggerLogEntry(
            id = idFactory(),
            trigger = trigger,
            timestampMillis = clock(),
            appPackage = TriggerLogLogic.sanitizePackage(appPackage),
            note = TriggerLogLogic.sanitizeNote(note),
        )
        persist(retained(currentEntries() + entry))
        entry
    }

    fun undoLatest(): TriggerLogEntry? = synchronized(lock) {
        val current = currentEntries()
        val latest = current.maxWithOrNull(compareBy<TriggerLogEntry> { it.timestampMillis }.thenBy { it.id })
            ?: return null
        persist(current.filterNot { it.id == latest.id })
        latest
    }

    fun delete(id: String): Boolean = synchronized(lock) {
        val current = currentEntries()
        if (current.none { it.id == id }) return false
        persist(current.filterNot { it.id == id })
        true
    }

    fun clear() = synchronized(lock) {
        persist(emptyList())
    }

    fun entriesToday(): List<TriggerLogEntry> = synchronized(lock) {
        TriggerLogLogic.entriesForToday(currentEntries(), clock(), zoneId())
    }

    fun entriesLast7Days(): List<TriggerLogEntry> = synchronized(lock) {
        TriggerLogLogic.entriesForLast7Days(currentEntries(), clock(), zoneId())
    }

    fun analyticsToday(): TriggerAnalytics = synchronized(lock) {
        TriggerLogLogic.summarize(entriesTodayUnlocked(), zoneId())
    }

    fun analyticsLast7Days(): TriggerAnalytics = synchronized(lock) {
        TriggerLogLogic.summarize(entriesLast7DaysUnlocked(), zoneId())
    }

    private fun entriesTodayUnlocked(): List<TriggerLogEntry> =
        TriggerLogLogic.entriesForToday(currentEntries(), clock(), zoneId())

    private fun entriesLast7DaysUnlocked(): List<TriggerLogEntry> =
        TriggerLogLogic.entriesForLast7Days(currentEntries(), clock(), zoneId())

    private fun currentEntries(): List<TriggerLogEntry> {
        val retained = retained(storage.load())
        if (retained != _entries.value) persist(retained)
        return retained
    }

    private fun retained(entries: List<TriggerLogEntry>): List<TriggerLogEntry> =
        TriggerLogLogic.retain(entries, clock(), zoneId())

    private fun persist(entries: List<TriggerLogEntry>) {
        storage.save(entries)
        _entries.value = entries
    }
}
