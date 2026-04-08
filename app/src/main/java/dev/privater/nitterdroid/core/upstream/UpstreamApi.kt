package dev.privater.nitterdroid.core.upstream

import dev.privater.nitterdroid.core.http.GraphConstants
import dev.privater.nitterdroid.core.http.NitterGraphClient
import dev.privater.nitterdroid.core.model.Profile
import dev.privater.nitterdroid.core.model.Timeline
import dev.privater.nitterdroid.core.model.TwitterList
import dev.privater.nitterdroid.core.model.User
import dev.privater.nitterdroid.core.parser.GraphJsonParsers
import dev.privater.nitterdroid.core.session.NitterSession
import dev.privater.nitterdroid.core.session.SessionPool
import dev.privater.nitterdroid.settings.NitterDeviceSettings
import okhttp3.OkHttpClient
import org.json.JSONObject

// ported from nitter:src/api.nim

class UpstreamApi(
    private val graph: NitterGraphClient,
    private val http: OkHttpClient,
    private val pool: SessionPool,
) {

    suspend fun getUserByScreenName(screen: String, settings: NitterDeviceSettings): User? =
        pool.withSession { session ->
            val endpoint = if (session.isCookie) GraphConstants.GRAPH_USER else GraphConstants.GRAPH_USER_V2
            val vars = if (session.isCookie) {
                """{"screen_name":"${screen.jsonEsc()}","withGrokTranslatedBio":false}"""
            } else {
                """{"screen_name":"${screen.jsonEsc()}"}"""
            }
            val ft = if (session.isCookie) GraphConstants.TWEET_DETAIL_FIELD_TOGGLES else null
            val body = graph.getJson(http, session, endpoint, vars, ft, settings)
            GraphJsonParsers.parseGraphUser(body)
        }

    suspend fun getProfileWithTimeline(
        screen: String,
        kind: TimelineKind,
        cursor: String?,
        settings: NitterDeviceSettings,
    ): Profile? {
        val user = getUserByScreenName(screen, settings) ?: return null
        val uid = user.id.ifEmpty { return null }
        return getProfileTimelineForUserId(uid, kind, cursor, settings, user)
    }

    suspend fun getProfileTimelineForUserId(
        userId: String,
        kind: TimelineKind,
        cursor: String?,
        settings: NitterDeviceSettings,
        user: User? = null,
    ): Profile? = pool.withSession { session ->
        val (endpoint, vars, ft) = timelineTriple(userId, kind, cursor, session)
        val body = graph.getJson(http, session, endpoint, vars, ft, settings)
        val prof = GraphJsonParsers.parseGraphTimeline(body, cursor.orEmpty())
        when {
            user != null && prof != null -> prof.copy(user = user)
            user != null -> Profile(user, prof?.tweets ?: dev.privater.nitterdroid.core.model.Timeline())
            else -> prof
        }
    }

    private fun timelineTriple(
        userId: String,
        kind: TimelineKind,
        cursor: String?,
        session: NitterSession,
    ): Triple<String, String, String?> =
        when (kind) {
            TimelineKind.TWEETS -> Triple(
                GraphConstants.GRAPH_USER_TWEETS_V2,
                GraphConstants.restIdVars(userId, cursor, 20),
                null,
            )
            TimelineKind.REPLIES ->
                if (session.isCookie) {
                    Triple(
                        GraphConstants.GRAPH_USER_TWEETS_AND_REPLIES,
                        GraphConstants.userTweetsAndRepliesVars(userId, cursor),
                        GraphConstants.USER_TWEETS_FIELD_TOGGLES,
                    )
                } else {
                    Triple(
                        GraphConstants.GRAPH_USER_TWEETS_AND_REPLIES_V2,
                        GraphConstants.restIdVars(userId, cursor, 20),
                        null,
                    )
                }
            TimelineKind.MEDIA ->
                if (session.isCookie) {
                    Triple(
                        GraphConstants.GRAPH_USER_MEDIA,
                        GraphConstants.userMediaVars(userId, cursor, 100),
                        null,
                    )
                } else {
                    Triple(
                        GraphConstants.GRAPH_USER_MEDIA_V2,
                        GraphConstants.restIdVars(userId, cursor, 100),
                        null,
                    )
                }
        }

    suspend fun getTweetConversation(tweetId: String, cursor: String?, settings: NitterDeviceSettings): String =
        pool.withSession { session ->
            val vars = GraphConstants.tweetVars(tweetId, cursor)
            graph.getJson(http, session, GraphConstants.GRAPH_TWEET, vars, null, settings)
        }

    suspend fun getTweetById(tweetId: String, settings: NitterDeviceSettings): String =
        pool.withSession { session ->
            val vars = """{"rest_id":"${tweetId.jsonEsc()}"}"""
            graph.getJson(http, session, GraphConstants.GRAPH_TWEET_RESULT, vars, null, settings)
        }

    suspend fun searchTweets(query: String, cursor: String?, settings: NitterDeviceSettings): Timeline =
        pool.withSession { session ->
            val variables = JSONObject()
                .put("rawQuery", query)
                .put("query_source", "typedQuery")
                .put("count", 20)
                .put("product", "Latest")
                .put("withDownvotePerspective", false)
                .put("withReactionsMetadata", false)
                .put("withReactionsPerspective", false)
            if (!cursor.isNullOrEmpty()) variables.put("cursor", cursor)
            val body = graph.getJson(http, session, GraphConstants.GRAPH_SEARCH, variables.toString(), null, settings)
            GraphJsonParsers.parseSearchTweets(body)
        }

    suspend fun searchUsers(query: String, cursor: String?, settings: NitterDeviceSettings): List<User> =
        pool.withSession { session ->
            val variables = JSONObject()
                .put("rawQuery", query)
                .put("query_source", "typedQuery")
                .put("count", 20)
                .put("product", "People")
                .put("withDownvotePerspective", false)
                .put("withReactionsMetadata", false)
                .put("withReactionsPerspective", false)
            if (!cursor.isNullOrEmpty()) variables.put("cursor", cursor)
            val body = graph.getJson(http, session, GraphConstants.GRAPH_SEARCH, variables.toString(), null, settings)
            GraphJsonParsers.parseSearchUsers(body)
        }

    suspend fun getList(listId: String, settings: NitterDeviceSettings): TwitterList =
        pool.withSession { session ->
            val vars = """{"listId":"${listId.jsonEsc()}"}"""
            val body = graph.getJson(http, session, GraphConstants.GRAPH_LIST_BY_ID, vars, null, settings)
            GraphJsonParsers.parseListJson(body)
        }

    suspend fun getListTweets(listId: String, cursor: String?, settings: NitterDeviceSettings): Timeline =
        pool.withSession { session ->
            val vars = GraphConstants.restIdVars(listId, cursor, 20)
            val body = graph.getJson(http, session, GraphConstants.GRAPH_LIST_TWEETS, vars, null, settings)
            GraphJsonParsers.parseGraphTimeline(body, cursor.orEmpty())?.tweets ?: Timeline()
        }

    private fun String.jsonEsc(): String = replace("\\", "\\\\").replace("\"", "\\\"")
}
