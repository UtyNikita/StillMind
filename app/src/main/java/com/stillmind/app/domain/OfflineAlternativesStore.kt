package com.stillmind.app.domain

import com.stillmind.app.data.prefs.OfflineAlternativesStorage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.time.LocalDate
import java.util.UUID
import kotlin.random.Random

class OfflineAlternativesStore(
    private val storage: OfflineAlternativesStorage,
    private val today: () -> String = { LocalDate.now().toString() },
    private val random: Random = Random.Default,
    private val idFactory: () -> String = { "custom_${UUID.randomUUID()}" },
    private val onDailyCompleted: ((date: String, completed: Int) -> Unit)? = null,
) {
    private val lock = Any()
    private val _state = MutableStateFlow(storage.load())
    val state: StateFlow<OfflineAlternativesState> = _state.asStateFlow()

    init {
        _state.value = currentState()
    }

    fun snapshot(): OfflineAlternativesState = synchronized(lock) { currentState() }

    fun alternatives(): List<OfflineAlternative> = OfflineAlternativesLogic.assemble(snapshot())

    fun visibleAlternatives(): List<OfflineAlternative> = OfflineAlternativesLogic.visible(snapshot())

    fun pick(durationFilter: DurationBucket? = null): OfflineAlternative? = synchronized(lock) {
        val state = currentState()
        val picked = OfflineAlternativesLogic.pick(
            candidates = OfflineAlternativesLogic.candidates(state, durationFilter),
            lastShownId = state.lastShownId,
            random = random,
        ) ?: return null
        persist(state.copy(lastShownId = picked.id, completionsDate = today()))
        picked
    }

    fun markDone(id: String): Boolean = synchronized(lock) {
        val before = currentState()
        val after = OfflineAlternativesLogic.markDone(before, id, today())
        persist(after)
        if (after.completionsDate.isNotBlank()) {
            onDailyCompleted?.invoke(after.completionsDate, after.todayCompleted)
        }
        after.totalCompleted > before.totalCompleted
    }

    fun addCustom(
        title: String,
        durationBucket: DurationBucket,
        category: AlternativeCategory,
    ): OfflineAlternative? = synchronized(lock) {
        val state = currentState()
        val id = idFactory()
        val next = OfflineAlternativesLogic.addCustom(state, id, title, durationBucket, category)
        if (next == state) return null
        persist(next)
        OfflineAlternativesLogic.assemble(next).first { it.id == id }
    }

    fun updateCustom(
        id: String,
        title: String,
        durationBucket: DurationBucket,
        category: AlternativeCategory,
    ): Boolean = synchronized(lock) {
        val state = currentState()
        val next = OfflineAlternativesLogic.updateCustom(state, id, title, durationBucket, category)
        if (next == state) return false
        persist(next)
        true
    }

    fun deleteCustom(id: String): Boolean = synchronized(lock) {
        val state = currentState()
        val next = OfflineAlternativesLogic.deleteCustom(state, id)
        if (next == state) return false
        persist(next)
        true
    }

    fun setHidden(presetId: String, hidden: Boolean): Boolean = synchronized(lock) {
        val state = currentState()
        val next = OfflineAlternativesLogic.setHidden(state, presetId, hidden)
        if (next == state) return false
        persist(next)
        true
    }

    private fun currentState(): OfflineAlternativesState {
        val loaded = storage.load()
        val rolled = OfflineAlternativesLogic.rolloverIfNeeded(loaded, today())
        if (rolled != loaded && loaded.completionsDate.isNotBlank()) {
            onDailyCompleted?.invoke(loaded.completionsDate, loaded.todayCompleted)
        }
        if (rolled != loaded) persist(rolled)
        if (rolled.completionsDate.isNotBlank()) {
            onDailyCompleted?.invoke(rolled.completionsDate, rolled.todayCompleted)
        }
        return rolled
    }

    private fun persist(state: OfflineAlternativesState) {
        storage.save(state)
        _state.value = state
    }
}
