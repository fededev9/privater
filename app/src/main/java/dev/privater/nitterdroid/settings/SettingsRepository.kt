package dev.privater.nitterdroid.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "nitter_device_settings")

class SettingsRepository(private val context: Context) {

    val settings: Flow<NitterDeviceSettings> = context.dataStore.data.map { p ->
        NitterDeviceSettings(
            hostname = p[K.hostname] ?: NitterDeviceSettings().hostname,
            title = p[K.title] ?: NitterDeviceSettings().title,
            useHttpsForGeneratedLinks = p[K.useHttpsForGeneratedLinks] ?: true,
            listMinutes = p[K.listMinutes] ?: 240,
            rssMinutes = p[K.rssMinutes] ?: 10,
            hmacKey = p[K.hmacKey] ?: "",
            base64Media = p[K.base64Media] ?: false,
            enableRSS = p[K.enableRSS] ?: true,
            enableRSSUserTweets = p[K.enableRSSUserTweets] ?: true,
            enableRSSUserReplies = p[K.enableRSSUserReplies] ?: true,
            enableRSSUserMedia = p[K.enableRSSUserMedia] ?: true,
            enableRSSSearch = p[K.enableRSSSearch] ?: true,
            enableRSSList = p[K.enableRSSList] ?: true,
            enableDebug = p[K.enableDebug] ?: false,
            proxy = p[K.proxy] ?: "",
            proxyAuth = p[K.proxyAuth] ?: "",
            apiProxy = p[K.apiProxy] ?: "",
            wireGuardConfig = p[K.wireGuardConfig] ?: "",
            wireGuardConfigsByAccountJson = p[K.wireGuardConfigsByAccountJson] ?: "",
            disableTid = p[K.disableTid] ?: false,
            maxConcurrentReqs = p[K.maxConcurrentReqs] ?: 2,
            maxRetries = p[K.maxRetries] ?: 1,
            retryDelayMs = p[K.retryDelayMs] ?: 150L,
            theme = p[K.theme] ?: "Nitter",
            infiniteScroll = p[K.infiniteScroll] ?: false,
            stickyProfile = p[K.stickyProfile] ?: true,
            stickyNav = p[K.stickyNav] ?: true,
            bidiSupport = p[K.bidiSupport] ?: false,
            hideTweetStats = p[K.hideTweetStats] ?: false,
            hideBanner = p[K.hideBanner] ?: false,
            hidePins = p[K.hidePins] ?: false,
            hideReplies = p[K.hideReplies] ?: false,
            hideCommunityNotes = p[K.hideCommunityNotes] ?: false,
            squareAvatars = p[K.squareAvatars] ?: false,
            mp4Playback = p[K.mp4Playback] ?: true,
            hlsPlayback = p[K.hlsPlayback] ?: false,
            proxyVideos = p[K.proxyVideos] ?: true,
            muteVideos = p[K.muteVideos] ?: false,
            autoplayGifs = p[K.autoplayGifs] ?: true,
            compactGallery = p[K.compactGallery] ?: false,
            gallerySize = gallerySizeFrom(p[K.gallerySize]),
            defaultMediaView = mediaViewFrom(p[K.defaultMediaView]),
            replaceTwitter = p[K.replaceTwitter] ?: "",
            replaceYouTube = p[K.replaceYouTube] ?: "",
            replaceReddit = p[K.replaceReddit] ?: "",
            activeAccountScreenName = p[K.activeAccountScreenName] ?: "",
            sessionPoolFallbackAll = p[K.sessionPoolFallbackAll] ?: false,
            primaryScreenName = p[K.primaryScreenName] ?: "",
            xOnboardingCompleted = p[K.xOnboardingCompleted] ?: false,
            verificationApiBaseUrl = p[K.verificationApiBaseUrl] ?: "",
            verificationMailboxId = p[K.verificationMailboxId] ?: "",
            verificationMailboxSecret = p[K.verificationMailboxSecret] ?: "",
            verificationAliasEmail = p[K.verificationAliasEmail] ?: "",
            onboardingConsentAccepted = p[K.onboardingConsentAccepted] ?: false,
        )
    }

    /** Migrazione: copia [NitterDeviceSettings.primaryScreenName] in active se quest'ultimo e' vuoto. */
    suspend fun migrateActiveAccountFromPrimaryIfNeeded() {
        context.dataStore.edit { prefs ->
            val active = prefs[K.activeAccountScreenName] ?: ""
            val primary = prefs[K.primaryScreenName] ?: ""
            if (active.isBlank() && primary.isNotBlank()) {
                prefs[K.activeAccountScreenName] = primary.trim().removePrefix("@")
            }
        }
    }

    suspend fun update(transform: (NitterDeviceSettings) -> NitterDeviceSettings) {
        context.dataStore.edit { prefs ->
            val cur = run {
                val p = prefs
                NitterDeviceSettings(
                    hostname = p[K.hostname] ?: NitterDeviceSettings().hostname,
                    title = p[K.title] ?: NitterDeviceSettings().title,
                    useHttpsForGeneratedLinks = p[K.useHttpsForGeneratedLinks] ?: true,
                    listMinutes = p[K.listMinutes] ?: 240,
                    rssMinutes = p[K.rssMinutes] ?: 10,
                    hmacKey = p[K.hmacKey] ?: "",
                    base64Media = p[K.base64Media] ?: false,
                    enableRSS = p[K.enableRSS] ?: true,
                    enableRSSUserTweets = p[K.enableRSSUserTweets] ?: true,
                    enableRSSUserReplies = p[K.enableRSSUserReplies] ?: true,
                    enableRSSUserMedia = p[K.enableRSSUserMedia] ?: true,
                    enableRSSSearch = p[K.enableRSSSearch] ?: true,
                    enableRSSList = p[K.enableRSSList] ?: true,
                    enableDebug = p[K.enableDebug] ?: false,
                    proxy = p[K.proxy] ?: "",
                    proxyAuth = p[K.proxyAuth] ?: "",
                    apiProxy = p[K.apiProxy] ?: "",
                    wireGuardConfig = p[K.wireGuardConfig] ?: "",
                    wireGuardConfigsByAccountJson = p[K.wireGuardConfigsByAccountJson] ?: "",
                    disableTid = p[K.disableTid] ?: false,
                    maxConcurrentReqs = p[K.maxConcurrentReqs] ?: 2,
                    maxRetries = p[K.maxRetries] ?: 1,
                    retryDelayMs = p[K.retryDelayMs] ?: 150L,
                    theme = p[K.theme] ?: "Nitter",
                    infiniteScroll = p[K.infiniteScroll] ?: false,
                    stickyProfile = p[K.stickyProfile] ?: true,
                    stickyNav = p[K.stickyNav] ?: true,
                    bidiSupport = p[K.bidiSupport] ?: false,
                    hideTweetStats = p[K.hideTweetStats] ?: false,
                    hideBanner = p[K.hideBanner] ?: false,
                    hidePins = p[K.hidePins] ?: false,
                    hideReplies = p[K.hideReplies] ?: false,
                    hideCommunityNotes = p[K.hideCommunityNotes] ?: false,
                    squareAvatars = p[K.squareAvatars] ?: false,
                    mp4Playback = p[K.mp4Playback] ?: true,
                    hlsPlayback = p[K.hlsPlayback] ?: false,
                    proxyVideos = p[K.proxyVideos] ?: true,
                    muteVideos = p[K.muteVideos] ?: false,
                    autoplayGifs = p[K.autoplayGifs] ?: true,
                    compactGallery = p[K.compactGallery] ?: false,
                    gallerySize = gallerySizeFrom(p[K.gallerySize]),
                    defaultMediaView = mediaViewFrom(p[K.defaultMediaView]),
                    replaceTwitter = p[K.replaceTwitter] ?: "",
                    replaceYouTube = p[K.replaceYouTube] ?: "",
                    replaceReddit = p[K.replaceReddit] ?: "",
                    activeAccountScreenName = p[K.activeAccountScreenName] ?: "",
                    sessionPoolFallbackAll = p[K.sessionPoolFallbackAll] ?: false,
                    primaryScreenName = p[K.primaryScreenName] ?: "",
                    xOnboardingCompleted = p[K.xOnboardingCompleted] ?: false,
                    verificationApiBaseUrl = p[K.verificationApiBaseUrl] ?: "",
                    verificationMailboxId = p[K.verificationMailboxId] ?: "",
                    verificationMailboxSecret = p[K.verificationMailboxSecret] ?: "",
                    verificationAliasEmail = p[K.verificationAliasEmail] ?: "",
                    onboardingConsentAccepted = p[K.onboardingConsentAccepted] ?: false,
                )
            }
            val next = transform(cur)
            prefs[K.hostname] = next.hostname
            prefs[K.title] = next.title
            prefs[K.useHttpsForGeneratedLinks] = next.useHttpsForGeneratedLinks
            prefs[K.listMinutes] = next.listMinutes
            prefs[K.rssMinutes] = next.rssMinutes
            prefs[K.hmacKey] = next.hmacKey
            prefs[K.base64Media] = next.base64Media
            prefs[K.enableRSS] = next.enableRSS
            prefs[K.enableRSSUserTweets] = next.enableRSSUserTweets
            prefs[K.enableRSSUserReplies] = next.enableRSSUserReplies
            prefs[K.enableRSSUserMedia] = next.enableRSSUserMedia
            prefs[K.enableRSSSearch] = next.enableRSSSearch
            prefs[K.enableRSSList] = next.enableRSSList
            prefs[K.enableDebug] = next.enableDebug
            prefs[K.proxy] = next.proxy
            prefs[K.proxyAuth] = next.proxyAuth
            prefs[K.apiProxy] = next.apiProxy
            prefs[K.wireGuardConfig] = next.wireGuardConfig
            prefs[K.wireGuardConfigsByAccountJson] = next.wireGuardConfigsByAccountJson
            prefs[K.disableTid] = next.disableTid
            prefs[K.maxConcurrentReqs] = next.maxConcurrentReqs
            prefs[K.maxRetries] = next.maxRetries
            prefs[K.retryDelayMs] = next.retryDelayMs
            prefs[K.theme] = next.theme
            prefs[K.infiniteScroll] = next.infiniteScroll
            prefs[K.stickyProfile] = next.stickyProfile
            prefs[K.stickyNav] = next.stickyNav
            prefs[K.bidiSupport] = next.bidiSupport
            prefs[K.hideTweetStats] = next.hideTweetStats
            prefs[K.hideBanner] = next.hideBanner
            prefs[K.hidePins] = next.hidePins
            prefs[K.hideReplies] = next.hideReplies
            prefs[K.hideCommunityNotes] = next.hideCommunityNotes
            prefs[K.squareAvatars] = next.squareAvatars
            prefs[K.mp4Playback] = next.mp4Playback
            prefs[K.hlsPlayback] = next.hlsPlayback
            prefs[K.proxyVideos] = next.proxyVideos
            prefs[K.muteVideos] = next.muteVideos
            prefs[K.autoplayGifs] = next.autoplayGifs
            prefs[K.compactGallery] = next.compactGallery
            prefs[K.gallerySize] = next.gallerySize.name
            prefs[K.defaultMediaView] = next.defaultMediaView.name
            prefs[K.replaceTwitter] = next.replaceTwitter
            prefs[K.replaceYouTube] = next.replaceYouTube
            prefs[K.replaceReddit] = next.replaceReddit
            prefs[K.activeAccountScreenName] = next.activeAccountScreenName
            prefs[K.sessionPoolFallbackAll] = next.sessionPoolFallbackAll
            prefs[K.primaryScreenName] = next.primaryScreenName
            prefs[K.xOnboardingCompleted] = next.xOnboardingCompleted
            prefs[K.verificationApiBaseUrl] = next.verificationApiBaseUrl
            prefs[K.verificationMailboxId] = next.verificationMailboxId
            prefs[K.verificationMailboxSecret] = next.verificationMailboxSecret
            prefs[K.verificationAliasEmail] = next.verificationAliasEmail
            prefs[K.onboardingConsentAccepted] = next.onboardingConsentAccepted
        }
    }

    private object K {
        val hostname = stringPreferencesKey("hostname")
        val title = stringPreferencesKey("title")
        val useHttpsForGeneratedLinks = booleanPreferencesKey("use_https_generated_links")
        val listMinutes = intPreferencesKey("list_minutes")
        val rssMinutes = intPreferencesKey("rss_minutes")
        val hmacKey = stringPreferencesKey("hmac_key")
        val base64Media = booleanPreferencesKey("base64_media")
        val enableRSS = booleanPreferencesKey("enable_rss")
        val enableRSSUserTweets = booleanPreferencesKey("enable_rss_user_tweets")
        val enableRSSUserReplies = booleanPreferencesKey("enable_rss_user_replies")
        val enableRSSUserMedia = booleanPreferencesKey("enable_rss_user_media")
        val enableRSSSearch = booleanPreferencesKey("enable_rss_search")
        val enableRSSList = booleanPreferencesKey("enable_rss_list")
        val enableDebug = booleanPreferencesKey("enable_debug")
        val proxy = stringPreferencesKey("proxy")
        val proxyAuth = stringPreferencesKey("proxy_auth")
        val apiProxy = stringPreferencesKey("api_proxy")
        val wireGuardConfig = stringPreferencesKey("wireguard_config")
        val wireGuardConfigsByAccountJson = stringPreferencesKey("wireguard_configs_by_account_json")
        val disableTid = booleanPreferencesKey("disable_tid")
        val maxConcurrentReqs = intPreferencesKey("max_concurrent_reqs")
        val maxRetries = intPreferencesKey("max_retries")
        val retryDelayMs = longPreferencesKey("retry_delay_ms")
        val theme = stringPreferencesKey("theme")
        val infiniteScroll = booleanPreferencesKey("infinite_scroll")
        val stickyProfile = booleanPreferencesKey("sticky_profile")
        val stickyNav = booleanPreferencesKey("sticky_nav")
        val bidiSupport = booleanPreferencesKey("bidi_support")
        val hideTweetStats = booleanPreferencesKey("hide_tweet_stats")
        val hideBanner = booleanPreferencesKey("hide_banner")
        val hidePins = booleanPreferencesKey("hide_pins")
        val hideReplies = booleanPreferencesKey("hide_replies")
        val hideCommunityNotes = booleanPreferencesKey("hide_community_notes")
        val squareAvatars = booleanPreferencesKey("square_avatars")
        val mp4Playback = booleanPreferencesKey("mp4_playback")
        val hlsPlayback = booleanPreferencesKey("hls_playback")
        val proxyVideos = booleanPreferencesKey("proxy_videos")
        val muteVideos = booleanPreferencesKey("mute_videos")
        val autoplayGifs = booleanPreferencesKey("autoplay_gifs")
        val compactGallery = booleanPreferencesKey("compact_gallery")
        val gallerySize = stringPreferencesKey("gallery_size")
        val defaultMediaView = stringPreferencesKey("default_media_view")
        val replaceTwitter = stringPreferencesKey("replace_twitter")
        val replaceYouTube = stringPreferencesKey("replace_youtube")
        val replaceReddit = stringPreferencesKey("replace_reddit")
        val activeAccountScreenName = stringPreferencesKey("active_account_screen_name")
        val sessionPoolFallbackAll = booleanPreferencesKey("session_pool_fallback_all")
        val primaryScreenName = stringPreferencesKey("primary_screen_name")
        val xOnboardingCompleted = booleanPreferencesKey("x_onboarding_completed")
        val verificationApiBaseUrl = stringPreferencesKey("verification_api_base_url")
        val verificationMailboxId = stringPreferencesKey("verification_mailbox_id")
        val verificationMailboxSecret = stringPreferencesKey("verification_mailbox_secret")
        val verificationAliasEmail = stringPreferencesKey("verification_alias_email")
        val onboardingConsentAccepted = booleanPreferencesKey("onboarding_consent_accepted")
    }

    private fun gallerySizeFrom(raw: String?): GalleryColumnSize =
        GalleryColumnSize.entries.find { it.name == raw } ?: GalleryColumnSize.Medium

    private fun mediaViewFrom(raw: String?): DefaultMediaView =
        DefaultMediaView.entries.find { it.name == raw } ?: DefaultMediaView.Timeline
}
