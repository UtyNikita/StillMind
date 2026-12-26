package com.stillmind.app.domain

import java.time.LocalDateTime

object NotificationSilenceLogic {
    fun shouldSilence(
        packageName: String,
        ownPackage: String,
        filter: FilterSettings,
        quietHours: QuietHoursSettings,
        now: LocalDateTime,
        exempt: Boolean,
    ): Boolean {
        if (packageName.isBlank() || packageName == ownPackage) return false
        val nowMinutes = now.hour * 60 + now.minute
        if (NotificationFilterLogic.shouldSilence(packageName, ownPackage, filter, nowMinutes)) {
            return true
        }
        return QuietHoursLogic.shouldSilenceNotification(
            packageName = packageName,
            ownPackage = ownPackage,
            settings = quietHours,
            noisyPackages = filter.noisyPackages,
            now = now,
            exempt = exempt,
        )
    }
}
