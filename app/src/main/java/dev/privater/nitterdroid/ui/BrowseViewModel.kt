package dev.privater.nitterdroid.ui

import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.privater.nitterdroid.core.NitterEngine
import dev.privater.nitterdroid.settings.AccountRepository
import dev.privater.nitterdroid.settings.NitterDeviceSettings
import dev.privater.nitterdroid.settings.SecureSessionStore
import dev.privater.nitterdroid.settings.SettingsRepository
import dev.privater.nitterdroid.settings.WireGuardConfigResolver
import dev.privater.nitterdroid.BuildConfig
import dev.privater.nitterdroid.R
import dev.privater.nitterdroid.vpn.TunnelUiState
import dev.privater.nitterdroid.vpn.WireGuardTunnelController
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import android.content.Context

class BrowseViewModel(
    private val engine: NitterEngine,
    settingsRepository: SettingsRepository,
    private val secureSessionStore: SecureSessionStore,
    private val accountRepository: AccountRepository,
    private val wireGuardTunnel: WireGuardTunnelController,
    private val appContext: Context,
    private val embeddedWireGuardConfig: () -> String,
) : ViewModel() {

    private val processLifecycleObserver = object : DefaultLifecycleObserver {
        override fun onStop(owner: LifecycleOwner) {
            trimPresentationCachesForBackground()
        }
    }

    init {
        viewModelScope.launch(Dispatchers.IO) {
            wireGuardTunnel.refreshState()
        }
        ProcessLifecycleOwner.get().lifecycle.addObserver(processLifecycleObserver)
    }

    override fun onCleared() {
        ProcessLifecycleOwner.get().lifecycle.removeObserver(processLifecycleObserver)
        super.onCleared()
    }

    private fun trimPresentationCachesForBackground() {
        html = ""
        rssPreview = null
        nextTimelineCursor = null
    }

    val settings = settingsRepository.settings.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = NitterDeviceSettings(),
    )

    val accounts = accountRepository.accounts.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList(),
    )

    val activeAccountScreenName = accountRepository.activeAccountScreenName.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = "",
    )

    val tunnelUiState = wireGuardTunnel.uiState.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = TunnelUiState.Down,
    )

    private val _tunnelError = MutableStateFlow<String?>(null)
    val tunnelError = _tunnelError.asStateFlow()

    fun vpnPermissionIntent() = wireGuardTunnel.vpnPermissionIntent()

    fun connectWireGuardTunnel() {
        viewModelScope.launch {
            _tunnelError.value = null
            val cfg = WireGuardConfigResolver.forActiveAccount(settings.value).trim()
            if (cfg.isBlank()) {
                _tunnelError.value = "Config WireGuard vuota — vedi Impostazioni o Account"
                return@launch
            }
            wireGuardTunnel.start(cfg).fold(
                onSuccess = { },
                onFailure = { e -> _tunnelError.value = e.message ?: e.toString() },
            )
        }
    }

    /** Tunnel con config incorporata in APK (flusso release senza paste in Impostazioni). */
    fun connectEmbeddedWireGuard() {
        viewModelScope.launch {
            _tunnelError.value = null
            val cfg = embeddedWireGuardConfig().trim()
            if (cfg.isBlank()) {
                _tunnelError.value = appContext.getString(R.string.wg_embedded_missing)
                return@launch
            }
            wireGuardTunnel.start(cfg).fold(
                onSuccess = {
                    repeat(80) {
                        wireGuardTunnel.refreshState()
                        if (wireGuardTunnel.uiState.value == TunnelUiState.Up) return@launch
                        delay(100)
                    }
                    _tunnelError.value = appContext.getString(R.string.wg_tunnel_not_up)
                },
                onFailure = { e -> _tunnelError.value = e.message ?: e.toString() },
            )
        }
    }

    fun refreshTunnelState() {
        viewModelScope.launch(Dispatchers.IO) {
            wireGuardTunnel.refreshState()
        }
    }

    fun hasEmbeddedWireGuardConfig(): Boolean = embeddedWireGuardConfig().trim().isNotEmpty()

    fun disconnectWireGuardTunnel() {
        viewModelScope.launch {
            _tunnelError.value = null
            wireGuardTunnel.stop()
        }
    }

    /** Path utente es. `/elonmusk` (senza host). */
    var pathInput by mutableStateOf("/")
        private set
    var html by mutableStateOf("")
        private set
    var loading by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    var rssPreview by mutableStateOf<String?>(null)
        private set
    /** Cursore Graph per "Carica altro" / infinite scroll. */
    var nextTimelineCursor by mutableStateOf<String?>(null)
        private set
    /** Ultimo URL interno caricato (per paginazione). */
    var lastRenderedUrl by mutableStateOf("")
        private set

    private var loadMoreBusy = false

    companion object {
        private const val MAX_TIMELINE_HTML_CHARS = 1_200_000
        private const val MAX_RSS_PREVIEW_CHARS = 500_000
    }

    private fun capTimelineHtml(s: String): String {
        if (s.length <= MAX_TIMELINE_HTML_CHARS) return s
        return s.substring(0, MAX_TIMELINE_HTML_CHARS) +
            "\n<!-- nitterdroid: anteprima troncata (limite memoria) -->"
    }

    private fun capRssPreviewXml(s: String): String {
        if (s.length <= MAX_RSS_PREVIEW_CHARS) return s
        return s.substring(0, MAX_RSS_PREVIEW_CHARS) + "\n<!-- nitterdroid: RSS troncato -->"
    }

    fun onPathChange(value: String) {
        pathInput = value
    }

    /**
     * Cambia account attivo e torna alla home di quel profilo.
     */
    fun switchActiveAccount(screen: String) {
        viewModelScope.launch {
            accountRepository.setActiveAccount(screen)
            val name = screen.trim().removePrefix("@")
            pathInput = "/$name"
            loadPage()
        }
    }

    fun loadPage() {
        val p = pathInput.trim().ifBlank { "/" }
        val url = if (p.startsWith("http")) p else "https://nitterdroid.local${if (p.startsWith("/")) p else "/$p"}"
        renderUrl(url, rss = false, appendPagination = false)
    }

    /**
     * Chiamato da infinite scroll (JS bridge): carica la pagina successiva se c'è un cursore.
     */
    fun onScrolledNearEnd() {
        if (loadMoreBusy || loading || nextTimelineCursor.isNullOrEmpty()) return
        val u = lastRenderedUrl.ifBlank {
            val p = pathInput.trim().ifBlank { return }
            if (p.startsWith("http")) p else "https://nitterdroid.local${if (p.startsWith("/")) p else "/$p"}"
        }
        loadMoreBusy = true
        renderUrl(u, rss = false, appendPagination = true)
    }

    fun loadMore() = onScrolledNearEnd()

    private fun preferredSessionUsername(s: NitterDeviceSettings): String? {
        val a = s.activeAccountScreenName.trim().removePrefix("@")
        if (a.isNotEmpty()) return a
        val p = s.primaryScreenName.trim().removePrefix("@")
        return p.takeIf { it.isNotEmpty() }
    }

    fun renderUrl(url: String, rss: Boolean = false, appendPagination: Boolean = false) {
        viewModelScope.launch {
            if (!BuildConfig.SHOW_ADVANCED_SETTINGS && hasEmbeddedWireGuardConfig()) {
                wireGuardTunnel.refreshState()
                if (wireGuardTunnel.uiState.value != TunnelUiState.Up) {
                    loading = false
                    error = appContext.getString(R.string.wg_tunnel_not_up)
                    return@launch
                }
            }
            loading = true
            error = null
            rssPreview = null
            val s = settings.value
            val jsonl = secureSessionStore.getSessionsJsonl()
            val pref = preferredSessionUsername(s)
            if (rss) {
                val r = engine.renderRss(url, s, jsonl, pref)
                if (r == null) {
                    error = "RSS disattivato o percorso non valido"
                } else {
                    r.fold(
                        onSuccess = { rssPreview = capRssPreviewXml(it) },
                        onFailure = { e -> error = e.message },
                    )
                }
                loading = false
                return@launch
            }

            val cursorForAppend = if (appendPagination) nextTimelineCursor else null
            val prevHtml = if (appendPagination) html else null

            if (!appendPagination) {
                nextTimelineCursor = null
            }

            if (appendPagination) {
                if (cursorForAppend.isNullOrEmpty() || prevHtml.isNullOrBlank()) {
                    error = "Niente altro da caricare"
                    loading = false
                    loadMoreBusy = false
                    return@launch
                }
            } else {
                lastRenderedUrl = url
            }

            engine.render(
                url,
                s,
                jsonl,
                preferredSessionUsername = pref,
                timelineCursor = cursorForAppend,
                previousHtmlForAppend = prevHtml,
            ).fold(
                onSuccess = { out ->
                    html = capTimelineHtml(out.html)
                    nextTimelineCursor = out.nextTimelineCursor
                },
                onFailure = { e -> error = e.message ?: "Errore" },
            )
            loading = false
            loadMoreBusy = false
        }
    }

    fun loadRssForCurrentPath() {
        val p = pathInput.trim().ifBlank { return }
        val base = if (p.startsWith("http")) p else "https://nitterdroid.local${if (p.startsWith("/")) p else "/$p"}"
        val u = Uri.parse(base)
        val path = u.path.orEmpty()
        val rssUrl = when {
            path.contains("/rss") -> base
            path.startsWith("/search") && !path.contains("/search/rss") -> {
                u.buildUpon()
                    .path("/search/rss")
                    .build()
                    .toString()
            }
            base.contains("/with_replies") -> base.replace("/with_replies", "/with_replies/rss").let {
                if (it == base) "$base/rss" else it
            }
            else -> base.trimEnd('/') + "/rss"
        }
        renderUrl(rssUrl, rss = true)
    }
}
