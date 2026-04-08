package dev.privater.nitterdroid.core.session

// ported from nitter:src/experimental/parser/session.nim + types

enum class SessionKind { OAUTH, COOKIE }

data class NitterSession(
    val kind: SessionKind,
    val id: Long,
    val username: String,
    val oauthToken: String = "",
    val oauthSecret: String = "",
    val authToken: String = "",
    val ct0: String = "",
) {
    val isCookie: Boolean get() = kind == SessionKind.COOKIE
    val isOauth: Boolean get() = kind == SessionKind.OAUTH
}
