package dev.privater.nitterdroid.core.session

/** Normalizzazione @screen per confronto sessione JSONL / account attivo. */
object SessionUsername {

    fun normalize(screen: String?): String? =
        screen?.trim()?.removePrefix("@")?.lowercase()?.takeIf { it.isNotEmpty() }

    fun matchesSession(sessionUsername: String, preferredScreen: String?): Boolean {
        val p = normalize(preferredScreen) ?: return false
        val u = normalize(sessionUsername) ?: return false
        return u == p
    }
}
