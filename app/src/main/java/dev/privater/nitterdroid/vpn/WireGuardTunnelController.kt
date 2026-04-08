package dev.privater.nitterdroid.vpn

import android.content.Context
import android.content.Intent
import android.net.VpnService
import com.wireguard.android.backend.BackendException
import com.wireguard.android.backend.GoBackend
import com.wireguard.android.backend.Tunnel
import com.wireguard.config.Config
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.ByteArrayInputStream
import java.nio.charset.StandardCharsets

enum class TunnelUiState { Up, Down }

/**
 * WireGuard integrato ([com.wireguard.android:tunnel]): un tap dopo il consenso VPN di sistema.
 * Aggiunge [Interface] IncludedApplications = packageName se mancante (solo traffico NitterDroid nel tunnel).
 */
class WireGuardTunnelController(
    appContext: Context,
    private val packageName: String,
) {
    private val appContext = appContext.applicationContext

    /** Caricare libwg-go sul main thread blocca centinaia di frame; lazy + refresh su worker. */
    private val backend by lazy { GoBackend(appContext) }

    private val tunnel = object : Tunnel {
        override fun getName(): String = "nitterdroid"

        override fun onStateChange(newState: Tunnel.State) {
            _uiState.value = if (newState == Tunnel.State.UP) TunnelUiState.Up else TunnelUiState.Down
        }
    }

    private val _uiState = MutableStateFlow(TunnelUiState.Down)
    val uiState: StateFlow<TunnelUiState> = _uiState.asStateFlow()

    fun vpnPermissionIntent(): Intent? = VpnService.prepare(appContext)

    /** Lettura stato backend su IO: evita toccare GoBackend dal main thread. */
    suspend fun refreshState() = withContext(Dispatchers.IO) {
        _uiState.value = when (backend.getState(tunnel)) {
            Tunnel.State.UP -> TunnelUiState.Up
            else -> TunnelUiState.Down
        }
    }

    suspend fun start(configText: String): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val text = ensureIncludedApplications(configText.trim(), packageName)
            val cfg = Config.parse(ByteArrayInputStream(text.toByteArray(StandardCharsets.UTF_8)))
            backend.setState(tunnel, Tunnel.State.UP, cfg)
            refreshState()
            Result.success(Unit)
        } catch (e: BackendException) {
            if (e.reason == BackendException.Reason.VPN_NOT_AUTHORIZED) {
                Result.failure(IllegalStateException("VPN_NOT_AUTHORIZED"))
            } else {
                Result.failure(e)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun stop(): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            backend.setState(tunnel, Tunnel.State.DOWN, null)
            refreshState()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}

private fun ensureIncludedApplications(wg: String, pkg: String): String {
    if (wg.contains("IncludedApplications", ignoreCase = true)) return wg
    if (wg.contains("ExcludedApplications", ignoreCase = true)) return wg
    val match = Regex("^\\[Interface\\]\\s*$", setOf(RegexOption.IGNORE_CASE, RegexOption.MULTILINE)).find(wg)
        ?: return wg
    val insertAt = match.range.last + 1
    return wg.substring(0, insertAt) + "\nIncludedApplications = $pkg" + wg.substring(insertAt)
}
