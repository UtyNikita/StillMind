package com.stillmind.app.data.repository

import com.stillmind.app.data.local.CapturedNotificationDao
import com.stillmind.app.data.local.CapturedNotificationEntity
import com.stillmind.app.data.local.ChallengeDao
import com.stillmind.app.data.local.ChallengeEntity
import com.stillmind.app.data.local.CheckInDao
import com.stillmind.app.data.local.CheckInEntity
import com.stillmind.app.domain.CapturedNotification
import com.stillmind.app.domain.ChallengeConfig
import com.stillmind.app.domain.DailyCheckIn
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.time.LocalDate

class StillMindRepository(
    private val challengeDao: ChallengeDao,
    private val checkInDao: CheckInDao,
    private val notificationDao: CapturedNotificationDao,
) {
    private val json = Json { ignoreUnknownKeys = true }

    val challenge: Flow<ChallengeConfig?> = challengeDao.observe().map { it?.toDomain() }
    val checkIns: Flow<List<DailyCheckIn>> = checkInDao.observeAll().map { list -> list.map { it.toDomain() } }
    val capturedNotifications: Flow<List<CapturedNotification>> =
        notificationDao.observeAll().map { list -> list.map { it.toDomain() } }

    val challengeAndCheckIns: Flow<Pair<ChallengeConfig?, List<DailyCheckIn>>> =
        combine(challenge, checkIns) { config, items -> config to items }

    suspend fun saveChallenge(config: ChallengeConfig) {
        challengeDao.upsert(
            ChallengeEntity(
                startEpochDay = config.startDate.toEpochDay(),
                rulesJson = json.encodeToString(config.rules),
                activitiesJson = json.encodeToString(config.offlineActivities),
                limitedAppsJson = json.encodeToString(config.limitedApps),
            ),
        )
    }

    suspend fun saveCheckIn(checkIn: DailyCheckIn) {
        checkInDao.upsert(
            CheckInEntity(
                epochDay = checkIn.date.toEpochDay(),
                keptRules = checkIn.keptRules,
                note = checkIn.note.trim(),
                createdAt = System.currentTimeMillis(),
            ),
        )
    }

    suspend fun insertCaptured(notification: CapturedNotification) {
        notificationDao.insert(
            CapturedNotificationEntity(
                packageName = notification.packageName,
                appLabel = notification.appLabel,
                title = notification.title,
                text = notification.text,
                postedAt = notification.postedAt,
            ),
        )
    }

    suspend fun capturedNow(): List<CapturedNotification> = notificationDao.getAll().map { it.toDomain() }

    suspend fun clearCaptured() {
        notificationDao.clear()
    }

    suspend fun todayCheckIn(today: LocalDate): DailyCheckIn? =
        checkInDao.get(today.toEpochDay())?.toDomain()

    private fun ChallengeEntity.toDomain(): ChallengeConfig = ChallengeConfig(
        startDate = LocalDate.ofEpochDay(startEpochDay),
        rules = decodeList(rulesJson),
        offlineActivities = decodeList(activitiesJson),
        limitedApps = decodeList(limitedAppsJson),
    )

    private fun CheckInEntity.toDomain(): DailyCheckIn = DailyCheckIn(
        date = LocalDate.ofEpochDay(epochDay),
        keptRules = keptRules,
        note = note,
    )

    private fun CapturedNotificationEntity.toDomain(): CapturedNotification = CapturedNotification(
        id = id,
        packageName = packageName,
        appLabel = appLabel,
        title = title,
        text = text,
        postedAt = postedAt,
    )

    private fun decodeList(raw: String): List<String> {
        return runCatching { json.decodeFromString<List<String>>(raw) }.getOrDefault(emptyList())
    }
}
