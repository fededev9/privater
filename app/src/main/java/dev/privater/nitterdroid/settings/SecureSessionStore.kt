package dev.privater.nitterdroid.settings

import android.content.Context
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import dev.privater.nitterdroid.core.session.SessionJsonlMerger
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Stores Nitter-style session material exactly as upstream expects: **JSONL**, one session per line.
 * See Nitter wiki: [Creating session tokens](https://github.com/zedeus/nitter/wiki/Creating-session-tokens).
 */
class SecureSessionStore(context: Context) {

    private val masterKey = MasterKey.Builder(context.applicationContext)
        .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
        .build()

    private val prefs = EncryptedSharedPreferences.create(
        context.applicationContext,
        PREFS_NAME,
        masterKey,
        EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
        EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
    )

    private val _sessionsJsonlFlow = MutableStateFlow(readJsonlFromPrefs())

    /** Emesso ad ogni set/merge delle sessioni (per liste account in UI). */
    val sessionsJsonlFlow: StateFlow<String> = _sessionsJsonlFlow.asStateFlow()

    private fun readJsonlFromPrefs(): String = prefs.getString(KEY_SESSIONS_JSONL, "") ?: ""

    fun getSessionsJsonl(): String = _sessionsJsonlFlow.value

    fun setSessionsJsonl(raw: String) {
        val v = raw.trimEnd()
        prefs.edit().putString(KEY_SESSIONS_JSONL, v).apply()
        _sessionsJsonlFlow.value = v
    }

    /** Sostituisce eventuale sessione cookie con lo stesso username e salva. */
    fun mergeCookieJsonLine(jsonLine: String) {
        val merged = SessionJsonlMerger.mergeReplaceCookieForUser(getSessionsJsonl(), jsonLine)
        setSessionsJsonl(merged)
    }

    companion object {
        private const val PREFS_NAME = "nitter_secure_sessions"
        private const val KEY_SESSIONS_JSONL = "sessions_jsonl"
    }
}
