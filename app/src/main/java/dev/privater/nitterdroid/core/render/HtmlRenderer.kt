package dev.privater.nitterdroid.core.render

import dev.privater.nitterdroid.core.model.Profile
import dev.privater.nitterdroid.core.model.Timeline
import dev.privater.nitterdroid.core.model.Tweet
import dev.privater.nitterdroid.core.model.User
import dev.privater.nitterdroid.core.media.MediaProxySigner
import dev.privater.nitterdroid.settings.DefaultMediaView
import dev.privater.nitterdroid.settings.GalleryColumnSize
import dev.privater.nitterdroid.settings.NitterDeviceSettings
import java.net.URI
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.util.Base64

// ported from nitter:src/views + prefs_impl.nim (HTML/CSS on-device)

object HtmlRenderer {

    /** Punto in cui la paginazione concatena nuovi tweet. */
    const val PAGINATION_MARKER = "<!--nitterdroid:pag-->"

    private val cursorCommentRegex = Regex("<!--nitterdroid:cursor:([A-Za-z0-9+/=]*)-->")

    /** Ripristina HTML pulito e cursore timeline (per cache [NitterResponseCache]). */
    fun stripCursorComment(html: String): Pair<String, String?> {
        val m = cursorCommentRegex.find(html) ?: return html to null
        val enc = m.groupValues[1]
        val clean = cursorCommentRegex.replace(html, "")
        if (enc.isEmpty()) return clean to null
        return try {
            clean to String(Base64.getDecoder().decode(enc), StandardCharsets.UTF_8)
        } catch (_: Exception) {
            clean to null
        }
    }

    fun injectCursorComment(html: String, cursor: String?): String {
        val cleaned = cursorCommentRegex.replace(html, "")
        val enc = if (cursor.isNullOrEmpty()) "" else Base64.getEncoder().encodeToString(cursor.toByteArray(StandardCharsets.UTF_8))
        val inj = "<!--nitterdroid:cursor:$enc-->"
        return when {
            cleaned.contains("</body>") -> cleaned.replace("</body>", "$inj</body>")
            cleaned.contains("</html>") -> cleaned.replace("</html>", "$inj</html>")
            else -> cleaned + inj
        }
    }

    fun appendBeforePaginationMarker(fullHtml: String, chunk: String): String =
        if (fullHtml.contains(PAGINATION_MARKER)) {
            fullHtml.replace(PAGINATION_MARKER, chunk + PAGINATION_MARKER)
        } else {
            fullHtml + chunk
        }

    fun renderTimelineHtml(timeline: Timeline, settings: NitterDeviceSettings): String =
        timeline.tweets.joinToString("") { renderTweet(it, settings) }

    private data class ThemeColors(
        val bg: String,
        val fg: String,
        val meta: String,
        val border: String,
        val accent: String,
        val navBg: String,
    )

    private fun themeColors(settings: NitterDeviceSettings): ThemeColors {
        val t = settings.theme.lowercase()
        return when {
            t.contains("mastodon") -> ThemeColors(
                bg = "#282c37",
                fg = "#d9e1e8",
                meta = "#606984",
                border = "#393f4f",
                accent = "#8c8dff",
                navBg = "#1f232b",
            )
            t.contains("twitter") || t.contains("black") -> ThemeColors(
                bg = "#000000",
                fg = "#e7e9ea",
                meta = "#71767b",
                border = "#2f3336",
                accent = "#1d9bf0",
                navBg = "#000000",
            )
            t.contains("light") -> ThemeColors(
                bg = "#ffffff",
                fg = "#0f1419",
                meta = "#536471",
                border = "#eff3f4",
                accent = "#1d9bf0",
                navBg = "#ffffff",
            )
            else -> ThemeColors(
                bg = "#0f1419",
                fg = "#e7e9ea",
                meta = "#71767b",
                border = "#2f3336",
                accent = "#1d9bf0",
                navBg = "#0f1419",
            )
        }
    }

    fun pageShell(
        title: String,
        inner: String,
        settings: NitterDeviceSettings,
        showInfiniteScrollHook: Boolean = false,
    ): String {
        val c = themeColors(settings)
        val stickyNav = if (settings.stickyNav) {
            "position:sticky;top:0;background:${c.navBg};z-index:10;padding:8px 0;border-bottom:1px solid ${c.border};"
        } else {
            ""
        }
        val bidi = if (settings.bidiSupport) "direction:rtl;" else ""
        val sq = if (settings.squareAvatars) "border-radius:4px;" else "border-radius:50%;"
        val profileSticky = if (settings.stickyProfile) {
            ".profile-head{position:sticky;top:${if (settings.stickyNav) "48px" else "0"};z-index:5;background:${c.bg};padding-bottom:8px;border-bottom:1px solid ${c.border};}"
        } else {
            ""
        }
        val gap = if (settings.compactGallery) "4px" else "8px"
        val hook = if (showInfiniteScrollHook && settings.infiniteScroll) {
            """
            <script>
            (function(){
              if(!window.NitterDroid||typeof window.NitterDroid.onNearEnd!=='function')return;
              var busy=false, timer;
              window.addEventListener('scroll',function(){
                if(busy)return;
                if(window.innerHeight+window.scrollY>=document.documentElement.scrollHeight-320){
                  busy=true;
                  clearTimeout(timer);
                  try{window.NitterDroid.onNearEnd();}catch(e){}
                  timer=setTimeout(function(){busy=false},1400);
                }
              },{passive:true});
            })();
            </script>
            """.trimIndent()
        } else {
            ""
        }
        return """
            <!DOCTYPE html>
            <html lang="en"><head>
            <meta charset="utf-8"/>
            <meta name="viewport" content="width=device-width,initial-scale=1"/>
            <title>${esc(title)}</title>
            <style>
              body{font-family:system-ui,sans-serif;margin:0;background:${c.bg};color:${c.fg};$bidi}
              a{color:${c.accent};}
              .nav{$stickyNav}
              .wrap{max-width:600px;margin:0 auto;padding:12px;}
              .tweet{border-bottom:1px solid ${c.border};padding:12px 0;}
              .meta{color:${c.meta};font-size:13px;}
              .stats span{margin-right:12px;}
              .avatar{width:48px;height:48px;$sq}
              .banner{width:100%;max-height:200px;object-fit:cover;${if (settings.hideBanner) "display:none;" else ""}}
              $profileSticky
              .gallery-${settings.gallerySize.name.lowercase()}{display:grid;gap:$gap;grid-template-columns:${galleryCols(settings)};}
              .media-timeline{display:flex;flex-direction:column;gap:$gap;margin-top:8px;}
              .media-timeline img,.media-timeline video{max-width:100%;border-radius:8px;}
              .media-grid{display:grid;gap:$gap;grid-template-columns:${galleryCols(settings)};margin-top:8px;}
              .media-grid img,.media-grid video{width:100%;border-radius:6px;object-fit:cover;aspect-ratio:1;}
              .media-gallery{display:flex;flex-wrap:wrap;gap:6px;margin-top:8px;}
              .media-gallery a img{max-height:120px;width:auto;border-radius:4px;}
              .cn{margin-top:8px;padding:8px;border-left:3px solid ${c.accent};background:${c.border}33;font-size:14px;}
            </style>
            </head><body><div class="wrap">$inner</div>$hook</body></html>
        """.trimIndent()
    }

    private fun galleryCols(settings: NitterDeviceSettings): String = when (settings.gallerySize) {
        GalleryColumnSize.Small -> "repeat(3,1fr)"
        GalleryColumnSize.Medium -> "repeat(2,1fr)"
        GalleryColumnSize.Large -> "1fr"
    }

    fun renderProfile(profile: Profile, settings: NitterDeviceSettings, extraNav: String): String {
        val u = profile.user
        val banner = if (!settings.hideBanner && u.bannerUrl.isNotEmpty()) {
            """<img class="banner" src="${esc(rewriteExternalUrl(u.bannerUrl, settings))}" alt=""/>"""
        } else {
            ""
        }
        val avatar = if (u.profileImageUrl.isNotEmpty()) {
            """<img class="avatar" src="${esc(rewriteExternalUrl(u.profileImageUrl, settings))}" alt=""/>"""
        } else {
            ""
        }
        val stats = if (settings.hideTweetStats) "" else {
            """<p class="meta stats"><span>Following ${u.following}</span><span>Followers ${u.followers}</span><span>Posts ${u.tweetCount}</span></p>"""
        }
        val bio = esc(u.bio).replace("\n", "<br/>")
        val pinned = if (settings.hidePins || profile.pinned == null) "" else {
            """<h3>Pinned</h3>${renderTweet(profile.pinned!!, settings)}"""
        }
        val hasMore = profile.tweets.bottomCursor != null
        val tlBlock = renderTimelineHtml(profile.tweets, settings) + PAGINATION_MARKER
        val headOpen = """<div class="profile-head">"""
        val headClose = """</div>"""
        val body = """
            $banner
            $headOpen
            <div class="nav">$extraNav</div>
            <h1>${esc(u.fullName)} <span class="meta">@${esc(u.username)}</span></h1>
            $avatar
            <p>$bio</p>
            $stats
            $headClose
            $pinned
            <h3>Timeline</h3>
            $tlBlock
        """.trimIndent()
        return pageShell(
            "${settings.title} — @${u.username}",
            body,
            settings,
            showInfiniteScrollHook = hasMore && settings.infiniteScroll,
        )
    }

    fun renderTimelinePage(
        title: String,
        timeline: Timeline,
        settings: NitterDeviceSettings,
        nav: String,
    ): String {
        val hasMore = timeline.bottomCursor != null
        val inner = """<div class="nav">$nav</div><h1>${esc(title)}</h1>${renderTimelineHtml(timeline, settings)}$PAGINATION_MARKER"""
        return pageShell(title, inner, settings, showInfiniteScrollHook = hasMore && settings.infiniteScroll)
    }

    fun renderSearchTweets(query: String, timeline: Timeline, settings: NitterDeviceSettings): String {
        val hasMore = timeline.bottomCursor != null
        val rss = if (settings.enableRSS && settings.enableRSSSearch) {
            val qe = URLEncoder.encode(query, StandardCharsets.UTF_8.name())
            """ <a href="https://nitterdroid.local/search/rss?q=$qe">RSS</a>"""
        } else ""
        val inner = """<h1>Search: ${esc(query)}$rss</h1>${renderTimelineHtml(timeline, settings)}$PAGINATION_MARKER"""
        return pageShell("Search", inner, settings, showInfiniteScrollHook = hasMore && settings.infiniteScroll)
    }

    fun renderSearchUsers(query: String, users: List<User>, settings: NitterDeviceSettings): String {
        val links = users.joinToString("") { user ->
            """<p><a href="https://nitterdroid.local/${esc(user.username)}">${esc(user.fullName)} @${esc(user.username)}</a></p>"""
        }
        val inner = """<h1>People: ${esc(query)}</h1>$links"""
        return pageShell("Search people", inner, settings)
    }

    fun renderTweetPage(tweet: Tweet, settings: NitterDeviceSettings, threadHtml: String): String {
        val inner = renderTweet(tweet, settings) + threadHtml
        return pageShell("Tweet ${tweet.id}", inner, settings)
    }

    private fun renderTweet(t: Tweet, settings: NitterDeviceSettings): String {
        val replies = if (settings.hideReplies) "" else """<span>Replies ${t.replyCount}</span>"""
        val rt = if (settings.hideTweetStats) "" else """<span>RT ${t.retweetCount}</span>"""
        val likes = if (settings.hideTweetStats) "" else """<span>Likes ${t.likeCount}</span>"""
        val who = t.user?.let { "@${it.username}" } ?: ""
        val note = if (!settings.hideCommunityNotes && !t.communityNote.isNullOrBlank()) {
            """<aside class="cn">${esc(t.communityNote!!).replace("\n", "<br/>")}</aside>"""
        } else {
            ""
        }
        val media = renderTweetMedia(t, settings)
        return """
            <article class="tweet">
              <div class="meta">$who · ${esc(t.createdAt)}</div>
              <p>${esc(t.text).replace("\n", "<br/>")}</p>
              $media
              $note
              <div class="meta stats">$replies $rt $likes</div>
            </article>
        """.trimIndent()
    }

    private fun renderTweetMedia(t: Tweet, settings: NitterDeviceSettings): String {
        if (t.mediaPhotoUrls.isEmpty() && t.mediaVideoMp4Urls.isEmpty()) return ""
        val photos = t.mediaPhotoUrls.map { rewriteExternalUrl(it, settings) }
        val videos = t.mediaVideoMp4Urls.map { rewriteExternalUrl(it, settings) }

        val imgTags = { urls: List<String> ->
            urls.joinToString("") { u -> """<img src="${esc(u)}" alt="" loading="lazy"/>""" }
        }
        val videoTags = { urls: List<String> ->
            if (!settings.mp4Playback) {
                urls.joinToString("") { u ->
                    """<p><a href="${esc(u)}">Video / GIF</a></p>"""
                }
            } else {
                val autoplay = t.hasAnimatedGif && settings.autoplayGifs
                val muted = settings.muteVideos || autoplay
                urls.joinToString("") { u ->
                    val hlsAttr = if (settings.hlsPlayback) " data-hls=\"1\"" else ""
                    """<video src="${esc(u)}" controls playsinline$hlsAttr ${if (muted) "muted" else ""} ${if (autoplay) "autoplay loop" else ""} style="max-width:100%;border-radius:8px;"></video>"""
                }
            }
        }

        return when (settings.defaultMediaView) {
            DefaultMediaView.Timeline -> {
                """<div class="media-timeline">${imgTags(photos)}${videoTags(videos)}</div>"""
            }
            DefaultMediaView.Grid -> {
                """<div class="media-grid">${imgTags(photos)}${videoTags(videos)}</div>"""
            }
            DefaultMediaView.Gallery -> {
                val status = esc(t.id)
                val thumbs = photos.joinToString("") { u ->
                    """<a href="https://nitterdroid.local/i/status/$status"><img src="${esc(u)}" alt=""/></a>"""
                } + if (settings.mp4Playback) videoTags(videos) else ""
                """<div class="media-gallery">$thumbs</div>"""
            }
        }
    }

    fun rewriteExternalUrl(url: String, settings: NitterDeviceSettings): String {
        var u = url
        u = replaceHost(u, "twitter.com", settings.replaceTwitter)
        u = replaceHost(u, "x.com", settings.replaceTwitter)
        u = replaceHost(u, "www.youtube.com", settings.replaceYouTube)
        u = replaceHost(u, "youtube.com", settings.replaceYouTube)
        u = replaceHost(u, "www.reddit.com", settings.replaceReddit)
        u = replaceHost(u, "reddit.com", settings.replaceReddit)
        if ((u.contains("pbs.twimg.com") || u.contains("video.twimg.com")) && settings.proxyVideos) {
            return MediaProxySigner.proxiedMediaHref(u, settings)
        }
        return u
    }

    private fun replaceHost(url: String, host: String, replacement: String): String {
        val r = replacement.trim()
        if (r.isEmpty()) return url
        return try {
            val uri = URI(url)
            if (uri.host.equals(host, true) || uri.host.equals("www.$host", true)) {
                val scheme = uri.scheme ?: "https"
                val path = uri.rawPath.orEmpty() + if (uri.rawQuery != null) "?${uri.rawQuery}" else ""
                "$scheme://$r$path"
            } else {
                url
            }
        } catch (_: Exception) {
            url
        }
    }

    private fun esc(s: String): String = s
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
}
