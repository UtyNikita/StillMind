package com.stillmind.app.data.prefs

import android.content.Context
import com.stillmind.app.domain.ReintroductionDecision
import com.stillmind.app.domain.ReintroductionProtocolLogic
import com.stillmind.app.domain.ServiceReintroductionRule
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

class PrefsReintroductionProtocolStorage(context: Context) : ReintroductionProtocolStorage {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val json = Json { ignoreUnknownKeys = true }

    override fun load(): List<ServiceReintroductionRule> {
        val raw = prefs.getString(KEY_RULES, "").orEmpty()
        if (raw.isBlank()) return emptyList()
        val decoded = runCatching { json.decodeFromString<List<ReintroductionRuleDto>>(raw) }.getOrDefault(emptyList())
        return decoded.mapNotNull { dto ->
            val decision = runCatching { ReintroductionDecision.valueOf(dto.decision) }.getOrNull()
                ?: return@mapNotNull null
            val name = ReintroductionProtocolLogic.normalizeServiceName(dto.serviceName)
            if (dto.id.isBlank() || name.isEmpty() || dto.updatedAtMillis <= 0L) return@mapNotNull null
            ServiceReintroductionRule(
                id = dto.id,
                serviceName = name,
                valueServed = ReintroductionProtocolLogic.normalizeValue(dto.valueServed),
                isBestWay = dto.isBestWay,
                usageRule = ReintroductionProtocolLogic.normalizeUsageRule(dto.usageRule),
                decision = decision,
                updatedAtMillis = dto.updatedAtMillis,
            )
        }
    }

    override fun save(rules: List<ServiceReintroductionRule>) {
        val payload = rules.map {
            ReintroductionRuleDto(
                id = it.id,
                serviceName = it.serviceName,
                valueServed = it.valueServed,
                isBestWay = it.isBestWay,
                usageRule = it.usageRule,
                decision = it.decision.name,
                updatedAtMillis = it.updatedAtMillis,
            )
        }
        prefs.edit()
            .putString(KEY_RULES, json.encodeToString(payload))
            .commit()
    }

    companion object {
        const val PREFS_NAME = "stillmind_reintroduction_protocol"
        private const val KEY_RULES = "rules"
    }
}

@Serializable
private data class ReintroductionRuleDto(
    val id: String,
    val serviceName: String,
    val valueServed: String = "",
    val isBestWay: Boolean = true,
    val usageRule: String = "",
    val decision: String,
    val updatedAtMillis: Long,
)
