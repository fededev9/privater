package dev.privater.nitterdroid.onboarding

import android.net.Uri

object XProfileUrlParser {

    private val RESERVED = setOf(
        "home", "i", "settings", "messages", "notifications", "explore", "search", "compose",
        "login", "logout", "signup", "intent", "hashtag", "who_to_follow", "following", "followers",
        "topics", "lists", "mentions", "account", "tos", "privacy", "flow", "oauth", "hashtags",
    )

    /** Primo segmento path se sembra uno screen name (non route riservata). */
    fun screenNameFromUrl(url: String): String? {
        val uri = Uri.parse(url)
        val host = uri.host?.lowercase() ?: return null
        if (host != "x.com" && host != "twitter.com" && !host.endsWith(".twitter.com")) return null
        val seg = uri.pathSegments.firstOrNull() ?: return null
        if (seg.lowercase() in RESERVED) return null
        if (seg.matches(Regex("^[A-Za-z0-9_]{1,30}$"))) return seg
        return null
    }
}
