package com.stillmind.app.data.remote

import com.stillmind.app.data.prefs.SecureApiKeyStore
import com.stillmind.app.domain.OpenAiResponseParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.TimeUnit

sealed class AiCallResult {
    data class Success(val text: String) : AiCallResult()
    data class Failure(val reason: String) : AiCallResult()
    data object MissingKey : AiCallResult()
}

class OpenAiClient(
    private val apiKeyStore: SecureApiKeyStore,
    private val httpClient: OkHttpClient = defaultClient(),
) {
    private val json = Json { ignoreUnknownKeys = true }

    suspend fun complete(systemPrompt: String, userPrompt: String): AiCallResult = withContext(Dispatchers.IO) {
        val apiKey = apiKeyStore.getApiKey()
        if (apiKey.isBlank()) return@withContext AiCallResult.MissingKey
        val payload = json.encodeToString(
            ChatCompletionRequest(
                model = SecureApiKeyStore.DEFAULT_MODEL,
                temperature = 0.4,
                messages = listOf(
                    ChatCompletionMessage(role = "system", content = systemPrompt),
                    ChatCompletionMessage(role = "user", content = userPrompt),
                ),
            ),
        )
        val request = Request.Builder()
            .url(CHAT_URL)
            .addHeader("Authorization", "Bearer $apiKey")
            .addHeader("Content-Type", "application/json")
            .post(payload.toRequestBody(JSON))
            .build()
        executeForContent(request)
    }

    suspend fun validateKey(): AiCallResult = withContext(Dispatchers.IO) {
        val apiKey = apiKeyStore.getApiKey()
        if (apiKey.isBlank()) return@withContext AiCallResult.MissingKey
        val request = Request.Builder()
            .url(MODELS_URL)
            .addHeader("Authorization", "Bearer $apiKey")
            .get()
            .build()
        runCatching {
            httpClient.newCall(request).execute().use { response ->
                if (response.isSuccessful) {
                    AiCallResult.Success("ok")
                } else {
                    val body = response.body?.string().orEmpty()
                    AiCallResult.Failure(OpenAiResponseParser.parseErrorMessage(body) ?: "http_${response.code}")
                }
            }
        }.getOrElse { AiCallResult.Failure(it.message ?: "network") }
    }

    private fun executeForContent(request: Request): AiCallResult {
        return runCatching {
            httpClient.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    return@use AiCallResult.Failure(
                        OpenAiResponseParser.parseErrorMessage(body) ?: "http_${response.code}",
                    )
                }
                OpenAiResponseParser.parseContent(body).fold(
                    onSuccess = { AiCallResult.Success(it) },
                    onFailure = { AiCallResult.Failure(it.message ?: "parse") },
                )
            }
        }.getOrElse { AiCallResult.Failure(it.message ?: "network") }
    }

    companion object {
        private const val CHAT_URL = "https://api.openai.com/v1/chat/completions"
        private const val MODELS_URL = "https://api.openai.com/v1/models"
        private val JSON = "application/json; charset=utf-8".toMediaType()

        fun defaultClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(40, TimeUnit.SECONDS)
            .writeTimeout(20, TimeUnit.SECONDS)
            .build()
    }
}

@Serializable
private data class ChatCompletionRequest(
    val model: String,
    val temperature: Double,
    val messages: List<ChatCompletionMessage>,
)

@Serializable
private data class ChatCompletionMessage(
    val role: String,
    val content: String,
)
