package dev.privater.nitterdroid.settings

import dev.privater.nitterdroid.core.session.SessionUsername
import org.json.JSONObject

object WireGuardConfigResolver {

    fun forActiveAccount(settings: NitterDeviceSettings): String {
        val accountKey = settings.activeAccountScreenName.trim().removePrefix("@").takeIf { it.isNotEmpty() }
            ?: settings.primaryScreenName.trim().removePrefix("@").takeIf { it.isNotEmpty() }
        return forAccount(settings, accountKey)
    }

    fun forAccount(settings: NitterDeviceSettings, screenName: String?): String {
        val fallback = settings.wireGuardConfig.trim()
        val raw = settings.wireGuardConfigsByAccountJson.trim()
        if (raw.isEmpty() || screenName.isNullOrBlank()) return fallback
        val norm = SessionUsername.normalize(screenName) ?: return fallback
        return try {
            val o = JSONObject(raw)
            val matchKey = o.keys().asSequence().firstOrNull { key ->
                SessionUsername.normalize(key) == norm
            }
            if (matchKey != null) {
                o.optString(matchKey).trim().ifBlank { fallback }
            } else {
                fallback
            }
        } catch (_: Exception) {
            fallback
        }
    }
}
