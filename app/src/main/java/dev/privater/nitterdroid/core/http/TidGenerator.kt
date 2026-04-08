package dev.privater.nitterdroid.core.http

import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import java.security.MessageDigest
import java.util.Base64
import kotlin.random.Random

// ported from nitter:src/tid.nim

private const val PAIRS_URL =
    "https://raw.githubusercontent.com/fa0311/x-client-transaction-id-pair-dict/refs/heads/main/pair.json"
private const val DEFAULT_KEYWORD = "obfiowerehiring"
private const val CACHE_TTL_MS = 60L * 60 * 1000

data class TidPair(val animationKey: String, val verification: String)

class TidGenerator(
    private val http: OkHttpClient,
) {
    private val lock = Any()
    private var pairs: List<TidPair> = emptyList()
    private var lastFetchMs: Long = 0L

    fun generate(path: String): String {
        refreshIfNeeded()
        val pair = synchronized(lock) { pairs.randomOrNull() } ?: return ""
        val timeNow = ((System.currentTimeMillis() / 1000) - 1682924400L).toInt()
        val timeBytes = byteArrayOf(
            (timeNow and 0xff).toByte(),
            ((timeNow shr 8) and 0xff).toByte(),
            ((timeNow shr 16) and 0xff).toByte(),
            ((timeNow shr 24) and 0xff).toByte(),
        )
        val data = "GET!$path!$timeNow$DEFAULT_KEYWORD${pair.animationKey}"
        val hash = MessageDigest.getInstance("SHA-256").digest(data.toByteArray(Charsets.UTF_8))
        val keyBytes = Base64.getDecoder().decode(pair.verification)
        val slice16 = hash.copyOfRange(0, 16)
        val bytesArr = keyBytes + timeBytes + slice16 + byteArrayOf(3)
        val randomNum = Random.nextInt(256).toByte()
        val tid = byteArrayOf(randomNum) + ByteArray(bytesArr.size) { i ->
            (bytesArr[i].toInt() xor randomNum.toInt()).toByte()
        }
        return Base64.getEncoder().encodeToString(tid).replace("=", "")
    }

    private fun refreshIfNeeded() {
        val now = System.currentTimeMillis()
        synchronized(lock) {
            if (pairs.isNotEmpty() && now - lastFetchMs < CACHE_TTL_MS) return
        }
        runCatching {
            val req = Request.Builder().url(PAIRS_URL).build()
            http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@runCatching
                val body = resp.body?.string() ?: return@runCatching
                val arr = JSONArray(body)
                val list = mutableListOf<TidPair>()
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    list.add(
                        TidPair(
                            o.getString("animationKey"),
                            o.getString("verification"),
                        ),
                    )
                }
                synchronized(lock) {
                    if (list.isNotEmpty()) {
                        pairs = list
                        lastFetchMs = now
                    }
                }
            }
        }
    }
}
