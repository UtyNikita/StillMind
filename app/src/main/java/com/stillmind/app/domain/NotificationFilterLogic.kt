package com.stillmind.app.domain

object NotificationFilterLogic {
    fun shouldSilence(
        packageName: String,
        ownPackage: String,
        settings: FilterSettings,
        nowMinutes: Int,
    ): Boolean {
        if (!settings.enabled) return false
        if (packageName == ownPackage) return false
        if (packageName.isBlank()) return false
        if (packageName !in settings.noisyPackages) return false
        if (!settings.scheduleEnabled) return true
        return isWithinSchedule(settings.startMinutes, settings.endMinutes, nowMinutes)
    }

    fun isWithinSchedule(startMinutes: Int, endMinutes: Int, nowMinutes: Int): Boolean {
        val start = startMinutes.coerceIn(0, 24 * 60 - 1)
        val end = endMinutes.coerceIn(0, 24 * 60 - 1)
        val now = nowMinutes.coerceIn(0, 24 * 60 - 1)
        return if (start == end) {
            true
        } else if (start < end) {
            now in start until end
        } else {
            now >= start || now < end
        }
    }

    fun groupByApp(items: List<CapturedNotification>): List<NotificationGroup> {
        return items
            .groupBy { it.packageName }
            .map { (packageName, groupItems) ->
                val sorted = groupItems.sortedByDescending { it.postedAt }
                NotificationGroup(
                    packageName = packageName,
                    appLabel = sorted.first().appLabel.ifBlank { packageName },
                    items = sorted,
                )
            }
            .sortedWith(compareByDescending<NotificationGroup> { it.items.size }.thenBy { it.appLabel })
    }
}
