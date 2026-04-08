package dev.privater.nitterdroid.core.rss

import dev.privater.nitterdroid.core.model.Profile
import dev.privater.nitterdroid.core.model.Timeline
import dev.privater.nitterdroid.core.model.Tweet
import dev.privater.nitterdroid.settings.NitterDeviceSettings
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

// ported from nitter RSS routes (subset)

object RssFeedBuilder {

    fun buildUserTweetsRss(
        profile: Profile,
        settings: NitterDeviceSettings,
        feedPath: String,
    ): String {
        val scheme = if (settings.useHttpsForGeneratedLinks) "https" else "http"
        val host = settings.hostname.ifEmpty { "nitterdroid.local" }
        val link = "$scheme://$host$feedPath"
        val title = "${settings.title} / @${profile.user.username}"
        val items = (profile.tweets.tweets).joinToString("\n") { itemRss(it, profile.user.username, settings) }
        return rssDocument(title, link, profile.user.bio, items)
    }

    fun buildFromTimeline(title: String, link: String, description: String, timeline: Timeline, settings: NitterDeviceSettings): String {
        val items = timeline.tweets.joinToString("\n") { itemRss(it, it.user?.username ?: "user", settings) }
        return rssDocument(title, link, description, items)
    }

    private fun itemRss(t: Tweet, screen: String, settings: NitterDeviceSettings): String {
        val guid = "https://x.com/$screen/status/${t.id}"
        val pub = escape(rfc822Date(t.createdAt))
        val desc = escape(t.text)
        return """
            <item>
              <title>${escape(t.text.take(80))}</title>
              <link>$guid</link>
              <guid>$guid</guid>
              <pubDate>$pub</pubDate>
              <description>$desc</description>
            </item>
        """.trimIndent()
    }

    private fun rssDocument(title: String, link: String, desc: String, items: String): String =
        """
        <?xml version="1.0" encoding="UTF-8"?>
        <rss version="2.0">
          <channel>
            <title>${escape(title)}</title>
            <link>${escape(link)}</link>
            <description>${escape(desc)}</description>
            $items
          </channel>
        </rss>
        """.trimIndent()

    private fun escape(s: String): String = s
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")

    private fun rfc822Date(createdAt: String): String {
        if (createdAt.isEmpty()) {
            val fmt = SimpleDateFormat("EEE, dd MMM yyyy HH:mm:ss Z", Locale.US)
            fmt.timeZone = TimeZone.getTimeZone("GMT")
            return fmt.format(Date())
        }
        return try {
            val src = SimpleDateFormat("EEE MMM dd HH:mm:ss Z yyyy", Locale.US)
            val d = src.parse(createdAt) ?: Date()
            val fmt = SimpleDateFormat("EEE, dd MMM yyyy HH:mm:ss Z", Locale.US)
            fmt.timeZone = TimeZone.getTimeZone("GMT")
            fmt.format(d)
        } catch (_: Exception) {
            createdAt
        }
    }
}
