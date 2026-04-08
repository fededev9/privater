package dev.privater.nitterdroid.core.session

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.random.Random

// ported from nitter:src/auth.nim (simplified pool + pending cap)

class SessionPool private constructor(
    sessions: List<NitterSession>,
    private val maxConcurrentPerSession: Int,
) {
    private val list = sessions.toList()
    private val mutex = Mutex()
    private val pending = mutableMapOf<NitterSession, Int>()

    init {
        list.forEach { pending[it] = 0 }
    }

    val isEmpty: Boolean get() = list.isEmpty()

    suspend fun <T> withSession(block: suspend (NitterSession) -> T): T {
        require(list.isNotEmpty()) { "no sessions available" }
        val session = mutex.withLock {
            val candidates = list.filter { s -> (pending[s] ?: 0) < maxConcurrentPerSession }
            if (candidates.isEmpty()) error("no sessions available")
            val s = candidates[Random.nextInt(candidates.size)]
            pending[s] = (pending[s] ?: 0) + 1
            s
        }
        try {
            return block(session)
        } finally {
            mutex.withLock {
                pending[session] = ((pending[session] ?: 1) - 1).coerceAtLeast(0)
            }
        }
    }

    companion object {

        /**
         * @throws IllegalStateException messaggio leggibile se STRICT e nessuna sessione per l'account
         */
        fun create(
            allSessions: List<NitterSession>,
            maxConcurrentPerSession: Int,
            preferredUsername: String?,
            policy: SessionPoolPolicy,
        ): SessionPool {
            if (allSessions.isEmpty()) {
                return SessionPool(emptyList(), maxConcurrentPerSession)
            }
            val normalized = SessionUsername.normalize(preferredUsername)
            val effective = when (policy) {
                SessionPoolPolicy.FALLBACK_ALL -> allSessions
                SessionPoolPolicy.STRICT -> when {
                    normalized == null -> when {
                        allSessions.size == 1 -> allSessions
                        else -> throw IllegalStateException(
                            "Piu account in sessions: imposta l'account attivo in Impostazioni > Account.",
                        )
                    }
                    else -> {
                        val f = allSessions.filter { SessionUsername.matchesSession(it.username, normalized) }
                        if (f.isEmpty()) {
                            val label = preferredUsername?.trim()?.removePrefix("@")?.takeIf { it.isNotEmpty() } ?: "?"
                            throw IllegalStateException(
                                "Nessuna sessione per @$label. Controlla Account o sessions.jsonl.",
                            )
                        }
                        f
                    }
                }
            }
            return SessionPool(effective, maxConcurrentPerSession)
        }
    }
}
