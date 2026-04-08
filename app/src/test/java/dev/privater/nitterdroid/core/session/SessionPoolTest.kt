package dev.privater.nitterdroid.core.session

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class SessionPoolTest {

    private fun cookieSession(user: String) = NitterSession(
        kind = SessionKind.COOKIE,
        id = 1L,
        username = user,
        authToken = "t",
        ct0 = "c",
    )

    @Test
    fun create_fallbackAll_usesAllSessions() {
        val a = cookieSession("alice")
        val b = cookieSession("bob")
        val pool = SessionPool.create(
            allSessions = listOf(a, b),
            maxConcurrentPerSession = 2,
            preferredUsername = "alice",
            policy = SessionPoolPolicy.FALLBACK_ALL,
        )
        runBlocking {
            val seen = mutableSetOf<NitterSession>()
            repeat(20) {
                pool.withSession { seen.add(it) }
            }
            assertTrue(seen.contains(a) && seen.contains(b))
        }
    }

    @Test
    fun create_strict_filtersByUser() {
        val a = cookieSession("alice")
        val b = cookieSession("bob")
        val pool = SessionPool.create(
            allSessions = listOf(a, b),
            maxConcurrentPerSession = 2,
            preferredUsername = "alice",
            policy = SessionPoolPolicy.STRICT,
        )
        runBlocking {
            repeat(10) {
                pool.withSession { s ->
                    assertEquals("alice", s.username.lowercase())
                }
            }
        }
    }

    @Test
    fun create_strict_noMatch_throws() {
        val b = cookieSession("bob")
        try {
            SessionPool.create(
                allSessions = listOf(b),
                maxConcurrentPerSession = 2,
                preferredUsername = "alice",
                policy = SessionPoolPolicy.STRICT,
            )
            fail("expected IllegalStateException")
        } catch (_: IllegalStateException) {
        }
    }

    @Test
    fun create_strict_nullPreferred_multipleSessions_throws() {
        val a = cookieSession("alice")
        val b = cookieSession("bob")
        try {
            SessionPool.create(
                allSessions = listOf(a, b),
                maxConcurrentPerSession = 2,
                preferredUsername = null,
                policy = SessionPoolPolicy.STRICT,
            )
            fail("expected IllegalStateException")
        } catch (_: IllegalStateException) {
        }
    }

    @Test
    fun create_strict_nullPreferred_single_ok() {
        val a = cookieSession("alice")
        SessionPool.create(
            allSessions = listOf(a),
            maxConcurrentPerSession = 2,
            preferredUsername = null,
            policy = SessionPoolPolicy.STRICT,
        )
    }
}
