package dev.privater.nitterdroid.onboarding

import android.webkit.CookieManager

object XCookieParser {

    fun collectRawCookieHeader(cm: CookieManager): String {
        val x = cm.getCookie("https://x.com").orEmpty()
        val tw = cm.getCookie("https://twitter.com").orEmpty()
        return listOf(x, tw).filter { it.isNotBlank() }.joinToString("; ")
    }

    fun parseAuthTokenAndCt0(cookieHeader: String): Pair<String, String>? {
        var auth: String? = null
        var ct0: String? = null
        for (part in cookieHeader.split(";")) {
            val p = part.trim()
            when {
                p.startsWith("auth_token=", ignoreCase = true) ->
                    auth = p.substringAfter("=", "").trim()
                p.startsWith("ct0=", ignoreCase = true) ->
                    ct0 = p.substringAfter("=", "").trim()
            }
        }
        return if (!auth.isNullOrBlank() && !ct0.isNullOrBlank()) auth to ct0 else null
    }

    fun hasSessionCookies(cm: CookieManager): Boolean =
        parseAuthTokenAndCt0(collectRawCookieHeader(cm)) != null
}
