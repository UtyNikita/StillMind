package com.stillmind.app.domain

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

object OpenAiResponseParser {
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    fun parseContent(raw: String): Result<String> {
        return runCatching {
            val parsed = json.decodeFromString(ChatCompletionResponse.serializer(), raw)
            val content = parsed.choices.firstOrNull()?.message?.content?.trim().orEmpty()
            if (content.isBlank()) {
                error("empty_content")
            }
            content
        }
    }

    fun parseErrorMessage(raw: String): String? {
        return runCatching {
            json.decodeFromString(OpenAiErrorEnvelope.serializer(), raw).error?.message
        }.getOrNull()
    }
}

@Serializable
internal data class ChatCompletionResponse(
    val choices: List<ChatChoice> = emptyList(),
)

@Serializable
internal data class ChatChoice(
    val message: ChatMessage? = null,
)

@Serializable
internal data class ChatMessage(
    val role: String? = null,
    val content: String? = null,
)

@Serializable
internal data class OpenAiErrorEnvelope(
    val error: OpenAiErrorBody? = null,
)

@Serializable
internal data class OpenAiErrorBody(
    val message: String? = null,
    val type: String? = null,
    @SerialName("code") val code: String? = null,
)
