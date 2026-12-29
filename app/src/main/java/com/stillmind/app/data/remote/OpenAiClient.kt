package com.stillmind.app.data.remote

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
    data class Failure(val reason: String, val code: String? = null) : AiCallResult()
    data object MissingKey : AiCallResult()
}

class OpenAiClient(
    private val endpointProvider: AiEndpointProvider,
    private val httpClient: OkHttpClient = defaultClient(),
) : ChatCompletionsClient {
    private val json = Json { ignoreUnknownKeys = true }

    override suspend fun complete(
        systemPrompt: String,
        userPrompt: String,
        feature: String,
    ): AiCallResult {
        return completeChat(
            messages = listOf(
                ChatTurn(role = "system", content = systemPrompt),
                ChatTurn(role = "user", content = userPrompt),
            ),
            feature = feature,
        )
    }

    override suspend fun completeChat(
        messages: List<ChatTurn>,
        temperature: Double,
        feature: String,
    ): AiCallResult = withContext(Dispatchers.IO) {
        if (!endpointProvider.hasCredentials()) return@withContext AiCallResult.MissingKey
        val payload = json.encodeToString(
            ChatCompletionRequest(
                model = endpointProvider.model(),
                temperature = temperature,
                messages = messages.map { ChatCompletionMessage(role = it.role, content = it.content) },
            ),
        )
        val request = Request.Builder()
            .url(endpointProvider.chatCompletionsUrl())
            .addHeader("Authorization", "Bearer ${endpointProvider.apiKey()}")
            .addHeader("Content-Type", "application/json")
            .post(payload.toRequestBody(JSON))
            .build()
        executeForContent(request)
    }

    override suspend fun validateKey(): AiCallResult = withContext(Dispatchers.IO) {
        if (!endpointProvider.hasCredentials()) return@withContext AiCallResult.MissingKey
        val request = Request.Builder()
            .url(endpointProvider.modelsUrl())
            .addHeader("Authorization", "Bearer ${endpointProvider.apiKey()}")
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
