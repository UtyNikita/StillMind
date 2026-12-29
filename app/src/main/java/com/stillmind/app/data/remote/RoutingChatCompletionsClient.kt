package com.stillmind.app.data.remote

import com.stillmind.app.data.prefs.SecureApiKeyStore
import com.stillmind.app.domain.AiSource
import com.stillmind.app.domain.AiSourceResolver

class RoutingChatCompletionsClient(
    private val apiKeyStore: SecureApiKeyStore,
    private val userKeyClient: ChatCompletionsClient,
    private val proxyClient: ChatCompletionsClient?,
    private val proxyUrl: String,
) : ChatCompletionsClient {
    fun source(): AiSource = AiSourceResolver.resolve(apiKeyStore.getApiKey(), proxyUrl)

    override suspend fun complete(
        systemPrompt: String,
        userPrompt: String,
        feature: String,
    ): AiCallResult = activeClient()?.complete(systemPrompt, userPrompt, feature) ?: AiCallResult.MissingKey

    override suspend fun completeChat(
        messages: List<ChatTurn>,
        temperature: Double,
        feature: String,
    ): AiCallResult = activeClient()?.completeChat(messages, temperature, feature) ?: AiCallResult.MissingKey

    override suspend fun validateKey(): AiCallResult {
        return when (source()) {
            AiSource.USER_KEY -> userKeyClient.validateKey()
            AiSource.STILLMIND_SERVER -> proxyClient?.validateKey() ?: AiCallResult.MissingKey
            AiSource.OFFLINE -> AiCallResult.MissingKey
        }
    }

    private fun activeClient(): ChatCompletionsClient? = when (source()) {
        AiSource.USER_KEY -> userKeyClient
        AiSource.STILLMIND_SERVER -> proxyClient
        AiSource.OFFLINE -> null
    }
}
