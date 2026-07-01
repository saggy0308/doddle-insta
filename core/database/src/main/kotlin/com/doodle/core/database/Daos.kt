package com.doodle.core.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface DoodleCacheDao {

    @Query("SELECT * FROM doodle_cache WHERE signature = :signature LIMIT 1")
    suspend fun get(signature: String): DoodleCacheEntry?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun put(entry: DoodleCacheEntry)

    @Query("DELETE FROM doodle_cache WHERE createdAt < :cutoffMillis")
    suspend fun evictOlderThan(cutoffMillis: Long): Int

    @Query("SELECT COUNT(*) FROM doodle_cache")
    suspend fun count(): Int

    @Query("DELETE FROM doodle_cache")
    suspend fun clear()
}

@Dao
interface HistoryDao {

    @Insert
    suspend fun insert(entry: HistoryEntry): Long

    @Query("SELECT * FROM doodle_history ORDER BY createdAt DESC LIMIT :limit")
    fun recent(limit: Int = 50): Flow<List<HistoryEntry>>

    @Query("DELETE FROM doodle_history")
    suspend fun clear()
}
