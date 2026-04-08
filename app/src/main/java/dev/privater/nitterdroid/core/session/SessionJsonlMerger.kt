package dev.privater.nitterdroid.core.session

import org.json.JSONObject

object SessionJsonlMerger {

    /** Rimuove tutte le righe JSONL la cui sessione appartiene a [screen] (normalizzato). */
    fun removeLinesForUsername(currentJsonl: String, screen: String): String {
        val target = SessionUsername.normalize(screen) ?: return currentJsonl.trimEnd()
        return currentJsonl.lineSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .filterNot { line ->
                val s = SessionJsonlParser.parseLine(line) ?: return@filterNot false
                val u = SessionUsername.normalize(s.username)
                u != null && u == target
            }
            .joinToString("\n")
    }

    fun buildCookieJsonLine(
        username: String,
        authToken: String,
        ct0: String,
        id: Long = 0L,
    ): String {
        val o = JSONObject()
        o.put("kind", "cookie")
        o.put("id", id)
        o.put("username", username.trim().removePrefix("@"))
        o.put("auth_token", authToken)
        o.put("ct0", ct0)
        return o.toString()
    }

    /** Rimuove righe cookie con lo stesso username e accoda [newLine]. */
    fun mergeReplaceCookieForUser(currentJsonl: String, newLine: String): String {
        val targetUser = parseUsernameFromLine(newLine) ?: return appendLine(currentJsonl, newLine)
        val kept = currentJsonl.lineSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .filterNot { line ->
                isCookieLine(line) && parseUsernameFromLine(line)?.equals(targetUser, ignoreCase = true) == true
            }
            .toList()
        return (kept + newLine).joinToString("\n")
    }

    private fun appendLine(currentJsonl: String, newLine: String): String {
        val base = currentJsonl.trimEnd()
        return if (base.isEmpty()) newLine else "$base\n$newLine"
    }

    private fun isCookieLine(line: String): Boolean =
        SessionJsonlParser.parseLine(line)?.kind == SessionKind.COOKIE

    private fun parseUsernameFromLine(line: String): String? =
        SessionJsonlParser.parseLine(line)?.username?.takeIf { it.isNotBlank() }
}
