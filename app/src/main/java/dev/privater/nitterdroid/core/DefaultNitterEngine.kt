package dev.privater.nitterdroid.core

import android.content.Context
import dev.privater.nitterdroid.core.cache.CacheKind
import dev.privater.nitterdroid.core.cache.NitterResponseCache
import dev.privater.nitterdroid.core.http.NitterGraphClient
import dev.privater.nitterdroid.core.logging.NitterLog
import dev.privater.nitterdroid.core.parser.GraphJsonParsers
import dev.privater.nitterdroid.core.render.HtmlRenderer
import dev.privater.nitterdroid.core.rss.RssFeedBuilder
import dev.privater.nitterdroid.core.session.NitterSession
import dev.privater.nitterdroid.core.session.SessionJsonlParser
import dev.privater.nitterdroid.core.session.SessionPool
import dev.privater.nitterdroid.core.session.SessionPoolPolicy
import dev.privater.nitterdroid.core.session.SessionUsername
import dev.privater.nitterdroid.core.upstream.TimelineKind
import dev.privater.nitterdroid.core.upstream.UpstreamApi
import dev.privater.nitterdroid.settings.NitterDeviceSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.URLEncoder
import kotlin.text.Charsets

class DefaultNitterEngine(
    @Suppress("unused") private val appContext: Context,
    private val graphClient: NitterGraphClient,
    private val responseCache: NitterResponseCache,
) : NitterEngine {

    private fun cacheKeyPrefix(preferredSessionUsername: String?): String {
        val n = SessionUsername.normalize(preferredSessionUsername) ?: return ""
        return "acct:$n:"
    }

    private fun buildSessionPool(
        sessions: List<NitterSession>,
        settings: NitterDeviceSettings,
        preferredSessionUsername: String?,
    ): SessionPool {
        val policy = if (settings.sessionPoolFallbackAll) {
            SessionPoolPolicy.FALLBACK_ALL
        } else {
            SessionPoolPolicy.STRICT
        }
        return SessionPool.create(
            allSessions = sessions,
            maxConcurrentPerSession = settings.maxConcurrentReqs,
            preferredUsername = preferredSessionUsername?.trim()?.takeIf { it.isNotEmpty() },
            policy = policy,
        )
    }

    override suspend fun render(
        pathOrUrl: String,
        settings: NitterDeviceSettings,
        sessionsJsonl: String,
        preferredSessionUsername: String?,
        timelineCursor: String?,
        previousHtmlForAppend: String?,
    ): Result<RenderOutput> = withContext(Dispatchers.IO) {
        try {
            val (rawPath, query) = if (pathOrUrl.contains("nitterdroid.local")) {
                NitterPathParser.parseHttpUrl(pathOrUrl)
            } else {
                pathOrUrl to emptyMap()
            }
            val route = NitterPathParser.parse(rawPath, query)
            val sessions = SessionJsonlParser.parseAll(sessionsJsonl)
            if (sessions.isEmpty()) {
                return@withContext Result.failure(IllegalStateException("Nessuna sessione JSONL — vedi Impostazioni"))
            }
            val pool = buildSessionPool(sessions, settings, preferredSessionUsername)
            val http = graphClient.newCallBuilder(settings).build()
            val api = UpstreamApi(graphClient, http, pool)
            val ckp = cacheKeyPrefix(preferredSessionUsername)
            NitterLog.d(
                settings,
                "render route=$route append=${previousHtmlForAppend != null} account=${preferredSessionUsername ?: "-"}",
            )

            if (!timelineCursor.isNullOrEmpty() && !previousHtmlForAppend.isNullOrEmpty()) {
                return@withContext renderAppend(route, api, settings, timelineCursor, previousHtmlForAppend)
            }

            val out = when (route) {
                NitterInternalRoute.Home -> Result.success(RenderOutput(homeHtml(settings), null))
                is NitterInternalRoute.UserTimeline -> profileHtml(api, route.screen, TimelineKind.TWEETS, null, settings, ckp)
                is NitterInternalRoute.UserWithReplies -> profileHtml(api, route.screen, TimelineKind.REPLIES, null, settings, ckp)
                is NitterInternalRoute.UserMedia -> profileHtml(api, route.screen, TimelineKind.MEDIA, null, settings, ckp)
                is NitterInternalRoute.TweetStatus -> tweetHtml(api, route.id, settings)
                is NitterInternalRoute.Search -> searchHtml(api, route.query, route.tweets, settings, ckp)
                is NitterInternalRoute.ListTimeline -> listHtml(api, route.listId, null, settings, ckp)
                is NitterInternalRoute.SearchRss -> Result.failure(IllegalStateException("Usa renderRss per /search/rss"))
                is NitterInternalRoute.ListRss -> Result.failure(IllegalStateException("Usa renderRss per RSS lista"))
                is NitterInternalRoute.UserRss -> Result.failure(IllegalStateException("Usa renderRss per feed RSS"))
            }
            out
        } catch (e: Exception) {
            NitterLog.e("render failed", e)
            Result.failure(e)
        }
    }

    private suspend fun renderAppend(
        route: NitterInternalRoute,
        api: UpstreamApi,
        settings: NitterDeviceSettings,
        cursor: String,
        previousHtml: String,
    ): Result<RenderOutput> {
        val baseHtml = HtmlRenderer.stripCursorComment(previousHtml).first
        return when (route) {
            is NitterInternalRoute.UserTimeline -> appendProfile(api, route.screen, TimelineKind.TWEETS, cursor, baseHtml, settings)
            is NitterInternalRoute.UserWithReplies -> appendProfile(api, route.screen, TimelineKind.REPLIES, cursor, baseHtml, settings)
            is NitterInternalRoute.UserMedia -> appendProfile(api, route.screen, TimelineKind.MEDIA, cursor, baseHtml, settings)
            is NitterInternalRoute.Search -> {
                if (!route.tweets) {
                    Result.failure(IllegalStateException("Paginazione non disponibile per ricerca utenti"))
                } else {
                    appendSearch(api, route.query, cursor, baseHtml, settings)
                }
            }
            is NitterInternalRoute.ListTimeline -> appendList(api, route.listId, cursor, baseHtml, settings)
            else -> Result.failure(IllegalStateException("Paginazione non disponibile per questa pagina"))
        }
    }

    private suspend fun appendProfile(
        api: UpstreamApi,
        screen: String,
        kind: TimelineKind,
        cursor: String,
        previousHtml: String,
        settings: NitterDeviceSettings,
    ): Result<RenderOutput> {
        val prof = api.getProfileWithTimeline(screen, kind, cursor, settings)
            ?: return Result.failure(IllegalStateException("Impossibile caricare altri tweet"))
        val snippet = HtmlRenderer.renderTimelineHtml(prof.tweets, settings)
        val merged = HtmlRenderer.appendBeforePaginationMarker(previousHtml, snippet)
        val withMeta = HtmlRenderer.injectCursorComment(merged, prof.tweets.bottomCursor)
        return Result.success(RenderOutput(withMeta, prof.tweets.bottomCursor))
    }

    private suspend fun appendSearch(
        api: UpstreamApi,
        query: String,
        cursor: String,
        previousHtml: String,
        settings: NitterDeviceSettings,
    ): Result<RenderOutput> {
        val tl = api.searchTweets(query, cursor, settings)
        val snippet = HtmlRenderer.renderTimelineHtml(tl, settings)
        val merged = HtmlRenderer.appendBeforePaginationMarker(previousHtml, snippet)
        val withMeta = HtmlRenderer.injectCursorComment(merged, tl.bottomCursor)
        return Result.success(RenderOutput(withMeta, tl.bottomCursor))
    }

    private suspend fun appendList(
        api: UpstreamApi,
        listId: String,
        cursor: String,
        previousHtml: String,
        settings: NitterDeviceSettings,
    ): Result<RenderOutput> {
        val tl = api.getListTweets(listId, cursor, settings)
        val snippet = HtmlRenderer.renderTimelineHtml(tl, settings)
        val merged = HtmlRenderer.appendBeforePaginationMarker(previousHtml, snippet)
        val withMeta = HtmlRenderer.injectCursorComment(merged, tl.bottomCursor)
        return Result.success(RenderOutput(withMeta, tl.bottomCursor))
    }

    override suspend fun renderRss(
        pathOrUrl: String,
        settings: NitterDeviceSettings,
        sessionsJsonl: String,
        preferredSessionUsername: String?,
    ): Result<String>? = withContext(Dispatchers.IO) {
        if (!settings.enableRSS) return@withContext null
        val (rawPath, query) = if (pathOrUrl.contains("nitterdroid.local")) {
            NitterPathParser.parseHttpUrl(pathOrUrl)
        } else {
            pathOrUrl to emptyMap()
        }
        val route = NitterPathParser.parse(rawPath, query)
        try {
            val sessions = SessionJsonlParser.parseAll(sessionsJsonl)
            if (sessions.isEmpty()) return@withContext Result.failure(IllegalStateException("Nessuna sessione"))
            val pool = buildSessionPool(sessions, settings, preferredSessionUsername)
            val http = graphClient.newCallBuilder(settings).build()
            val api = UpstreamApi(graphClient, http, pool)
            val ckp = cacheKeyPrefix(preferredSessionUsername)
            when (route) {
                is NitterInternalRoute.SearchRss -> {
                    if (!settings.enableRSSSearch) return@withContext null
                    val q = route.query
                    if (q.isBlank()) return@withContext Result.failure(IllegalStateException("Parametro q mancante"))
                    val cacheKey = "${ckp}rss:search:${q.hashCode()}"
                    responseCache.get(cacheKey, CacheKind.RSS, settings)?.let {
                        return@withContext Result.success(it)
                    }
                    val tl = api.searchTweets(q, null, settings)
                    val scheme = if (settings.useHttpsForGeneratedLinks) "https" else "http"
                    val host = settings.hostname.ifEmpty { "nitterdroid.local" }
                    val link = "$scheme://$host/search/rss?q=${URLEncoder.encode(q, Charsets.UTF_8.name())}"
                    val xml = RssFeedBuilder.buildFromTimeline(
                        "Search: $q",
                        link,
                        "NitterDroid search feed",
                        tl,
                        settings,
                    )
                    responseCache.put(cacheKey, xml, CacheKind.RSS, settings)
                    return@withContext Result.success(xml)
                }
                is NitterInternalRoute.ListRss -> {
                    if (!settings.enableRSS || !settings.enableRSSList) return@withContext null
                    val cacheKey = "${ckp}rss:list:${route.listId}"
                    responseCache.get(cacheKey, CacheKind.RSS, settings)?.let {
                        return@withContext Result.success(it)
                    }
                    val meta = api.getList(route.listId, settings)
                    val tl = api.getListTweets(route.listId, null, settings)
                    val scheme = if (settings.useHttpsForGeneratedLinks) "https" else "http"
                    val host = settings.hostname.ifEmpty { "nitterdroid.local" }
                    val link = "$scheme://$host$rawPath"
                    val xml = RssFeedBuilder.buildFromTimeline(
                        "List ${meta.name}",
                        link,
                        meta.description,
                        tl,
                        settings,
                    )
                    responseCache.put(cacheKey, xml, CacheKind.RSS, settings)
                    return@withContext Result.success(xml)
                }
                is NitterInternalRoute.UserRss -> {
                    when (route.kind) {
                        RssKind.TWEETS -> if (!settings.enableRSSUserTweets) return@withContext null
                        RssKind.REPLIES -> if (!settings.enableRSSUserReplies) return@withContext null
                        RssKind.MEDIA -> if (!settings.enableRSSUserMedia) return@withContext null
                    }
                    val cacheKey = "${ckp}rss:${route.screen}:${route.kind}"
                    responseCache.get(cacheKey, CacheKind.RSS, settings)?.let {
                        return@withContext Result.success(it)
                    }
                    val kind = when (route.kind) {
                        RssKind.TWEETS -> TimelineKind.TWEETS
                        RssKind.REPLIES -> TimelineKind.REPLIES
                        RssKind.MEDIA -> TimelineKind.MEDIA
                    }
                    val prof = api.getProfileWithTimeline(route.screen, kind, null, settings)
                        ?: return@withContext Result.failure(IllegalStateException("Profilo non disponibile"))
                    val xml = RssFeedBuilder.buildUserTweetsRss(prof, settings, rawPath)
                    responseCache.put(cacheKey, xml, CacheKind.RSS, settings)
                    return@withContext Result.success(xml)
                }
                else -> return@withContext null
            }
        } catch (e: Exception) {
            return@withContext Result.failure(e)
        }
    }

    private fun homeHtml(settings: NitterDeviceSettings): String {
        val body = """
            <h1>${settings.title}</h1>
            <p>Percorsi: <code>/nomeutente</code>, <code>/nomeutente/with_replies</code>, <code>/search?q=test&amp;f=tweets</code>, <code>/search/rss?q=test</code>, <code>/i/status/ID</code>, <code>/i/lists/ID</code></p>
        """.trimIndent()
        return HtmlRenderer.pageShell(settings.title, body, settings)
    }

    private suspend fun profileHtml(
        api: UpstreamApi,
        screen: String,
        kind: TimelineKind,
        cursor: String?,
        settings: NitterDeviceSettings,
        cacheKeyPrefix: String,
    ): Result<RenderOutput> {
        val cacheKey = "${cacheKeyPrefix}html:profile:$screen:$kind:${cursor ?: "top"}"
        if (cursor == null) {
            responseCache.get(cacheKey, CacheKind.HTML, settings)?.let { payload ->
                val (clean, c) = HtmlRenderer.stripCursorComment(payload)
                return Result.success(RenderOutput(clean, c))
            }
        }
        val prof = api.getProfileWithTimeline(screen, kind, cursor, settings)
            ?: return Result.failure(IllegalStateException("Impossibile caricare @$screen"))
        val nav = navLinks(screen, kind, settings)
        val html = HtmlRenderer.renderProfile(prof, settings, nav)
        val withMeta = HtmlRenderer.injectCursorComment(html, prof.tweets.bottomCursor)
        if (cursor == null) {
            responseCache.put(cacheKey, withMeta, CacheKind.HTML, settings)
        }
        val (clean, _) = HtmlRenderer.stripCursorComment(withMeta)
        return Result.success(RenderOutput(clean, prof.tweets.bottomCursor))
    }

    private fun navLinks(screen: String, active: TimelineKind, settings: NitterDeviceSettings): String {
        val base = "/$screen"
        fun link(label: String, path: String, kind: TimelineKind): String {
            val t = if (kind == active) "<strong>$label</strong>" else label
            return """<a href="https://nitterdroid.local$path">$t</a>"""
        }
        return buildString {
            append(link("Tweets", base, TimelineKind.TWEETS))
            append(" · ")
            append(link("Replies", "$base/with_replies", TimelineKind.REPLIES))
            append(" · ")
            append(link("Media", "$base/media", TimelineKind.MEDIA))
            if (settings.enableRSS && settings.enableRSSUserTweets) {
                append(" · ")
                append("""<a href="https://nitterdroid.local$base/rss">RSS</a>""")
            }
        }
    }

    private suspend fun tweetHtml(api: UpstreamApi, id: String, settings: NitterDeviceSettings): Result<RenderOutput> {
        val body = api.getTweetById(id, settings)
        val tweet = GraphJsonParsers.parseTweetResult(body)
            ?: return Result.failure(IllegalStateException("Tweet non trovato"))
        val html = HtmlRenderer.renderTweetPage(tweet, settings, "")
        return Result.success(RenderOutput(html, null))
    }

    private suspend fun searchHtml(
        api: UpstreamApi,
        query: String,
        tweets: Boolean,
        settings: NitterDeviceSettings,
        cacheKeyPrefix: String,
    ): Result<RenderOutput> {
        if (query.isBlank()) {
            val h = HtmlRenderer.pageShell("Search", "<p>Aggiungi <code>?q=</code> nell'URL.</p>", settings)
            return Result.success(RenderOutput(h, null))
        }
        if (tweets) {
            val cacheKey = "${cacheKeyPrefix}html:search:tweets:${query.hashCode()}:top"
            responseCache.get(cacheKey, CacheKind.HTML, settings)?.let { payload ->
                val (clean, c) = HtmlRenderer.stripCursorComment(payload)
                return Result.success(RenderOutput(clean, c))
            }
            val tl = api.searchTweets(query, null, settings)
            val html = HtmlRenderer.renderSearchTweets(query, tl, settings)
            val withMeta = HtmlRenderer.injectCursorComment(html, tl.bottomCursor)
            responseCache.put(cacheKey, withMeta, CacheKind.HTML, settings)
            val (clean, _) = HtmlRenderer.stripCursorComment(withMeta)
            return Result.success(RenderOutput(clean, tl.bottomCursor))
        }
        val users = api.searchUsers(query, null, settings)
        val html = HtmlRenderer.renderSearchUsers(query, users, settings)
        return Result.success(RenderOutput(html, null))
    }

    private suspend fun listHtml(
        api: UpstreamApi,
        listId: String,
        cursor: String?,
        settings: NitterDeviceSettings,
        cacheKeyPrefix: String,
    ): Result<RenderOutput> {
        val cacheKey = "${cacheKeyPrefix}html:list:$listId:${cursor ?: "top"}"
        if (cursor == null) {
            responseCache.get(cacheKey, CacheKind.HTML, settings)?.let { payload ->
                val (clean, c) = HtmlRenderer.stripCursorComment(payload)
                return Result.success(RenderOutput(clean, c))
            }
        }
        val meta = api.getList(listId, settings)
        val tl = api.getListTweets(listId, cursor, settings)
        val nav = """<a href="https://nitterdroid.local/i/lists/$listId">List ${meta.name}</a>"""
        val html = HtmlRenderer.renderTimelinePage("List: ${meta.name}", tl, settings, nav)
        val withMeta = HtmlRenderer.injectCursorComment(html, tl.bottomCursor)
        if (cursor == null) {
            responseCache.put(cacheKey, withMeta, CacheKind.HTML, settings)
        }
        val (clean, _) = HtmlRenderer.stripCursorComment(withMeta)
        return Result.success(RenderOutput(clean, tl.bottomCursor))
    }
}
