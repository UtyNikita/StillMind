package com.stillmind.app.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface ChallengeDao {
    @Query("SELECT * FROM challenge WHERE id = 1")
    fun observe(): Flow<ChallengeEntity?>

    @Query("SELECT * FROM challenge WHERE id = 1")
    suspend fun get(): ChallengeEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: ChallengeEntity)

    @Query("DELETE FROM challenge")
    suspend fun clear()
}

@Dao
interface CheckInDao {
    @Query("SELECT * FROM check_ins ORDER BY epochDay ASC")
    fun observeAll(): Flow<List<CheckInEntity>>

    @Query("SELECT * FROM check_ins ORDER BY epochDay ASC")
    suspend fun getAll(): List<CheckInEntity>

    @Query("SELECT * FROM check_ins WHERE epochDay = :epochDay LIMIT 1")
    suspend fun get(epochDay: Long): CheckInEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: CheckInEntity)

    @Query("DELETE FROM check_ins")
    suspend fun clear()
}

@Dao
interface CapturedNotificationDao {
    @Query("SELECT * FROM captured_notifications ORDER BY postedAt DESC")
    fun observeAll(): Flow<List<CapturedNotificationEntity>>

    @Query("SELECT * FROM captured_notifications ORDER BY postedAt DESC")
    suspend fun getAll(): List<CapturedNotificationEntity>

    @Insert
    suspend fun insert(entity: CapturedNotificationEntity)

    @Query("DELETE FROM captured_notifications")
    suspend fun clear()
}

@Dao
interface DigestQueueDao {
    @Query("SELECT * FROM digest_queue ORDER BY postedAt ASC, id ASC")
    fun observeAll(): Flow<List<DigestQueueEntity>>

    @Query("SELECT * FROM digest_queue ORDER BY postedAt ASC, id ASC")
    suspend fun getAll(): List<DigestQueueEntity>

    @Query("SELECT COUNT(*) FROM digest_queue")
    fun observeCount(): Flow<Int>

    @Insert
    suspend fun insert(entity: DigestQueueEntity)

    @Query(
        """
        DELETE FROM digest_queue WHERE id NOT IN (
            SELECT id FROM digest_queue ORDER BY postedAt DESC, id DESC LIMIT :maxItems
        )
        """,
    )
    suspend fun trimToNewest(maxItems: Int)

    @Query("DELETE FROM digest_queue")
    suspend fun clear()
}

@Dao
interface LatestDigestDao {
    @Query("SELECT * FROM latest_digest WHERE id = 1")
    fun observe(): Flow<LatestDigestEntity?>

    @Query("SELECT * FROM latest_digest WHERE id = 1")
    suspend fun get(): LatestDigestEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: LatestDigestEntity)
}
