package com.stillmind.app.data.remote

import com.stillmind.app.data.prefs.SecureDeviceStore
import com.stillmind.app.domain.AiErrorCodes
import com.stillmind.app.domain.OpenAiResponseParser
import com.stillmind.app.domain.StillMindQuota
import com.stillmind.app.domain.StillMindQuotaParser
import okhttp3.Headers
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

class StillMindProxyClient(
    private val baseUrl: String,
    private val deviceStore: SecureDeviceStore,
    private val appClientId: String = "",
    private val httpClient: OkHttpClient = OpenAiClient.defaultClient(),
    private val onQuota: (StillMindQuota) -> Unit = {},
) : ChatCompletionsClient {
    private val json = Json { ignoreUnknownKeys = true }
    private val registerMutex = Mutex()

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
        if (baseUrl.isBlank()) return@withContext AiCallResult.MissingKey
        val token = ensureToken() ?: return@withContext AiCallResult.Failure(
            reason = "register_failed",
            code = AiErrorCodes.SERVER_UNREACHABLE,
        )
        val first = postChat(token, messages, feature)
        if (first is AiCallResult.Failure && first.code == AiErrorCodes.INVALID_TOKEN) {
            deviceStore.clearDeviceToken()
            val refreshed = ensureToken() ?: return@withContext first
            return@withContext postChat(refreshed, messages, feature)
        }
        first
    }

    suspend fun fetchQuota(): StillMindQuota? = withContext(Dispatchers.IO) {
        if (baseUrl.isBlank()) return@withContext null
        val token = ensureToken() ?: return@withContext null
        val first = getQuota(token)
        if (first == QuotaFetch.InvalidToken) {
            deviceStore.clearDeviceToken()
            val refreshed = ensureToken() ?: return@withContext null
            return@withContext (getQuota(refreshed) as? QuotaFetch.Ok)?.quota
        }
        (first as? QuotaFetch.Ok)?.quota
    }

    override suspend fun validateKey(): AiCallResult = withContext(Dispatchers.IO) {
        if (baseUrl.isBlank()) return@withContext AiCallResult.MissingKey
        val request = Request.Builder()
            .url(join(baseUrl, "/health"))
            .get()
            .build()
        runCatching {
            httpClient.newCall(request).execute().use { response ->
                if (response.isSuccessful) {
                    AiCallResult.Success("ok")
                } else {
                    AiCallResult.Failure("http_${response.code}", AiErrorCodes.SERVER_UNREACHABLE)
                }
            }
        }.getOrElse {
            AiCallResult.Failure(it.message ?: "network", AiErrorCodes.SERVER_UNREACHABLE)
        }
    }

    private suspend fun ensureToken(): String? = registerMutex.withLock {
        val existing = deviceStore.deviceToken()
        if (existing.isNotBlank()) return existing
        val payload = json.encodeToString(RegisterRequest(install_id = deviceStore.installId()))
        val builder = Request.Builder()
            .url(join(baseUrl, "/v1/register"))
            .addHeader("Content-Type", "application/json")
            .post(payload.toRequestBody(JSON))
        addClientId(builder)
        return runCatching {
            httpClient.newCall(builder.build()).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) return@use null
                val token = json.decodeFromString(RegisterResponse.serializer(), body).device_token.trim()
                if (token.isBlank()) return@use null
                deviceStore.setDeviceToken(token)
                token
            }
        }.getOrNull()
    }

    private fun postChat(
        token: String,
        messages: List<ChatTurn>,
        feature: String,
    ): AiCallResult {
        val payload = json.encodeToString(
            ProxyChatRequest(
                feature = feature.ifBlank { "general" },
                messages = messages.map { ProxyChatMessage(role = it.role, content = it.content) },
            ),
        )
        val builder = Request.Builder()
            .url(join(baseUrl, "/v1/chat"))
            .addHeader("Authorization", "Bearer $token")
            .addHeader("Content-Type", "application/json")
            .post(payload.toRequestBody(JSON))
        addClientId(builder)
        return runCatching {
            httpClient.newCall(builder.build()).execute().use { response ->
                val body = response.body?.string().orEmpty()
                rememberQuota(response.headers)
                if (!response.isSuccessful) {
                    val code = parseErrorCode(body) ?: "http_${response.code}"
                    return@use AiCallResult.Failure(
                        reason = OpenAiResponseParser.parseErrorMessage(body) ?: code,
                        code = code,
                    )
                }
                OpenAiResponseParser.parseContent(body).fold(
                    onSuccess = { AiCallResult.Success(it) },
                    onFailure = { AiCallResult.Failure(it.message ?: "parse") },
                )
            }
        }.getOrElse {
            AiCallResult.Failure(it.message ?: "network", AiErrorCodes.SERVER_UNREACHABLE)
        }
    }

    private fun addClientId(builder: Request.Builder) {
        if (appClientId.isNotBlank()) {
            builder.addHeader("X-StillMind-Client-Id", appClientId)
        }
    }

    private fun parseErrorCode(raw: String): String? {
        return runCatching {
            json.decodeFromString(ProxyErrorEnvelope.serializer(), raw).error?.code
        }.getOrNull()
    }

    private fun getQuota(token: String): QuotaFetch {
        val builder = Request.Builder()
            .url(join(baseUrl, "/v1/quota"))
            .addHeader("Authorization", "Bearer $token")
            .get()
        addClientId(builder)
        return runCatching {
            httpClient.newCall(builder.build()).execute().use { response ->
                val body = response.body?.string().orEmpty()
                rememberQuota(response.headers, body)
                when {
                    response.code == 401 && parseErrorCode(body) == AiErrorCodes.INVALID_TOKEN ->
                        QuotaFetch.InvalidToken
                    !response.isSuccessful -> QuotaFetch.Failed
                    else -> {
                        val quota = StillMindQuotaParser.fromJson(body)
                            ?: StillMindQuotaParser.fromHeaders(headerMap(response.headers))
                        if (quota != null) QuotaFetch.Ok(quota) else QuotaFetch.Failed
                    }
                }
            }
        }.getOrDefault(QuotaFetch.Failed)
    }

    private fun rememberQuota(headers: Headers, body: String = "") {
        val quota = StillMindQuotaParser.fromHeaders(headerMap(headers))
            ?: StillMindQuotaParser.fromJson(body)
            ?: return
        onQuota(quota)
    }

    private fun headerMap(headers: Headers): Map<String, String> =
        headers.names().associateWith { name -> headers[name].orEmpty() }

    private sealed class QuotaFetch {
        data class Ok(val quota: StillMindQuota) : QuotaFetch()
        data object InvalidToken : QuotaFetch()
        data object Failed : QuotaFetch()
    }

    companion object {
        private val JSON = "application/json; charset=utf-8".toMediaType()

        fun join(baseUrl: String, path: String): String =
            baseUrl.trim().trimEnd('/') + path
    }
}

@Serializable
private data class RegisterRequest(
    val install_id: String,
)

@Serializable
private data class RegisterResponse(
    val device_token: String = "",
)

@Serializable
private data class ProxyChatRequest(
    val feature: String,
    val messages: List<ProxyChatMessage>,
)

@Serializable
private data class ProxyChatMessage(
    val role: String,
    val content: String,
)

@Serializable
private data class ProxyErrorEnvelope(
    val error: ProxyErrorBody? = null,
)

@Serializable
private data class ProxyErrorBody(
    val code: String? = null,
    val message: String? = null,
)
