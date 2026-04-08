package dev.privater.nitterdroid.core.cache

import dev.privater.nitterdroid.settings.NitterDeviceSettings

// ported from nitter:src/redis_cache.nim (TTL semantics, on-device)

class NitterResponseCache(
    private val dao: HttpCacheDao,
) {
    companion object {
        /** Tetto righe cache HTTP (oltre si eliminano le entry con scadenza più vicina). */
        const val DEFAULT_MAX_CACHE_ENTRIES = 2_000
    }

    suspend fun get(key: String, kind: CacheKind, settings: NitterDeviceSettings): String? {
        val now = System.currentTimeMillis()
        dao.deleteExpired(now)
        val ttlMs = when (kind) {
            CacheKind.LIST_META -> settings.listMinutes * 60_000L
            CacheKind.RSS -> settings.rssMinutes * 60_000L
            CacheKind.HTML -> settings.listMinutes * 60_000L
        }
        if (ttlMs <= 0) return null
        val row = dao.getValid(key, now) ?: return null
        return row.payload
    }

    suspend fun put(key: String, payload: String, kind: CacheKind, settings: NitterDeviceSettings) {
        val ttlMs = when (kind) {
            CacheKind.LIST_META -> settings.listMinutes * 60_000L
            CacheKind.RSS -> settings.rssMinutes * 60_000L
            CacheKind.HTML -> settings.listMinutes * 60_000L
        }
        if (ttlMs <= 0) return
        val exp = System.currentTimeMillis() + ttlMs
        dao.insert(HttpCacheEntry(cacheKey = key, payload = payload, expiresAtEpochMs = exp, kind = kind.name))
        enforceMaxEntryCount(DEFAULT_MAX_CACHE_ENTRIES)
    }

    suspend fun enforceMaxEntryCount(maxEntries: Int) {
        if (maxEntries <= 0) return
        val n = dao.countRows()
        if (n <= maxEntries) return
        val remove = n - maxEntries
        val keys = dao.oldestKeys(remove)
        if (keys.isNotEmpty()) {
            dao.deleteByKeys(keys)
        }
    }
}

enum class CacheKind { LIST_META, RSS, HTML }
