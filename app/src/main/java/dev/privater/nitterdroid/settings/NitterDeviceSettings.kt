package dev.privater.nitterdroid.settings

/**
 * Mirrors [zedeus/nitter](https://github.com/zedeus/nitter) `nitter.conf` + user prefs from
 * `src/prefs_impl.nim`. Values are applied locally on device (no Redis: use on-device cache TTLs).
 */
data class NitterDeviceSettings(
    // --- Server (link generation / app identity; on phone there is no bind address) ---
    val hostname: String = "local",
    val title: String = "NitterDroid",
    val useHttpsForGeneratedLinks: Boolean = true,

    // --- Cache (Redis fields omitted; these TTLs drive local cache) ---
    val listMinutes: Int = 240,
    val rssMinutes: Int = 10,

    // --- Config ---
    val hmacKey: String = "",
    val base64Media: Boolean = false,
    val enableRSS: Boolean = true,
    val enableRSSUserTweets: Boolean = true,
    val enableRSSUserReplies: Boolean = true,
    val enableRSSUserMedia: Boolean = true,
    val enableRSSSearch: Boolean = true,
    val enableRSSList: Boolean = true,
    val enableDebug: Boolean = false,
    val proxy: String = "",
    val proxyAuth: String = "",
    val apiProxy: String = "",
    /** Configurazione WireGuard (wg-quick) per tunnel in-app; chiavi private — non condividere. */
    val wireGuardConfig: String = "",
    /**
     * JSON oggetto: chiave = screen name (senza @), valore = config wg-quick per quell'account.
     * Se assente per l'account attivo si usa [wireGuardConfig].
     */
    val wireGuardConfigsByAccountJson: String = "",
    val disableTid: Boolean = false,
    val maxConcurrentReqs: Int = 2,
    val maxRetries: Int = 1,
    val retryDelayMs: Long = 150L,

    // --- Preferences (prefs_impl.nim) ---
    val theme: String = "Nitter",
    val infiniteScroll: Boolean = false,
    val stickyProfile: Boolean = true,
    val stickyNav: Boolean = true,
    val bidiSupport: Boolean = false,
    val hideTweetStats: Boolean = false,
    val hideBanner: Boolean = false,
    val hidePins: Boolean = false,
    val hideReplies: Boolean = false,
    val hideCommunityNotes: Boolean = false,
    val squareAvatars: Boolean = false,
    val mp4Playback: Boolean = true,
    val hlsPlayback: Boolean = false,
    val proxyVideos: Boolean = true,
    val muteVideos: Boolean = false,
    val autoplayGifs: Boolean = true,
    val compactGallery: Boolean = false,
    val gallerySize: GalleryColumnSize = GalleryColumnSize.Medium,
    val defaultMediaView: DefaultMediaView = DefaultMediaView.Timeline,
    val replaceTwitter: String = "",
    val replaceYouTube: String = "",
    val replaceReddit: String = "",

    // --- Multi-account ---
    /** Account le cui sessioni JSONL usare in modalita' STRICT (screen senza @). */
    val activeAccountScreenName: String = "",
    /** Se true, tutte le sessioni nel pool (stile server Nitter). */
    val sessionPoolFallbackAll: Boolean = false,

    // --- X onboarding (profilo fisso + sessione cookie) ---
    /** @screen senza @; vuoto se non impostato. */
    val primaryScreenName: String = "",
    /** Dopo onboarding X completato con successo. */
    val xOnboardingCompleted: Boolean = false,
    /** Base URL API caselle di verifica (opzionale; lo imposti tu in Impostazioni). */
    val verificationApiBaseUrl: String = "",
    val verificationMailboxId: String = "",
    val verificationMailboxSecret: String = "",
    val verificationAliasEmail: String = "",
    /** Consenso informativa raccolta cookie sessione (obbligatorio per procedere). */
    val onboardingConsentAccepted: Boolean = false,
)

enum class GalleryColumnSize(val label: String) {
    Small("Small"),
    Medium("Medium"),
    Large("Large"),
}

enum class DefaultMediaView(val label: String) {
    Timeline("Timeline"),
    Grid("Grid"),
    Gallery("Gallery"),
}
