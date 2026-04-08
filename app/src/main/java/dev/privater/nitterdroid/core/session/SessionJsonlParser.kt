package dev.privater.nitterdroid.core.session

import org.json.JSONObject

// ported from nitter:src/experimental/parser/session.nim

object SessionJsonlParser {

    fun parseLine(raw: String): NitterSession? {
        val line = raw.trim()
        if (line.isEmpty()) return null
        return try {
            val o = JSONObject(line)
            val kindStr = o.optString("kind", "oauth").lowercase()
            when (kindStr) {
                "cookie" -> {
                    val id = o.optString("id", "0").toLongOrNull() ?: 0L
                    NitterSession(
                        kind = SessionKind.COOKIE,
                        id = id,
                        username = o.optString("username", ""),
                        authToken = o.optString("auth_token", ""),
                        ct0 = o.optString("ct0", ""),
                    )
                }
                "oauth" -> {
                    val tok = o.optString("oauthToken", o.optString("oauth_token", ""))
                    val id = tok.substringBefore('-').toLongOrNull() ?: 0L
                    NitterSession(
                        kind = SessionKind.OAUTH,
                        id = id,
                        username = o.optString("username", ""),
                        oauthToken = tok,
                        oauthSecret = o.optString("oauthTokenSecret", o.optString("oauth_token_secret", "")),
                    )
                }
                else -> null
            }
        } catch (_: Exception) {
            null
        }
    }

    fun parseAll(jsonl: String): List<NitterSession> =
        jsonl.lineSequence().mapNotNull { parseLine(it) }.toList()
}
