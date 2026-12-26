package com.stillmind.app.domain

import kotlinx.serialization.Serializable

@Serializable
data class DigestItem(
    val id: Long = 0,
    val packageName: String,
    val appLabel: String,
    val title: String,
    val snippet: String,
    val postedAt: Long,
)

data class DigestSettings(
    val enabled: Boolean = false,
    val hour: Int = DigestSchedule.DEFAULT_HOUR,
    val minute: Int = DigestSchedule.DEFAULT_MINUTE,
)

@Serializable
data class LatestDigest(
    val summary: String,
    val generatedAt: Long,
    val itemCount: Int,
    val fromAi: Boolean,
    val items: List<DigestItem>,
)

data class DigestCopy(
    val systemPrompt: String,
    val userPromptTemplate: String,
    val fallbackHeader: String,
    val fallbackLine: String,
    val fallbackEmpty: String,
)

data class CompiledDigest(
    val summary: String,
    val fromAi: Boolean,
    val itemCount: Int,
    val items: List<DigestItem>,
)

sealed class DigestRunResult {
    data object Empty : DigestRunResult()
    data class Delivered(val digest: LatestDigest) : DigestRunResult()
}
