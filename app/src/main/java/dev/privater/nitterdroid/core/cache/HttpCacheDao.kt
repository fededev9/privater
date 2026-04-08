package dev.privater.nitterdroid.core.cache

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query

@Dao
interface HttpCacheDao {
    @Query("SELECT * FROM nitter_http_cache WHERE cacheKey = :key AND expiresAtEpochMs > :now LIMIT 1")
    suspend fun getValid(key: String, now: Long): HttpCacheEntry?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entry: HttpCacheEntry)

    @Query("DELETE FROM nitter_http_cache WHERE expiresAtEpochMs < :now")
    suspend fun deleteExpired(now: Long)

    @Query("SELECT COUNT(*) FROM nitter_http_cache")
    suspend fun countRows(): Int

    @Query("SELECT cacheKey FROM nitter_http_cache ORDER BY expiresAtEpochMs ASC LIMIT :limit")
    suspend fun oldestKeys(limit: Int): List<String>

    @Query("DELETE FROM nitter_http_cache WHERE cacheKey IN (:keys)")
    suspend fun deleteByKeys(keys: List<String>)
}
