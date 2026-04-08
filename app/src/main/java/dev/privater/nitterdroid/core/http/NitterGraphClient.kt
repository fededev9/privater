package dev.privater.nitterdroid.core.http

import dev.privater.nitterdroid.core.logging.NitterLog
import dev.privater.nitterdroid.core.session.NitterSession
import dev.privater.nitterdroid.core.session.SessionKind
import dev.privater.nitterdroid.settings.NitterDeviceSettings
import okhttp3.Authenticator
import okhttp3.Credentials
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.InetSocketAddress
import java.net.Proxy

// ported from nitter:src/apiutils.nim (fetch path, gzip, apiProxy, retry)

class NitterGraphClient(
    private val tidGenerator: TidGenerator,
    private val baseClient: OkHttpClient,
) {

    fun newCallBuilder(settings: NitterDeviceSettings): OkHttpClient.Builder {
        val b = baseClient.newBuilder()
        val p = settings.proxy.trim()
        if (p.isNotEmpty()) {
            val u = runCatching { p.toHttpUrl() }.getOrNull()
            if (u != null) {
                b.proxy(Proxy(Proxy.Type.HTTP, InetSocketAddress(u.host, u.port)))
                val auth = settings.proxyAuth.trim()
                if (auth.isNotEmpty()) {
                    val idx = auth.indexOf(':')
                    val user = if (idx > 0) auth.substring(0, idx) else auth
                    val pass = if (idx > 0) auth.substring(idx + 1) else ""
                    b.proxyAuthenticator(Authenticator { _, response ->
                        val credential = Credentials.basic(user, pass)
                        response.request.newBuilder().header("Proxy-Authorization", credential).build()
                    })
                }
            }
        }
        return b
    }

    /**
     * @param endpoint e.g. [GraphConstants.GRAPH_USER_V2]
     * @param pathForTid e.g. `/i/api/graphql/HASH/Name` (no query)
     */
    fun getJson(
        client: OkHttpClient,
        session: NitterSession,
        endpoint: String,
        variablesJson: String,
        fieldTogglesJson: String?,
        settings: NitterDeviceSettings,
    ): String {
        val url = buildHttpUrl(session, endpoint, variablesJson, fieldTogglesJson)
        var urlStr = url.toString()
        urlStr = applyApiProxy(urlStr, settings)
        val pathForTid = tidPath(session, endpoint)
        val req = Request.Builder()
            .url(urlStr)
            .headers(NitterHeaders.build(session, urlStr, pathForTid, settings, tidGenerator))
            .get()
            .build()
        var lastError: Exception? = null
        val retries = settings.maxRetries.coerceAtLeast(0)
        repeat(retries + 1) { attempt ->
            try {
                client.newCall(req).execute().use { resp ->
                    val body = resp.body?.string().orEmpty()
                    NitterLog.d(settings, "graph ${resp.code} ${req.url.encodedPath}")
                    if (resp.code == 429 || resp.code == 503) {
                        if (attempt < retries) {
                            Thread.sleep(settings.retryDelayMs.coerceAtLeast(0))
                            return@repeat
                        }
                    }
                    if (!resp.isSuccessful && body.isEmpty()) {
                        throw IllegalStateException("HTTP ${resp.code}")
                    }
                    return body
                }
            } catch (e: Exception) {
                lastError = e
                if (attempt < retries) Thread.sleep(settings.retryDelayMs.coerceAtLeast(0))
            }
        }
        throw lastError ?: IllegalStateException("request failed")
    }

    private fun tidPath(session: NitterSession, endpoint: String): String {
        val is11 = endpoint.startsWith("1.1/")
        if (is11) return "/$endpoint"
        val tail = "graphql/$endpoint"
        return if (session.isCookie) "/i/api/$tail" else "/$tail"
    }

    private fun buildHttpUrl(
        session: NitterSession,
        endpoint: String,
        variablesJson: String,
        fieldTogglesJson: String?,
    ): okhttp3.HttpUrl {
        val is11 = endpoint.startsWith("1.1/")
        val rel = if (is11) endpoint else "graphql/$endpoint"
        val segs = rel.split('/').filter { it.isNotEmpty() }
        val builder = okhttp3.HttpUrl.Builder().scheme("https")
        if (session.kind == SessionKind.COOKIE) {
            builder.host("x.com").addPathSegment("i").addPathSegment("api")
        } else {
            builder.host("api.x.com")
        }
        segs.forEach { builder.addPathSegment(it) }
        builder.addQueryParameter("variables", variablesJson)
        builder.addQueryParameter("features", GraphConstants.gqlFeaturesMinified)
        if (!fieldTogglesJson.isNullOrEmpty()) {
            builder.addQueryParameter("fieldToggles", fieldTogglesJson)
        }
        return builder.build()
    }

    private fun applyApiProxy(url: String, settings: NitterDeviceSettings): String {
        var proxy = settings.apiProxy.trim().trimEnd('/')
        if (proxy.isEmpty()) return url
        if (!proxy.startsWith("http")) proxy = "http://$proxy"
        return url.replaceFirst("https://", "$proxy/")
    }
}

object NitterHeaders {
    fun build(
        session: NitterSession,
        fullUrlForOauth: String,
        pathForTid: String,
        settings: NitterDeviceSettings,
        tid: TidGenerator,
    ): okhttp3.Headers {
        val b = okhttp3.Headers.Builder()
        b.add("accept", "*/*")
        b.add("accept-encoding", "gzip")
        b.add("accept-language", "en-US,en;q=0.9")
        b.add("connection", "keep-alive")
        b.add("content-type", "application/json")
        b.add("origin", "https://x.com")
        b.add("user-agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/142.0.0.0 Safari/537.36")
        b.add("x-twitter-active-user", "yes")
        b.add("x-twitter-client-language", "en")
        b.add("priority", "u=1, i")
        when (session.kind) {
            SessionKind.OAUTH -> {
                b.add("authorization", OAuth1Header.authorizationHeader(fullUrlForOauth, session.oauthToken, session.oauthSecret))
            }
            SessionKind.COOKIE -> {
                b.add("x-twitter-auth-type", "OAuth2Session")
                b.add("x-csrf-token", session.ct0)
                b.add("cookie", "auth_token=${session.authToken}; ct0=${session.ct0}")
                b.add("sec-ch-ua", """"Google Chrome";v="142", "Chromium";v="142", "Not A(Brand";v="24"""")
                b.add("sec-ch-ua-mobile", "?0")
                b.add("sec-ch-ua-platform", "Windows")
                b.add("sec-fetch-dest", "empty")
                b.add("sec-fetch-mode", "cors")
                b.add("sec-fetch-site", "same-site")
                val bearer = if (settings.disableTid || pathForTid.contains("/1.1/")) {
                    GraphConstants.BEARER2
                } else {
                    GraphConstants.BEARER
                }
                b.add("authorization", bearer)
                if (!settings.disableTid && !pathForTid.contains("/1.1/")) {
                    val tidVal = runCatching { tid.generate(pathForTid) }.getOrDefault("")
                    if (tidVal.isNotEmpty()) {
                        b.add("x-client-transaction-id", tidVal)
                    }
                }
            }
        }
        return b.build()
    }
}
