package com.stillmind.app.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        ChallengeEntity::class,
        CheckInEntity::class,
        CapturedNotificationEntity::class,
    ],
    version = 1,
    exportSchema = false,
)
abstract class StillMindDatabase : RoomDatabase() {
    abstract fun challengeDao(): ChallengeDao
    abstract fun checkInDao(): CheckInDao
    abstract fun capturedNotificationDao(): CapturedNotificationDao

    companion object {
        fun create(context: Context): StillMindDatabase {
            return Room.databaseBuilder(
                context.applicationContext,
                StillMindDatabase::class.java,
                "stillmind.db",
            ).build()
        }
    }
}
