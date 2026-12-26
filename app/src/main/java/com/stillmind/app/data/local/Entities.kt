package com.stillmind.app.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "challenge")
data class ChallengeEntity(
    @PrimaryKey val id: Int = 1,
    val startEpochDay: Long,
    val rulesJson: String,
    val activitiesJson: String,
    val limitedAppsJson: String,
)

@Entity(tableName = "check_ins")
data class CheckInEntity(
    @PrimaryKey val epochDay: Long,
    val keptRules: Boolean,
    val note: String,
    val createdAt: Long,
)

@Entity(tableName = "captured_notifications")
data class CapturedNotificationEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val packageName: String,
    val appLabel: String,
    val title: String,
    val text: String,
    val postedAt: Long,
)

@Entity(tableName = "digest_queue")
data class DigestQueueEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val packageName: String,
    val appLabel: String,
    val title: String,
    val snippet: String,
    val postedAt: Long,
)

@Entity(tableName = "latest_digest")
data class LatestDigestEntity(
    @PrimaryKey val id: Int = 1,
    val summary: String,
    val generatedAt: Long,
    val itemCount: Int,
    val fromAi: Boolean,
    val itemsJson: String,
)
