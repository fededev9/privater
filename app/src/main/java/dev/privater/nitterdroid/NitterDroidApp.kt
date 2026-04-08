package dev.privater.nitterdroid

import android.app.Application
import android.util.Log
import dev.privater.nitterdroid.debug.PerformanceDebugHooks
import dev.privater.nitterdroid.core.DefaultNitterEngine
import dev.privater.nitterdroid.core.NitterEngine
import dev.privater.nitterdroid.core.cache.NitterDatabase
import dev.privater.nitterdroid.core.cache.NitterResponseCache
import dev.privater.nitterdroid.core.http.NitterGraphClient
import dev.privater.nitterdroid.core.http.TidGenerator
import dev.privater.nitterdroid.settings.AccountRepository
import dev.privater.nitterdroid.settings.SecureSessionStore
import dev.privater.nitterdroid.vpn.WireGuardTunnelController
import dev.privater.nitterdroid.onboarding.defaultVerificationMailboxBaseFromBuildOrResources
import dev.privater.nitterdroid.onboarding.isAndroidEmulator
import dev.privater.nitterdroid.onboarding.isEmulatorOnlyVerificationBase
import dev.privater.nitterdroid.settings.SettingsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

class NitterDroidApp : Application() {

    private val applicationJob = SupervisorJob()
    val applicationScope = CoroutineScope(applicationJob + Dispatchers.IO)

    /**
     * Destinazione iniziale del grafo, impostata al termine di [warmUpStorageOnIo] (prima di [appReady]).
     * Il [NavHost] va mostrato solo con [appReady] true, così startDestination non cambia a runtime.
     */
    var navStartDestination: String = "onboarding/0"
        private set

    private val _appReady = MutableStateFlow(false)
    /** True dopo migrazioni DataStore / lettura onboarding su IO: fino ad allora mostrare splash in MainActivity. */
    val appReady: StateFlow<Boolean> = _appReady.asStateFlow()

    lateinit var settingsRepository: SettingsRepository
        private set
    lateinit var secureSessionStore: SecureSessionStore
        private set

    lateinit var accountRepository: AccountRepository
        private set

    /** Pool HTTP condiviso per Graph API e TidGenerator (stessi timeout di [NitterGraphClient]). */
    private val graphHttpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .followRedirects(true)
            .build()
    }
    private val tidGenerator: TidGenerator by lazy { TidGenerator(graphHttpClient) }
    val graphClient: NitterGraphClient by lazy { NitterGraphClient(tidGenerator, graphHttpClient) }

    val wireGuardTunnel: WireGuardTunnelController by lazy {
        WireGuardTunnelController(this, packageName)
    }

    val database: NitterDatabase by lazy { NitterDatabase.build(this) }

    val nitterEngine: NitterEngine by lazy {
        DefaultNitterEngine(
            applicationContext,
            graphClient,
            NitterResponseCache(database.httpCacheDao()),
        )
    }

    /**
     * Client condiviso per API mailbox (create/poll): un solo pool invece di più [OkHttpClient]
     * creati in parallelo con worker + UI, per ridurre picchi RSS sotto pressione LMK.
     */
    val verificationMailboxHttpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .build()
    }

    /** Config wg-quick generata a build time in `assets/wireguard_embedded.conf` (può essere vuota). */
    fun readEmbeddedWireGuardConfig(): String = runCatching {
        assets.open("wireguard_embedded.conf").bufferedReader().use { it.readText() }.trim()
    }.getOrDefault("")

    override fun onCreate() {
        PerformanceDebugHooks.installIfDebug()
        super.onCreate()
        settingsRepository = SettingsRepository(this)
        secureSessionStore = SecureSessionStore(this)
        accountRepository = AccountRepository(secureSessionStore, settingsRepository)
        scheduleHttpCacheSizeMaintenance()
        applicationScope.launch {
            try {
                warmUpStorageOnIo()
            } catch (t: Throwable) {
                Log.e("NitterDroidApp", "warmUpStorageOnIo failed", t)
            } finally {
                _appReady.value = true
            }
        }
    }

    private suspend fun warmUpStorageOnIo() {
        settingsRepository.migrateActiveAccountFromPrimaryIfNeeded()
        settingsRepository.update { s ->
            val def = defaultVerificationMailboxBaseFromBuildOrResources(this@NitterDroidApp).trim()
            if (def.isBlank() || s.verificationApiBaseUrl.isNotBlank()) return@update s
            // Su telefono fisico 10.0.2.2 non è valido: discovery LAN in onboarding.
            if (!isAndroidEmulator() && isEmulatorOnlyVerificationBase(def)) {
                s
            } else {
                s.copy(verificationApiBaseUrl = def)
            }
        }
        if (secureSessionStore.getSessionsJsonl().isNotBlank()) {
            settingsRepository.update { s ->
                when {
                    !s.xOnboardingCompleted ->
                        s.copy(xOnboardingCompleted = true, onboardingConsentAccepted = true)
                    else -> s
                }
            }
        }
        val snap = settingsRepository.settings.first()
        navStartDestination =
            if (snap.xOnboardingCompleted) "browse" else "onboarding/0"
        // nitterEngine resta lazy: il prefetch qui allungava il gate [appReady] (Room + motore) senza
        // migliorare il tempo al primo frame utile; si carica al primo utilizzo su Browse.
    }

    /** Dopo l'avvio, ripulisce la cache HTTP oltre il tetto (non blocca il cold start). */
    private fun scheduleHttpCacheSizeMaintenance() {
        applicationScope.launch {
            delay(15_000)
            while (isActive) {
                runCatching {
                    NitterResponseCache(database.httpCacheDao()).enforceMaxEntryCount(
                        NitterResponseCache.DEFAULT_MAX_CACHE_ENTRIES,
                    )
                }
                delay(3_600_000)
            }
        }
    }
}
