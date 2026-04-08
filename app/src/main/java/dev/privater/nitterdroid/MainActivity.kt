package dev.privater.nitterdroid

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.core.content.ContextCompat
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.res.stringResource
import dev.privater.nitterdroid.R
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import dev.privater.nitterdroid.onboarding.OnboardingViewModel
import dev.privater.nitterdroid.ui.AccountsViewModel
import dev.privater.nitterdroid.ui.AppViewModelFactory
import dev.privater.nitterdroid.ui.BrowseViewModel
import dev.privater.nitterdroid.ui.SettingsViewModel
import dev.privater.nitterdroid.ui.screens.AccountsScreen
import dev.privater.nitterdroid.ui.screens.BrowseScreen
import dev.privater.nitterdroid.ui.screens.OnboardingScreen
import dev.privater.nitterdroid.ui.screens.SettingsScreen
import dev.privater.nitterdroid.ui.theme.NitterDroidTheme
import androidx.compose.material3.MaterialTheme

/** Schermata gate [appReady]: colori fissi così resta leggibile con tema scuro / glitch HWUI emulatore. */
private val StartupBackdrop = Color(0xFFE8DEF8)
private val StartupOnBackdrop = Color(0xFF1D192B)
private val StartupAccent = Color(0xFF6750A4)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        window.decorView.setBackgroundColor(
            ContextCompat.getColor(this, R.color.startup_window_background),
        )
        val app = application as NitterDroidApp
        val factory = AppViewModelFactory(app, this)
        setContent {
            NitterDroidTheme {
                val ready by app.appReady.collectAsState()
                val navController = rememberNavController()
                if (!ready) {
                    Surface(
                        modifier = Modifier.fillMaxSize(),
                        color = StartupBackdrop,
                    ) {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center,
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.padding(horizontal = 32.dp),
                            ) {
                                CircularProgressIndicator(
                                    color = StartupAccent,
                                    trackColor = StartupOnBackdrop.copy(alpha = 0.12f),
                                    strokeWidth = 5.dp,
                                )
                                Spacer(modifier = Modifier.height(20.dp))
                                Text(
                                    text = stringResource(R.string.startup_loading),
                                    color = StartupOnBackdrop,
                                    style = MaterialTheme.typography.bodyLarge,
                                    textAlign = TextAlign.Center,
                                )
                            }
                        }
                    }
                } else {
                val startDestination = remember { app.navStartDestination }
                val navBackStackEntry by navController.currentBackStackEntryAsState()
                val routeFull = navBackStackEntry?.destination?.route.orEmpty()
                val topLevelRoute = routeFull.substringBefore('/').substringBefore('?')

                Scaffold(
                    containerColor = MaterialTheme.colorScheme.surface,
                    bottomBar = {
                        NavigationBar(
                            modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars),
                        ) {
                            NavigationBarItem(
                                icon = {
                                    Icon(
                                        Icons.Default.Home,
                                        contentDescription = stringResource(R.string.nav_cd_browse),
                                    )
                                },
                                label = { Text("Browse") },
                                selected = topLevelRoute == ROUTE_BROWSE,
                                onClick = {
                                    navController.navigate(ROUTE_BROWSE) {
                                        launchSingleTop = true
                                    }
                                },
                            )
                            NavigationBarItem(
                                icon = {
                                    Icon(
                                        Icons.Default.Person,
                                        contentDescription = stringResource(R.string.nav_cd_accounts),
                                    )
                                },
                                label = { Text("Account") },
                                selected = topLevelRoute == ROUTE_ACCOUNTS,
                                onClick = {
                                    navController.navigate(ROUTE_ACCOUNTS) {
                                        launchSingleTop = true
                                    }
                                },
                            )
                            NavigationBarItem(
                                icon = {
                                    Icon(
                                        Icons.Default.Settings,
                                        contentDescription = stringResource(R.string.nav_cd_settings),
                                    )
                                },
                                label = { Text("Impostazioni") },
                                selected = topLevelRoute == ROUTE_SETTINGS,
                                onClick = {
                                    navController.navigate(ROUTE_SETTINGS) {
                                        launchSingleTop = true
                                    }
                                },
                            )
                        }
                    },
                ) { innerPadding ->
                    NavHost(
                        navController = navController,
                        startDestination = startDestination,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding),
                    ) {
                        composable(
                            route = "$ROUTE_ONBOARDING/{addAccount}",
                            arguments = listOf(
                                navArgument("addAccount") {
                                    type = androidx.navigation.NavType.StringType
                                    defaultValue = "0"
                                },
                            ),
                        ) {
                            val onboardingVm: OnboardingViewModel = viewModel(factory = factory)
                            OnboardingScreen(
                                onboardingVm,
                                onFinished = {
                                    navController.navigate(ROUTE_BROWSE) {
                                        popUpTo(navController.graph.id) { inclusive = true }
                                        launchSingleTop = true
                                    }
                                },
                            )
                        }
                        composable(ROUTE_BROWSE) {
                            val browseVm: BrowseViewModel = viewModel(factory = factory)
                            BrowseScreen(
                                browseVm,
                                app.graphClient,
                                onOpenSettings = {
                                    navController.navigate(ROUTE_SETTINGS) {
                                        launchSingleTop = true
                                    }
                                },
                            )
                        }
                        composable(ROUTE_ACCOUNTS) {
                            val accountsVm: AccountsViewModel = viewModel(factory = factory)
                            AccountsScreen(
                                accountsVm,
                                onAddAccount = {
                                    navController.navigate("$ROUTE_ONBOARDING/1") {
                                        launchSingleTop = true
                                    }
                                },
                                onBackToBrowse = {
                                    navController.navigate(ROUTE_BROWSE) {
                                        launchSingleTop = true
                                    }
                                },
                            )
                        }
                        composable(ROUTE_SETTINGS) {
                            val settingsVm: SettingsViewModel = viewModel(factory = factory)
                            SettingsScreen(
                                settingsVm,
                                onRedoOnboarding = {
                                    navController.navigate("$ROUTE_ONBOARDING/0") {
                                        popUpTo(ROUTE_BROWSE) { inclusive = false }
                                        launchSingleTop = true
                                    }
                                },
                                onNavigateAccounts = {
                                    navController.navigate(ROUTE_ACCOUNTS) {
                                        launchSingleTop = true
                                    }
                                },
                            )
                        }
                    }
                }
                }
            }
        }
    }

    companion object {
        private const val ROUTE_ONBOARDING = "onboarding"
        /** Primo avvio: addAccount=0 in path. */
        private const val ROUTE_ONBOARDING_FIRST = "onboarding/0"
        private const val ROUTE_BROWSE = "browse"
        private const val ROUTE_SETTINGS = "settings"
        private const val ROUTE_ACCOUNTS = "accounts"
    }
}
