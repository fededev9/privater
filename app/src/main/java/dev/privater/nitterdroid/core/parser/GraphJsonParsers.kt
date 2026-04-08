package dev.privater.nitterdroid.core.parser

import dev.privater.nitterdroid.core.model.Profile
import dev.privater.nitterdroid.core.model.Timeline
import dev.privater.nitterdroid.core.model.Tweet
import dev.privater.nitterdroid.core.model.TwitterList
import dev.privater.nitterdroid.core.model.User
import org.json.JSONArray
import org.json.JSONObject

// ported from nitter:src/parser.nim (parseGraphUser, parseGraphTimeline — simplified)

object GraphJsonParsers {

    fun parseGraphUser(body: String): User? {
        val root = JSONObject(body)
        var u = root.o("data", "user_result", "result")
            ?: root.o("data", "user_results", "result")
        if (u == null && root.has("legacy") && root.has("rest_id")) {
            u = root
        }
        if (u == null) return null
        val legacy = u.optJSONObject("legacy")
        val core = u.optJSONObject("core")
        val restId = u.optString("rest_id", legacy?.optString("id_str").orEmpty())
        val username = legacy?.optString("screen_name")
            .orEmpty()
            .ifEmpty { core?.optString("screen_name").orEmpty() }
        val name = legacy?.optString("name")
            .orEmpty()
            .ifEmpty { core?.optString("name").orEmpty() }
        val bio = legacy?.optString("description").orEmpty()
        var pic = legacy?.optString("profile_image_url_https").orEmpty()
            .replace("_normal", "")
        if (pic.isEmpty()) {
            pic = u.optJSONObject("avatar")?.optString("image_url").orEmpty().replace("_normal", "")
        }
        return User(
            id = restId,
            username = username,
            fullName = name,
            bio = bio,
            profileImageUrl = pic,
            bannerUrl = legacy?.optString("profile_banner_url").orEmpty(),
            followers = legacy?.optInt("followers_count") ?: 0,
            following = legacy?.optInt("friends_count") ?: 0,
            tweetCount = legacy?.optInt("statuses_count") ?: 0,
        )
    }

    fun parseGraphTimeline(body: String, afterCursor: String = ""): Profile? {
        val root = JSONObject(body)
        val user = parseGraphUser(body) ?: userFromTimelineEnvelope(root)
        val instructions = timelineInstructions(root) ?: return user?.let { Profile(it, Timeline()) }
        val tweets = mutableListOf<Tweet>()
        var bottom: String? = null
        var pinned: Tweet? = null
        for (i in 0 until instructions.length()) {
            val inst = instructions.optJSONObject(i) ?: continue
            val typ = inst.optString("__typename", inst.optString("type", ""))
            if (typ == "TimelinePinEntry") {
                val entry = inst.optJSONObject("entry")
                pinned = entry?.let { extractTweetsFromEntry(it) }?.firstOrNull()
                continue
            }
            if (inst.has("moduleItems")) {
                val items = inst.optJSONArray("moduleItems") ?: continue
                for (j in 0 until items.length()) {
                    val item = items.optJSONObject(j) ?: continue
                    val tr = item.o("item", "itemContent", "tweet_results", "result")
                        ?: item.o("item", "itemContent", "tweetResult", "result")
                    parseGraphTweet(tr ?: continue)?.let { tweets.add(it) }
                }
                continue
            }
            if (!inst.has("entries")) continue
            val entries = inst.optJSONArray("entries") ?: continue
            for (j in 0 until entries.length()) {
                val e = entries.optJSONObject(j) ?: continue
                val entryId = e.optString("entryId", "")
                if (entryId.startsWith("cursor-bottom")) {
                    bottom = e.o("content")?.optString("value")
                        ?: e.o("content", "content")?.optString("value")
                }
                if (entryId.startsWith("tweet") || entryId.startsWith("profile-grid")) {
                    tweets.addAll(extractTweetsFromEntry(e))
                }
            }
        }
        val tl = Timeline(
            tweets = tweets,
            bottomCursor = bottom,
            beginning = afterCursor.isEmpty(),
        )
        val u = user ?: User(username = "?")
        return Profile(user = u, tweets = tl, pinned = pinned)
    }

    private fun userFromTimelineEnvelope(root: JSONObject): User? {
        val u = root.o("data", "user", "result") ?: return null
        val wrap = JSONObject()
            .put("data", JSONObject().put("user_result", JSONObject().put("result", u)))
        return parseGraphUser(wrap.toString())
    }

    private fun timelineInstructions(root: JSONObject): JSONArray? =
        root.jsonArrayAt("data", "list", "timeline_response", "timeline", "instructions")
            ?: root.jsonArrayAt("data", "user", "result", "timeline", "timeline", "instructions")
            ?: root.jsonArrayAt("data", "user_result", "result", "timeline_response", "timeline", "instructions")

    private fun extractTweetsFromEntry(e: JSONObject): List<Tweet> {
        val out = mutableListOf<Tweet>()
        val content = e.optJSONObject("content") ?: return out
        val direct = content.o("itemContent", "tweet_results", "result")
            ?: content.o("itemContent", "tweetResult", "result")
        if (direct != null) {
            parseGraphTweet(direct)?.let { out.add(it) }
            return out
        }
        val items = content.optJSONArray("items") ?: return out
        for (i in 0 until items.length()) {
            val item = items.optJSONObject(i) ?: continue
            val tr = item.o("item", "itemContent", "tweet_results", "result")
                ?: item.o("item", "itemContent", "tweetResult", "result")
            parseGraphTweet(tr ?: continue)?.let { out.add(it) }
        }
        return out
    }

    fun parseGraphTweet(tweetObj: JSONObject): Tweet? {
        val legacy = tweetObj.optJSONObject("legacy") ?: return null
        val id = tweetObj.optString("rest_id", legacy.optString("id_str"))
        val text = legacy.optString("full_text", legacy.optString("text"))
        val created = legacy.optString("created_at")
        val user = tweetObj.optJSONObject("core")?.let { core ->
            User(
                username = core.optString("screen_name"),
                fullName = core.optString("name"),
            )
        }
        val mx = parseExtendedMedia(legacy)
        val note = parseCommunityNote(tweetObj)
        return Tweet(
            id = id,
            text = text,
            createdAt = created,
            user = user,
            replyCount = legacy.optInt("reply_count"),
            retweetCount = legacy.optInt("retweet_count"),
            likeCount = legacy.optInt("favorite_count"),
            mediaPhotoUrls = mx.photos,
            mediaVideoMp4Urls = mx.mp4s,
            hasAnimatedGif = mx.hasGif,
            communityNote = note,
        )
    }

    private data class MediaExtract(
        val photos: List<String>,
        val mp4s: List<String>,
        val hasGif: Boolean,
    )

    private fun parseExtendedMedia(legacy: JSONObject): MediaExtract {
        val photos = mutableListOf<String>()
        val mp4s = mutableListOf<String>()
        var hasGif = false
        val ext = legacy.optJSONObject("extended_entities") ?: return MediaExtract(photos, mp4s, false)
        val arr = ext.optJSONArray("media") ?: return MediaExtract(photos, mp4s, false)
        for (i in 0 until arr.length()) {
            val m = arr.optJSONObject(i) ?: continue
            when (m.optString("type")) {
                "photo" -> m.optString("media_url_https").takeIf { it.isNotEmpty() }?.let { photos.add(it) }
                "animated_gif" -> {
                    hasGif = true
                    val u = bestMp4FromMedia(m) ?: m.optString("media_url_https")
                    if (u.isNotEmpty()) mp4s.add(u)
                }
                "video" -> bestMp4FromMedia(m)?.let { mp4s.add(it) }
            }
        }
        return MediaExtract(photos, mp4s, hasGif)
    }

    private fun bestMp4FromMedia(m: JSONObject): String? {
        val vi = m.optJSONObject("video_info") ?: return null
        val vars = vi.optJSONArray("variants") ?: return null
        var best: String? = null
        var bitr = -1
        for (i in 0 until vars.length()) {
            val v = vars.optJSONObject(i) ?: continue
            if (v.optString("content_type") != "video/mp4") continue
            val u = v.optString("url")
            val br = v.optInt("bitrate")
            if (u.isNotEmpty() && br >= bitr) {
                best = u
                bitr = br
            }
        }
        return best
    }

    private fun parseCommunityNote(tweetObj: JSONObject): String? {
        val noteRoot = tweetObj.optJSONObject("note_tweet") ?: return null
        val r = noteRoot.optJSONObject("note_tweet_results")?.optJSONObject("result") ?: return null
        val le = r.optJSONObject("legacy")
        val t = le?.optString("full_text").orEmpty().ifEmpty { r.optString("text") }
        return t.takeIf { it.isNotEmpty() }
    }

    fun parseSearchTweets(body: String): Timeline {
        val root = JSONObject(body)
        val instructions = root.jsonArrayAt("data", "search", "timeline_response", "timeline", "instructions")
            ?: root.jsonArrayAt("data", "search_by_raw_query", "search_timeline", "timeline", "instructions")
            ?: return Timeline()
        val tweets = mutableListOf<Tweet>()
        var bottom: String? = null
        for (i in 0 until instructions.length()) {
            val inst = instructions.optJSONObject(i) ?: continue
            val entries = inst.optJSONArray("entries") ?: continue
            for (j in 0 until entries.length()) {
                val e = entries.optJSONObject(j) ?: continue
                val id = e.optString("entryId", "")
                if (id.startsWith("tweet")) {
                    tweets.addAll(extractTweetsFromEntry(e))
                }
                if (id.startsWith("cursor-bottom")) {
                    bottom = e.o("content")?.optString("value")
                }
            }
        }
        return Timeline(tweets = tweets, bottomCursor = bottom)
    }

    fun parseSearchUsers(body: String): List<User> {
        val root = JSONObject(body)
        val instructions = root.jsonArrayAt("data", "search", "timeline_response", "timeline", "instructions")
            ?: root.jsonArrayAt("data", "search_by_raw_query", "search_timeline", "timeline", "instructions")
            ?: return emptyList()
        val users = mutableListOf<User>()
        for (i in 0 until instructions.length()) {
            val inst = instructions.optJSONObject(i) ?: continue
            val entries = inst.optJSONArray("entries") ?: continue
            for (j in 0 until entries.length()) {
                val e = entries.optJSONObject(j) ?: continue
                if (!e.optString("entryId", "").startsWith("user")) continue
                val item = e.o("content", "itemContent") ?: continue
                val fake = JSONObject()
                    .put("data", JSONObject().put("user_result", JSONObject().put("result", item)))
                parseGraphUser(fake.toString())?.let { users.add(it) }
            }
        }
        return users
    }

    fun parseTweetResult(body: String): Tweet? {
        val root = JSONObject(body)
        val tweet = root.o("data", "tweet_result", "result") ?: return null
        return parseGraphTweet(tweet)
    }

    fun parseListJson(body: String): TwitterList {
        val root = JSONObject(body)
        var list = root.o("data", "user_by_screen_name", "list")
        if (list == null) list = root.o("data", "list")
        if (list == null) return TwitterList()
        return TwitterList(
            id = list.optString("id_str"),
            name = list.optString("name"),
            memberCount = list.optInt("member_count"),
            description = list.optString("description"),
        )
    }
}
