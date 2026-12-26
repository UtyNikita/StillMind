package com.stillmind.app.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        ChallengeEntity::class,
        CheckInEntity::class,
        CapturedNotificationEntity::class,
        DigestQueueEntity::class,
        LatestDigestEntity::class,
    ],
    version = 2,
    exportSchema = false,
)
abstract class StillMindDatabase : RoomDatabase() {
    abstract fun challengeDao(): ChallengeDao
    abstract fun checkInDao(): CheckInDao
    abstract fun capturedNotificationDao(): CapturedNotificationDao
    abstract fun digestQueueDao(): DigestQueueDao
    abstract fun latestDigestDao(): LatestDigestDao

    companion object {
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS digest_queue (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        packageName TEXT NOT NULL,
                        appLabel TEXT NOT NULL,
                        title TEXT NOT NULL,
                        snippet TEXT NOT NULL,
                        postedAt INTEGER NOT NULL
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS latest_digest (
                        id INTEGER NOT NULL,
                        summary TEXT NOT NULL,
                        generatedAt INTEGER NOT NULL,
                        itemCount INTEGER NOT NULL,
                        fromAi INTEGER NOT NULL,
                        itemsJson TEXT NOT NULL,
                        PRIMARY KEY(id)
                    )
                    """.trimIndent(),
                )
            }
        }

        fun create(context: Context): StillMindDatabase {
            return Room.databaseBuilder(
                context.applicationContext,
                StillMindDatabase::class.java,
                "stillmind.db",
            ).addMigrations(MIGRATION_1_2).build()
        }
    }
}
