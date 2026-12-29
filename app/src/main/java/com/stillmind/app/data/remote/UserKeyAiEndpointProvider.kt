package com.stillmind.app.data.remote

import com.stillmind.app.data.prefs.SecureApiKeyStore

class UserKeyAiEndpointProvider(
    private val apiKeyStore: SecureApiKeyStore,
) : AiEndpointProvider {
    override fun chatCompletionsUrl(): String = OpenAiEndpoints.CHAT_COMPLETIONS

    override fun modelsUrl(): String = OpenAiEndpoints.MODELS

    override fun apiKey(): String = apiKeyStore.getApiKey()

    override fun model(): String = SecureApiKeyStore.DEFAULT_MODEL
}
