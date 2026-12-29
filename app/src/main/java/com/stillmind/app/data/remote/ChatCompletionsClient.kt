package com.stillmind.app.data.remote

data class ChatTurn(
    val role: String,
    val content: String,
)

interface ChatCompletionsClient {
    suspend fun complete(
        systemPrompt: String,
        userPrompt: String,
        feature: String = "general",
    ): AiCallResult

    suspend fun completeChat(
        messages: List<ChatTurn>,
        temperature: Double = 0.4,
        feature: String = "general",
    ): AiCallResult

    suspend fun validateKey(): AiCallResult
}

interface AiEndpointProvider {
    fun chatCompletionsUrl(): String

    fun modelsUrl(): String

    fun apiKey(): String

    fun model(): String

    fun hasCredentials(): Boolean = apiKey().isNotBlank()
}
