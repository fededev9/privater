package dev.privater.nitterdroid.onboarding

import android.content.Context
import android.webkit.CookieManager
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.privater.nitterdroid.BuildConfig
import dev.privater.nitterdroid.NitterDroidApp
import dev.privater.nitterdroid.R
import dev.privater.nitterdroid.core.session.SessionJsonlMerger
import dev.privater.nitterdroid.settings.NitterDeviceSettings
import dev.privater.nitterdroid.settings.SecureSessionStore
import dev.privater.nitterdroid.settings.SettingsRepository
import dev.privater.nitterdroid.vpn.TunnelUiState
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class OnboardingStep {
    Consent,
    VpnSetup,
    Mailbox,
    XWeb,
    Done,
}

class OnboardingViewModel(
    private val settingsRepository: SettingsRepository,
    private val secureSessionStore: SecureSessionStore,
    private val appContext: Context,
    savedStateHandle: SavedStateHandle,
) : ViewModel() {

    private val app: NitterDroidApp get() = appContext.applicationContext as NitterDroidApp

    private val addAccountMode: Boolean = savedStateHandle.get<String>("addAccount") == "1"

    val settings: StateFlow<NitterDeviceSettings> = settingsRepository.settings.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = NitterDeviceSettings(),
    )

    private val _step = MutableStateFlow(OnboardingStep.Consent)
    val step: StateFlow<OnboardingStep> = _step.asStateFlow()

    private val _screenNameOverride = MutableStateFlow("")
    val screenNameOverride: StateFlow<String> = _screenNameOverride.asStateFlow()

    private val _manualVerifyUrl = MutableStateFlow("")
    val manualVerifyUrl: StateFlow<String> = _manualVerifyUrl.asStateFlow()

    private val _statusMessage = MutableStateFlow("")
    val statusMessage: StateFlow<String> = _statusMessage.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    private val _lastLoadedUrl = MutableStateFlow("")
    val lastLoadedUrl: StateFlow<String> = _lastLoadedUrl.asStateFlow()

    private val _webNavigateUrl = MutableStateFlow<String?>(null)
    val webNavigateUrl: StateFlow<String?> = _webNavigateUrl.asStateFlow()

    private val _vpnBusy = MutableStateFlow(false)
    val vpnBusy: StateFlow<Boolean> = _vpnBusy.asStateFlow()

    fun setScreenNameOverride(v: String) {
        _screenNameOverride.value = v
    }

    fun setManualVerifyUrl(v: String) {
        _manualVerifyUrl.value = v
    }

    init {
        viewModelScope.launch {
            if (addAccountMode) {
                val consent = settingsRepository.settings.first().onboardingConsentAccepted
                if (!consent) {
                    _step.value = OnboardingStep.Consent
                    return@launch
                }
                app.wireGuardTunnel.refreshState()
                if (app.wireGuardTunnel.uiState.value == TunnelUiState.Up) {
                    _step.value = OnboardingStep.XWeb
                    return@launch
                }
                val cfg = app.readEmbeddedWireGuardConfig().trim()
                if (cfg.isEmpty()) {
                    _step.value = OnboardingStep.XWeb
                    return@launch
                }
                app.wireGuardTunnel.start(cfg)
                repeat(50) {
                    delay(100)
                    app.wireGuardTunnel.refreshState()
                    if (app.wireGuardTunnel.uiState.value == TunnelUiState.Up) {
                        _step.value = OnboardingStep.XWeb
                        return@launch
                    }
                }
                _step.value = OnboardingStep.VpnSetup
            }
        }
        viewModelScope.launch {
            OnboardingEventBus.verificationLinks.collect { url ->
                _webNavigateUrl.value = url
                _statusMessage.value =
                    appContext.getString(dev.privater.nitterdroid.R.string.onboarding_verify_link_received)
            }
        }
    }

    fun consumeWebNavigateUrl() {
        _webNavigateUrl.value = null
    }

    fun acceptConsent() {
        viewModelScope.launch {
            _error.value = null
            settingsRepository.update { it.copy(onboardingConsentAccepted = true) }
            _step.value =
                if (app.readEmbeddedWireGuardConfig().trim().isNotEmpty()) {
                    OnboardingStep.VpnSetup
                } else {
                    OnboardingStep.Mailbox
                }
        }
    }

    fun vpnPermissionIntent() = app.wireGuardTunnel.vpnPermissionIntent()

    /** Dopo esito positivo di [VpnService.prepare] o se null, avvia tunnel embed e passa a Mailbox. */
    fun continueAfterVpnPermission() {
        viewModelScope.launch {
            _vpnBusy.value = true
            _error.value = null
            try {
                if (!ensureEmbeddedTunnelUpBlocking()) return@launch
                _step.value = OnboardingStep.Mailbox
            } finally {
                _vpnBusy.value = false
            }
        }
    }

    private suspend fun ensureEmbeddedTunnelUpBlocking(): Boolean {
        val cfg = app.readEmbeddedWireGuardConfig().trim()
        if (cfg.isEmpty()) {
            _error.value = appContext.getString(R.string.wg_embedded_missing)
            return false
        }
        app.wireGuardTunnel.refreshState()
        if (app.wireGuardTunnel.uiState.value == TunnelUiState.Up) return true
        app.wireGuardTunnel.start(cfg).fold(
            onSuccess = { },
            onFailure = {
                _error.value = it.message ?: it.toString()
                return false
            },
        )
        repeat(100) {
            delay(100)
            app.wireGuardTunnel.refreshState()
            if (app.wireGuardTunnel.uiState.value == TunnelUiState.Up) return true
        }
        _error.value = appContext.getString(R.string.wg_tunnel_not_up)
        return false
    }

    /** Discovery LAN su telefono fisico + fallback build (emulatore). */
    fun onMailboxStepEntered() {
        viewModelScope.launch {
            val s0 = settingsRepository.settings.first()
            var base = s0.verificationApiBaseUrl.trim()
            val buildDef = defaultVerificationMailboxBaseFromBuildOrResources(appContext).trim()
            val needLanDiscovery = BuildConfig.SHOW_ADVANCED_SETTINGS &&
                !isAndroidEmulator() &&
                (base.isEmpty() || isEmulatorOnlyVerificationBase(base))

            if (needLanDiscovery) {
                _statusMessage.value = appContext.getString(R.string.verification_discovering_lan)
                val found = VerificationLanDiscovery.discoverApiBase(appContext)
                if (!found.isNullOrBlank()) {
                    settingsRepository.update { it.copy(verificationApiBaseUrl = found) }
                    base = found
                }
                _statusMessage.value = ""
            }

            if (base.isEmpty() && buildDef.isNotEmpty()) {
                val useBuild = isAndroidEmulator() || !isEmulatorOnlyVerificationBase(buildDef)
                if (useBuild) {
                    settingsRepository.update { it.copy(verificationApiBaseUrl = buildDef) }
                }
            }
        }
    }

    private suspend fun provisionMailbox(base: String, localPartRaw: String) {
        _error.value = null
        _statusMessage.value = appContext.getString(R.string.onboarding_mailbox_requesting)
        val api = VerificationMailboxApi(app.verificationMailboxHttpClient)
        val sanitized = sanitizeMailboxLocalPart(localPartRaw)
        api.createMailbox(base, localPartRaw).fold(
            onSuccess = { m ->
                settingsRepository.update {
                    it.copy(
                        verificationMailboxId = m.id,
                        verificationMailboxSecret = m.secret,
                        verificationAliasEmail = m.email,
                    )
                }
                _screenNameOverride.value = sanitized
                VerificationWorkScheduler.schedule(appContext)
                VerificationWorkScheduler.runOnce(appContext)
                _statusMessage.value =
                    appContext.getString(R.string.onboarding_mailbox_ready)
                _step.value = OnboardingStep.XWeb
            },
            onFailure = { e ->
                _error.value = mailboxErrorText(e)
                _statusMessage.value = ""
            },
        )
    }

    private fun mailboxErrorText(e: Throwable): String = when (e.message) {
        MAILBOX_ERROR_TAKEN -> appContext.getString(R.string.mailbox_name_taken)
        MAILBOX_ERROR_INVALID_NAME -> appContext.getString(R.string.mailbox_name_invalid)
        else -> e.message ?: e.toString()
    }

    fun requestMailboxFromServer(localPartRaw: String) {
        viewModelScope.launch {
            val wgCfg = app.readEmbeddedWireGuardConfig().trim()
            if (wgCfg.isNotEmpty()) {
                app.wireGuardTunnel.refreshState()
                if (app.wireGuardTunnel.uiState.value != TunnelUiState.Up) {
                    _error.value = appContext.getString(R.string.wg_tunnel_not_up)
                    return@launch
                }
            }
            val base = resolveVerificationMailboxBaseUrl(appContext, settingsRepository.settings.first())
            if (base.isEmpty()) {
                _error.value = appContext.getString(R.string.verification_service_unavailable)
                return@launch
            }
            if (sanitizeMailboxLocalPart(localPartRaw).isEmpty()) {
                _error.value = appContext.getString(R.string.mailbox_name_invalid)
                return@launch
            }
            provisionMailbox(base, localPartRaw)
        }
    }

    fun openManualVerifyLink() {
        val u = _manualVerifyUrl.value.trim()
        if (u.isEmpty()) return
        _webNavigateUrl.value = u
    }

    fun onPageFinished(url: String) {
        _lastLoadedUrl.value = url
        if (url.contains("/home", ignoreCase = true) ||
            url.endsWith("x.com/home", ignoreCase = true) ||
            url.contains("twitter.com/home", ignoreCase = true)
        ) {
            viewModelScope.launch {
                delay(800)
                tryCaptureFromGlobalCookies()
            }
        }
    }

    fun tryCaptureFromGlobalCookies() {
        val cm = CookieManager.getInstance()
        val raw = XCookieParser.collectRawCookieHeader(cm)
        val pair = XCookieParser.parseAuthTokenAndCt0(raw) ?: run {
            _error.value = appContext.getString(dev.privater.nitterdroid.R.string.onboarding_no_session_cookies)
            return
        }
        val user = XProfileUrlParser.screenNameFromUrl(_lastLoadedUrl.value)
            ?: _screenNameOverride.value.trim().removePrefix("@").takeIf { it.isNotEmpty() }
        if (user.isNullOrBlank()) {
            _error.value = appContext.getString(dev.privater.nitterdroid.R.string.onboarding_username_required)
            return
        }
        _error.value = null
        val line = SessionJsonlMerger.buildCookieJsonLine(user, pair.first, pair.second)
        secureSessionStore.mergeCookieJsonLine(line)
        viewModelScope.launch {
            val cleanUser = user.trim().removePrefix("@")
            settingsRepository.update {
                if (addAccountMode) {
                    it.copy(
                        activeAccountScreenName = cleanUser,
                        xOnboardingCompleted = true,
                    )
                } else {
                    it.copy(
                        primaryScreenName = user,
                        activeAccountScreenName = cleanUser,
                        xOnboardingCompleted = true,
                    )
                }
            }
            VerificationWorkScheduler.cancel(appContext)
            _step.value = OnboardingStep.Done
            _statusMessage.value = appContext.getString(dev.privater.nitterdroid.R.string.onboarding_session_saved)
        }
    }

    /** Solo build debug: salta alias e va al login X. */
    fun goToWebStep() {
        if (!BuildConfig.SHOW_ADVANCED_SETTINGS) return
        _error.value = null
        _step.value = OnboardingStep.XWeb
    }
}
