package dev.privater.nitterdroid.ui

import android.os.Bundle
import androidx.lifecycle.AbstractSavedStateViewModelFactory
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.savedstate.SavedStateRegistryOwner
import dev.privater.nitterdroid.NitterDroidApp
import dev.privater.nitterdroid.onboarding.OnboardingViewModel

class AppViewModelFactory(
    private val app: NitterDroidApp,
    owner: SavedStateRegistryOwner,
    defaultArgs: Bundle? = null,
) : AbstractSavedStateViewModelFactory(owner, defaultArgs) {

    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(
        key: String,
        modelClass: Class<T>,
        handle: SavedStateHandle,
    ): T = when {
        modelClass.isAssignableFrom(SettingsViewModel::class.java) ->
            SettingsViewModel(app.settingsRepository, app.secureSessionStore, app.applicationContext) as T
        modelClass.isAssignableFrom(BrowseViewModel::class.java) ->
            BrowseViewModel(
                app.nitterEngine,
                app.settingsRepository,
                app.secureSessionStore,
                app.accountRepository,
                app.wireGuardTunnel,
                app.applicationContext,
                embeddedWireGuardConfig = { app.readEmbeddedWireGuardConfig() },
            ) as T
        modelClass.isAssignableFrom(AccountsViewModel::class.java) ->
            AccountsViewModel(app.accountRepository, app.settingsRepository) as T
        modelClass.isAssignableFrom(OnboardingViewModel::class.java) ->
            OnboardingViewModel(
                app.settingsRepository,
                app.secureSessionStore,
                app.applicationContext,
                handle,
            ) as T
        else -> throw IllegalArgumentException("Unknown ViewModel: ${modelClass.name}")
    }
}
