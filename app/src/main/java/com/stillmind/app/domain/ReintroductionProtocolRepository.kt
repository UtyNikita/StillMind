package com.stillmind.app.domain

import com.stillmind.app.data.prefs.ReintroductionProtocolStorage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.UUID

class ReintroductionProtocolRepository(
    private val storage: ReintroductionProtocolStorage,
    private val clock: () -> Long = { System.currentTimeMillis() },
    private val idFactory: () -> String = { UUID.randomUUID().toString() },
) {
    private val lock = Any()
    private val _rules = MutableStateFlow(storage.load())
    val rules: StateFlow<List<ServiceReintroductionRule>> = _rules.asStateFlow()

    fun snapshot(): List<ServiceReintroductionRule> = synchronized(lock) { currentRules() }

    fun counts(): ReintroductionDecisionCounts = ReintroductionProtocolLogic.counts(snapshot())

    fun add(
        serviceName: String,
        valueServed: String = "",
        isBestWay: Boolean = true,
        usageRule: String = "",
        decision: ReintroductionDecision = ReintroductionDecision.UNDECIDED,
    ): ServiceReintroductionRule? = synchronized(lock) {
        val current = currentRules()
        val id = idFactory()
        val next = ReintroductionProtocolLogic.add(
            rules = current,
            id = id,
            serviceName = serviceName,
            valueServed = valueServed,
            isBestWay = isBestWay,
            usageRule = usageRule,
            decision = decision,
            updatedAtMillis = clock(),
        )
        if (next == current) return null
        persist(next)
        next.first { it.id == id }
    }

    fun quickAdd(serviceName: String): ServiceReintroductionRule? =
        add(serviceName = serviceName, decision = ReintroductionDecision.UNDECIDED)

    fun update(
        id: String,
        serviceName: String,
        valueServed: String,
        isBestWay: Boolean,
        usageRule: String,
        decision: ReintroductionDecision,
    ): Boolean = synchronized(lock) {
        val current = currentRules()
        val next = ReintroductionProtocolLogic.update(
            rules = current,
            id = id,
            serviceName = serviceName,
            valueServed = valueServed,
            isBestWay = isBestWay,
            usageRule = usageRule,
            decision = decision,
            updatedAtMillis = clock(),
        )
        if (next == current) return false
        persist(next)
        true
    }

    fun delete(id: String): Boolean = synchronized(lock) {
        val current = currentRules()
        val next = ReintroductionProtocolLogic.delete(current, id)
        if (next == current) return false
        persist(next)
        true
    }

    private fun currentRules(): List<ServiceReintroductionRule> {
        val loaded = storage.load()
        if (loaded != _rules.value) persist(loaded)
        return loaded
    }

    private fun persist(rules: List<ServiceReintroductionRule>) {
        storage.save(rules)
        _rules.value = rules
    }
}
