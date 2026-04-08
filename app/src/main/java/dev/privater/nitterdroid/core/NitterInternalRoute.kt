package dev.privater.nitterdroid.core

// Routes mirroring public Nitter URL shapes (path only, no host)

sealed class NitterInternalRoute {
    data class UserTimeline(val screen: String) : NitterInternalRoute()
    data class UserWithReplies(val screen: String) : NitterInternalRoute()
    data class UserMedia(val screen: String) : NitterInternalRoute()
    data class UserRss(val screen: String, val kind: RssKind) : NitterInternalRoute()
    data class TweetStatus(val id: String) : NitterInternalRoute()
    data class Search(val query: String, val tweets: Boolean) : NitterInternalRoute()
    /** `/search/rss?q=…` (stesso schema query di `/search`). */
    data class SearchRss(val query: String) : NitterInternalRoute()
    data class ListTimeline(val listId: String) : NitterInternalRoute()
    data class ListRss(val listId: String) : NitterInternalRoute()
    object Home : NitterInternalRoute()
}

enum class RssKind { TWEETS, REPLIES, MEDIA }

object NitterPathParser {

    private val userMain = Regex("^/([A-Za-z0-9_]{1,30})/?$")
    private val userReplies = Regex("^/([A-Za-z0-9_]{1,30})/with_replies/?$")
    private val userMedia = Regex("^/([A-Za-z0-9_]{1,30})/media/?$")
    private val userRss = Regex("^/([A-Za-z0-9_]{1,30})/rss/?$")
    private val userRssReplies = Regex("^/([A-Za-z0-9_]{1,30})/with_replies/rss/?$")
    private val userRssMedia = Regex("^/([A-Za-z0-9_]{1,30})/media/rss/?$")
    private val status = Regex("^/(?:i/)?status/(\\d+)/?$")
    private val list = Regex("^/i/lists/(\\d+)/?$")
    private val listRss = Regex("^/i/lists/(\\d+)/rss/?$")

    fun parse(path: String, query: Map<String, String> = emptyMap()): NitterInternalRoute {
        val p = path.trim().ifEmpty { "/" }.let { if (!it.startsWith("/")) "/$it" else it }
        if (p == "/") return NitterInternalRoute.Home

        userRssReplies.matchEntire(p)?.let { return NitterInternalRoute.UserRss(it.groupValues[1], RssKind.REPLIES) }
        userRssMedia.matchEntire(p)?.let { return NitterInternalRoute.UserRss(it.groupValues[1], RssKind.MEDIA) }
        userRss.matchEntire(p)?.let { return NitterInternalRoute.UserRss(it.groupValues[1], RssKind.TWEETS) }

        userReplies.matchEntire(p)?.let { return NitterInternalRoute.UserWithReplies(it.groupValues[1]) }
        userMedia.matchEntire(p)?.let { return NitterInternalRoute.UserMedia(it.groupValues[1]) }
        userMain.matchEntire(p)?.let { return NitterInternalRoute.UserTimeline(it.groupValues[1]) }

        status.matchEntire(p)?.let { return NitterInternalRoute.TweetStatus(it.groupValues[1]) }
        listRss.matchEntire(p)?.let { return NitterInternalRoute.ListRss(it.groupValues[1]) }
        list.matchEntire(p)?.let { return NitterInternalRoute.ListTimeline(it.groupValues[1]) }

        if (p.startsWith("/search/rss")) {
            val q = query["q"].orEmpty()
            return NitterInternalRoute.SearchRss(q)
        }
        if (p.startsWith("/search")) {
            val q = query["q"].orEmpty()
            val f = query["f"].orEmpty()
            val tweets = f != "users"
            return NitterInternalRoute.Search(q, tweets)
        }
        return NitterInternalRoute.Home
    }

    fun parseHttpUrl(url: String): Pair<String, Map<String, String>> {
        return try {
            val u = android.net.Uri.parse(url)
            val path = u.path.orEmpty().ifEmpty { "/" }
            val names = u.queryParameterNames
            val q = names.associateWith { n -> u.getQueryParameter(n).orEmpty() }
            path to q
        } catch (_: Exception) {
            "/" to emptyMap()
        }
    }
}
