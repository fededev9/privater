package dev.privater.nitterdroid.ui

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.privater.nitterdroid.BuildConfig
import dev.privater.nitterdroid.NitterDroidApp
import dev.privater.nitterdroid.R
import dev.privater.nitterdroid.onboarding.MAILBOX_ERROR_INVALID_NAME
import dev.privater.nitterdroid.onboarding.MAILBOX_ERROR_TAKEN
import dev.privater.nitterdroid.onboarding.VerificationLanDiscovery
import dev.privater.nitterdroid.onboarding.VerificationMailboxApi
import dev.privater.nitterdroid.onboarding.VerificationWorkScheduler
import dev.privater.nitterdroid.onboarding.defaultVerificationMailboxBaseFromBuildOrResources
import dev.privater.nitterdroid.onboarding.isAndroidEmulator
import dev.privater.nitterdroid.onboarding.isEmulatorOnlyVerificationBase
import dev.privater.nitterdroid.onboarding.resolveVerificationMailboxBaseUrl
import dev.privater.nitterdroid.onboarding.sanitizeMailboxLocalPart
import dev.privater.nitterdroid.settings.NitterDeviceSettings
import dev.privater.nitterdroid.settings.SecureSessionStore
import dev.privater.nitterdroid.settings.SettingsRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SettingsViewModel(
    private val settingsRepository: SettingsRepository,
    private val secureSessionStore: SecureSessionStore,
    private val appContext: Context,
) : ViewModel() {

    private val app: NitterDroidApp get() = appContext.applicationContext as NitterDroidApp

    val settings = settingsRepository.settings.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = NitterDeviceSettings(),
    )

    var sessionsJsonl by mutableStateOf(secureSessionStore.getSessionsJsonl())
        private set

    private val _mailboxLoading = MutableStateFlow(false)
    val mailboxLoading: StateFlow<Boolean> = _mailboxLoading.asStateFlow()

    private val _mailboxStatus = MutableStateFlow("")
    val mailboxStatus: StateFlow<String> = _mailboxStatus.asStateFlow()

    private val _mailboxError = MutableStateFlow<String?>(null)
    val mailboxError: StateFlow<String?> = _mailboxError.asStateFlow()

    fun onSessionsJsonlChange(value: String) {
        sessionsJsonl = value
    }

    fun saveSessionsJsonl() {
        secureSessionStore.setSessionsJsonl(sessionsJsonl)
    }

    fun reloadSessionsFromDisk() {
        sessionsJsonl = secureSessionStore.getSessionsJsonl()
    }

    fun patchSettings(transform: (NitterDeviceSettings) -> NitterDeviceSettings) {
        viewModelScope.launch {
            settingsRepository.update(transform)
        }
    }

    fun prepareRedoOnboarding(onDone: () -> Unit) {
        viewModelScope.launch {
            settingsRepository.update {
                it.copy(
                    xOnboardingCompleted = false,
                    verificationMailboxId = "",
                    verificationMailboxSecret = "",
                    verificationAliasEmail = "",
                )
            }
            onDone()
        }
    }

    private suspend fun resolveMailboxBaseWithDiscovery(): String {
        var base = resolveVerificationMailboxBaseUrl(appContext, settingsRepository.settings.first()).trim()
        if (BuildConfig.SHOW_ADVANCED_SETTINGS &&
            !isAndroidEmulator() &&
            (base.isEmpty() || isEmulatorOnlyVerificationBase(base))
        ) {
            val found = VerificationLanDiscovery.discoverApiBase(appContext)
            if (!found.isNullOrBlank()) {
                settingsRepository.update { it.copy(verificationApiBaseUrl = found) }
                base = found
            }
        }
        if (base.isEmpty()) {
            val buildDef = defaultVerificationMailboxBaseFromBuildOrResources(appContext).trim()
            if (buildDef.isNotEmpty() && (isAndroidEmulator() || !isEmulatorOnlyVerificationBase(buildDef))) {
                settingsRepository.update { it.copy(verificationApiBaseUrl = buildDef) }
                base = buildDef
            }
        }
        return base
    }

    fun requestMailboxAlias(localPartRaw: String) {
        viewModelScope.launch {
            val base = resolveMailboxBaseWithDiscovery()
            if (base.isEmpty()) {
                _mailboxError.value = appContext.getString(R.string.verification_service_unavailable)
                _mailboxStatus.value = ""
                return@launch
            }
            if (sanitizeMailboxLocalPart(localPartRaw).isEmpty()) {
                _mailboxError.value = appContext.getString(R.string.mailbox_name_invalid)
                _mailboxStatus.value = ""
                return@launch
            }
            _mailboxError.value = null
            _mailboxLoading.value = true
            _mailboxStatus.value = appContext.getString(R.string.settings_mailbox_status_requesting)
            val api = VerificationMailboxApi(app.verificationMailboxHttpClient)
            api.createMailbox(base, localPartRaw).fold(
                onSuccess = { m ->
                    settingsRepository.update {
                        it.copy(
                            verificationMailboxId = m.id,
                            verificationMailboxSecret = m.secret,
                            verificationAliasEmail = m.email,
                        )
                    }
                    VerificationWorkScheduler.schedule(appContext)
                    VerificationWorkScheduler.runOnce(appContext)
                    _mailboxStatus.value = appContext.getString(R.string.settings_mailbox_status_ready)
                },
                onFailure = { e ->
                    _mailboxError.value = when (e.message) {
                        MAILBOX_ERROR_TAKEN -> appContext.getString(R.string.mailbox_name_taken)
                        MAILBOX_ERROR_INVALID_NAME -> appContext.getString(R.string.mailbox_name_invalid)
                        else -> e.message ?: e.toString()
                    }
                    _mailboxStatus.value = ""
                },
            )
            _mailboxLoading.value = false
        }
    }
}
