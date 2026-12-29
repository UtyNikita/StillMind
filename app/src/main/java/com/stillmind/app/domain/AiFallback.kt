package com.stillmind.app.domain

object AiFallback {
    fun hasUsableKey(apiKey: String?): Boolean = !apiKey.isNullOrBlank()

    fun shouldUseDemo(apiKey: String?): Boolean = !hasUsableKey(apiKey)

    fun shouldUseDemo(apiKey: String?, proxyUrl: String?): Boolean =
        !AiSourceResolver.hasRemoteAi(apiKey, proxyUrl)

    fun pauseText(template: String, templateWithActivity: String, activities: List<String>): String {
        val first = activities.firstOrNull { it.isNotBlank() }
        return if (first.isNullOrBlank()) template else templateWithActivity.format(first)
    }

    fun digestText(
        header: String,
        lineTemplate: String,
        emptyText: String,
        groups: List<NotificationGroup>,
    ): String {
        if (groups.isEmpty()) return emptyText
        val lines = groups.joinToString(separator = "\n") { group ->
            lineTemplate.format(group.appLabel, group.items.size)
        }
        return "$header\n$lines"
    }
}
