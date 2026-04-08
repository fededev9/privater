package dev.privater.nitterdroid.core.session

/**
 * STRICT: solo sessioni dell'account attivo (o una sola sessione se active non impostato).
 * FALLBACK_ALL: pool stile Nitter server (tutte le sessioni a caso).
 */
enum class SessionPoolPolicy {
    STRICT,
    FALLBACK_ALL,
}
