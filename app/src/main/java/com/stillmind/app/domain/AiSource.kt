package com.stillmind.app.domain

enum class AiSource {
    USER_KEY,
    STILLMIND_SERVER,
    OFFLINE,
}

object AiSourceResolver {
    fun resolve(apiKey: String?, proxyUrl: String?): AiSource {
        if (AiFallback.hasUsableKey(apiKey)) return AiSource.USER_KEY
        if (!proxyUrl.isNullOrBlank()) return AiSource.STILLMIND_SERVER
        return AiSource.OFFLINE
    }

    fun hasRemoteAi(apiKey: String?, proxyUrl: String?): Boolean =
        resolve(apiKey, proxyUrl) != AiSource.OFFLINE
}
