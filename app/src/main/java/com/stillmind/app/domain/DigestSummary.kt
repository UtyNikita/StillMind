package com.stillmind.app.domain

object DigestSummary {
    fun groups(items: List<DigestItem>): List<NotificationGroup> {
        val captured = items.map { item ->
            CapturedNotification(
                id = item.id,
                packageName = item.packageName,
                appLabel = item.appLabel,
                title = item.title,
                text = item.snippet,
                postedAt = item.postedAt,
            )
        }
        return NotificationFilterLogic.groupByApp(captured)
    }

    fun localText(
        header: String,
        lineTemplate: String,
        emptyText: String,
        items: List<DigestItem>,
    ): String = AiFallback.digestText(
        header = header,
        lineTemplate = lineTemplate,
        emptyText = emptyText,
        groups = groups(items),
    )
}
