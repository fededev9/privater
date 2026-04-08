package dev.privater.nitterdroid.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.privater.nitterdroid.settings.AccountRepository
import dev.privater.nitterdroid.settings.NitterDeviceSettings
import dev.privater.nitterdroid.settings.SettingsRepository
import dev.privater.nitterdroid.settings.WireGuardConfigResolver
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import org.json.JSONObject

class AccountsViewModel(
    private val accountRepository: AccountRepository,
    private val settingsRepository: SettingsRepository,
) : ViewModel() {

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

    fun setActiveAccount(screen: String) {
        viewModelScope.launch {
            accountRepository.setActiveAccount(screen)
        }
    }

    fun removeAccount(screen: String) {
        viewModelScope.launch {
            accountRepository.removeAccount(screen)
        }
    }

    fun setSessionPoolFallbackAll(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepository.update { it.copy(sessionPoolFallbackAll = enabled) }
        }
    }

    fun wireGuardForAccount(settings: NitterDeviceSettings, screen: String): String =
        WireGuardConfigResolver.forAccount(settings, screen)

    fun saveWireGuardForAccount(screen: String, config: String) {
        viewModelScope.launch {
            settingsRepository.update { s ->
                val o = try {
                    JSONObject(s.wireGuardConfigsByAccountJson.ifBlank { "{}" })
                } catch (_: Exception) {
                    JSONObject()
                }
                val k = screen.trim().removePrefix("@")
                if (config.isBlank()) {
                    o.remove(k)
                } else {
                    o.put(k, config)
                }
                s.copy(wireGuardConfigsByAccountJson = o.toString())
            }
        }
    }
}
