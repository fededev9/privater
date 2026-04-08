package dev.privater.nitterdroid.ui.screens

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.webkit.JavascriptInterface
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.IconButton
import androidx.compose.material3.TextButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dev.privater.nitterdroid.BuildConfig
import dev.privater.nitterdroid.R
import androidx.compose.ui.viewinterop.AndroidView
import dev.privater.nitterdroid.core.http.NitterGraphClient
import dev.privater.nitterdroid.core.media.MediaProxyResourceLoader
import dev.privater.nitterdroid.settings.NitterDeviceSettings
import dev.privater.nitterdroid.ui.BrowseViewModel
import dev.privater.nitterdroid.vpn.TunnelUiState
import kotlinx.coroutines.delay

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun BrowseScreen(
    viewModel: BrowseViewModel,
    graphClient: NitterGraphClient,
    onOpenSettings: () -> Unit = {},
) {
    val settings by viewModel.settings.collectAsState()
    val accounts by viewModel.accounts.collectAsState()
    val activeAccount by viewModel.activeAccountScreenName.collectAsState()
    val tunnelState by viewModel.tunnelUiState.collectAsState()
    val tunnelErr by viewModel.tunnelError.collectAsState()
    val ctx = LocalContext.current
    val vpnPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            if (BuildConfig.SHOW_ADVANCED_SETTINGS) {
                viewModel.connectWireGuardTunnel()
            } else {
                viewModel.connectEmbeddedWireGuard()
            }
        }
    }
    val mediaClient = remember(settings) {
        graphClient.newCallBuilder(settings).build()
    }

    val js = settings.infiniteScroll || settings.hlsPlayback

    LaunchedEffect(activeAccount, settings.primaryScreenName) {
        val name = activeAccount.trim().removePrefix("@").ifEmpty {
            settings.primaryScreenName.trim().removePrefix("@")
        }
        if (name.isEmpty()) return@LaunchedEffect
        val pi = viewModel.pathInput.trim()
        if (pi == "/" || pi.isEmpty()) {
            viewModel.onPathChange("/$name")
        }
    }

    // UX: niente WebView all'avvio — Chromium solo dopo «Carica» o se c'è già HTML / caricamento (cambio account).
    var webPanelVisible by rememberSaveable { mutableStateOf(false) }
    var scheduleLoadAfterPanelOpens by remember { mutableStateOf(false) }

    val htmlReady = viewModel.html.isNotBlank()
    LaunchedEffect(viewModel.loading, htmlReady) {
        if (viewModel.loading || htmlReady) {
            webPanelVisible = true
        }
    }

    LaunchedEffect(webPanelVisible, scheduleLoadAfterPanelOpens) {
        if (webPanelVisible && scheduleLoadAfterPanelOpens) {
            repeat(2) { withFrameNanos { } }
            scheduleLoadAfterPanelOpens = false
            viewModel.loadPage()
        }
    }

    if (!BuildConfig.SHOW_ADVANCED_SETTINGS) {
        val needEmbeddedWg = viewModel.hasEmbeddedWireGuardConfig()
        if (needEmbeddedWg) {
            LaunchedEffect(Unit) {
                viewModel.refreshTunnelState()
                delay(500)
                viewModel.refreshTunnelState()
                if (viewModel.tunnelUiState.value != TunnelUiState.Up) {
                    val prep = viewModel.vpnPermissionIntent()
                    if (prep != null) {
                        vpnPermissionLauncher.launch(prep)
                    } else {
                        viewModel.connectEmbeddedWireGuard()
                    }
                }
            }
        }
        LaunchedEffect(tunnelState, activeAccount, settings.primaryScreenName, needEmbeddedWg) {
            if (needEmbeddedWg && tunnelState != TunnelUiState.Up) return@LaunchedEffect
            val name = activeAccount.trim().removePrefix("@").ifEmpty {
                settings.primaryScreenName.trim().removePrefix("@")
            }
            if (name.isEmpty()) return@LaunchedEffect
            viewModel.onPathChange("/$name")
            webPanelVisible = true
            viewModel.loadPage()
        }
    }

    Column(Modifier.fillMaxSize()) {
        LazyColumn(
            Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(0.dp),
        ) {
            item {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.app_name),
                        style = MaterialTheme.typography.titleLarge,
                    )
                    IconButton(onClick = onOpenSettings) {
                        Icon(
                            Icons.Default.Settings,
                            contentDescription = stringResource(R.string.browse_cd_open_settings),
                        )
                    }
                }
            }
            item {
                val namedAccounts = accounts.filter { it.hasUsername }
                if (namedAccounts.isNotEmpty()) {
                    var menuOpen by remember { mutableStateOf(false) }
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp),
                    ) {
                        Button(onClick = { menuOpen = true }) {
                            Text(
                                "Account: @" + (activeAccount.ifBlank { "—" }),
                            )
                        }
                        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                            namedAccounts.forEach { acc ->
                                DropdownMenuItem(
                                    text = { Text("@${acc.screenName}") },
                                    onClick = {
                                        menuOpen = false
                                        viewModel.switchActiveAccount(acc.screenName)
                                    },
                                )
                            }
                        }
                    }
                }
            }
            if (BuildConfig.SHOW_ADVANCED_SETTINGS) {
                item {
                    OutlinedTextField(
                        value = viewModel.pathInput,
                        onValueChange = viewModel::onPathChange,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        label = { Text("Percorso") },
                        placeholder = { Text("/utente o /search?q=a&f=tweets") },
                        singleLine = true,
                    )
                }
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Tunnel WireGuard", modifier = Modifier.weight(1f))
                        Switch(
                            checked = tunnelState == TunnelUiState.Up,
                            onCheckedChange = { wantUp ->
                                if (wantUp) {
                                    val i = viewModel.vpnPermissionIntent()
                                    if (i != null) vpnPermissionLauncher.launch(i)
                                    else viewModel.connectWireGuardTunnel()
                                } else {
                                    viewModel.disconnectWireGuardTunnel()
                                }
                            },
                            enabled = !viewModel.loading,
                        )
                    }
                }
            }
            item {
                tunnelErr?.let { te ->
                    Text(
                        text = te,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
            item {
                Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                    Button(
                        onClick = {
                            if (!webPanelVisible) {
                                webPanelVisible = true
                                scheduleLoadAfterPanelOpens = true
                            } else {
                                viewModel.loadPage()
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        enabled = !viewModel.loading,
                    ) {
                        Icon(Icons.Default.Search, contentDescription = null)
                        Text("Carica", modifier = Modifier.padding(start = 8.dp))
                    }
                    if (BuildConfig.SHOW_ADVANCED_SETTINGS) {
                        Button(
                            onClick = viewModel::loadRssForCurrentPath,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 4.dp),
                            enabled = !viewModel.loading && settings.enableRSS,
                        ) {
                            Text("RSS (profilo/lista → …/rss, ricerca → /search/rss)")
                        }
                    }
                    if (viewModel.nextTimelineCursor != null) {
                        Button(
                            onClick = {
                                if (!webPanelVisible) {
                                    webPanelVisible = true
                                }
                                viewModel.loadMore()
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 4.dp),
                            enabled = !viewModel.loading,
                        ) {
                            Text("Carica altro")
                        }
                    }
                }
            }
            item {
                viewModel.error?.let { err ->
                    Text(
                        text = err,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(16.dp),
                    )
                }
            }
            item {
                viewModel.rssPreview?.let { xml ->
                    Text(
                        "RSS (anteprima)",
                        style = MaterialTheme.typography.titleSmall,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    )
                    TextButton(
                        onClick = {
                            val send = Intent(Intent.ACTION_SEND).apply {
                                type = "text/xml"
                                putExtra(Intent.EXTRA_TEXT, xml)
                            }
                            ctx.startActivity(Intent.createChooser(send, "Condividi RSS"))
                        },
                        modifier = Modifier.padding(horizontal = 16.dp),
                    ) {
                        Text("Condividi feed")
                    }
                    Text(
                        text = xml.take(4000) + if (xml.length > 4000) "\n…" else "",
                        modifier = Modifier
                            .heightIn(max = 200.dp)
                            .verticalScroll(rememberScrollState())
                            .padding(16.dp),
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
            item {
                if (viewModel.loading) {
                    CircularProgressIndicator(modifier = Modifier.padding(16.dp))
                }
            }
        }
        if (webPanelVisible) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(2f),
            ) {
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { wctx ->
                        WebView(wctx).apply {
                        val webSettings = getSettings()
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                            webSettings.safeBrowsingEnabled = true
                        }
                        webSettings.loadsImagesAutomatically = true
                        webSettings.javaScriptCanOpenWindowsAutomatically = false
                        webSettings.setGeolocationEnabled(false)
                        webSettings.mixedContentMode =
                            WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                        webSettings.cacheMode = WebSettings.LOAD_DEFAULT
                        addJavascriptInterface(
                            object {
                                @JavascriptInterface
                                fun onNearEnd() {
                                    Handler(Looper.getMainLooper()).post {
                                        viewModel.onScrolledNearEnd()
                                    }
                                }
                            },
                            "NitterDroid",
                        )
                        webViewClient = object : WebViewClient() {
                            override fun shouldOverrideUrlLoading(
                                view: WebView?,
                                request: WebResourceRequest?,
                            ): Boolean {
                                val url = request?.url?.toString() ?: return false
                                if (url.startsWith("https://nitterdroid.local") ||
                                    url.startsWith("http://nitterdroid.local")
                                ) {
                                    viewModel.renderUrl(url)
                                    return true
                                }
                                return false
                            }

                            override fun shouldInterceptRequest(
                                view: WebView?,
                                request: WebResourceRequest?,
                            ): WebResourceResponse? {
                                val u = request?.url ?: return super.shouldInterceptRequest(view, request)
                                if (u.host == "nitterdroid.local") {
                                    val s = (view?.tag as? NitterDeviceSettings) ?: NitterDeviceSettings()
                                    val proxied = MediaProxyResourceLoader.intercept(
                                        u,
                                        s,
                                        mediaClient,
                                    )
                                    if (proxied != null) return proxied
                                }
                                return super.shouldInterceptRequest(view, request)
                            }
                        }
                        webSettings.javaScriptEnabled = js
                        webSettings.domStorageEnabled = js
                    }
                },
                update = { wv ->
                    wv.tag = settings
                    wv.settings.javaScriptEnabled = js
                    if (viewModel.html.isNotBlank()) {
                        wv.loadDataWithBaseURL(
                            "https://nitterdroid.local/",
                            viewModel.html,
                            "text/html",
                            "UTF-8",
                            null,
                        )
                    }
                },
                )
                if (viewModel.html.isBlank()) {
                    Box(
                        Modifier
                            .fillMaxSize()
                            .background(MaterialTheme.colorScheme.surface),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (viewModel.loading) {
                            CircularProgressIndicator()
                        }
                    }
                }
            }
        } else {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(2f)
                    .padding(horizontal = 24.dp),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = stringResource(R.string.browse_web_preview_title),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = stringResource(R.string.browse_web_preview_hint),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }
    }
}
