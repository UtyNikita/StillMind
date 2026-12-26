package com.stillmind.app.data.prefs

import com.stillmind.app.domain.ServiceReintroductionRule

interface ReintroductionProtocolStorage {
    fun load(): List<ServiceReintroductionRule>
    fun save(rules: List<ServiceReintroductionRule>)
}

class InMemoryReintroductionProtocolStorage(
    initial: List<ServiceReintroductionRule> = emptyList(),
) : ReintroductionProtocolStorage {
    @Volatile
    var stored: List<ServiceReintroductionRule> = initial
        private set

    override fun load(): List<ServiceReintroductionRule> = stored

    override fun save(rules: List<ServiceReintroductionRule>) {
        stored = rules
    }
}
