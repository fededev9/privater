package dev.privater.nitterdroid.core.cache

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "nitter_http_cache")
data class HttpCacheEntry(
    @PrimaryKey val cacheKey: String,
    val payload: String,
    val expiresAtEpochMs: Long,
    val kind: String,
)
