package dev.privater.nitterdroid.ui.screens

import android.annotation.SuppressLint
import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import android.text.method.LinkMovementMethod
import android.webkit.CookieManager
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.TextView
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.Surface
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.text.HtmlCompat
import dev.privater.nitterdroid.BuildConfig
import dev.privater.nitterdroid.R
import dev.privater.nitterdroid.onboarding.OnboardingStep
import dev.privater.nitterdroid.onboarding.OnboardingViewModel
import dev.privater.nitterdroid.onboarding.XLoginCustomTabs
import kotlinx.coroutines.delay

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun OnboardingScreen(
    viewModel: OnboardingViewModel,
    onFinished: () -> Unit,
) {
    val ctx = LocalContext.current
    val settings by viewModel.settings.collectAsState()
    val step by viewModel.step.collectAsState()
    val navUrl by viewModel.webNavigateUrl.collectAsState()
    val screenName by viewModel.screenNameOverride.collectAsState()
    val manualUrl by viewModel.manualVerifyUrl.collectAsState()
    val status by viewModel.statusMessage.collectAsState()
    val err by viewModel.error.collectAsState()
    val vpnBusy by viewModel.vpnBusy.collectAsState()

    var webViewHolder by remember { mutableStateOf<WebView?>(null) }
    var showPrivacyDialog by remember { mutableStateOf(false) }
    var mailboxNameDraft by rememberSaveable { mutableStateOf("") }
    var verifySectionExpanded by rememberSaveable { mutableStateOf(false) }

    val vpnPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            viewModel.continueAfterVpnPermission()
        }
    }

    LaunchedEffect(navUrl, webViewHolder) {
        val u = navUrl ?: return@LaunchedEffect
        val wv = webViewHolder ?: return@LaunchedEffect
        wv.loadUrl(u)
        viewModel.consumeWebNavigateUrl()
    }

    LaunchedEffect(step) {
        if (step == OnboardingStep.Mailbox) {
            viewModel.onMailboxStepEntered()
        }
    }

    val privacyHtml = remember {
        runCatching {
            ctx.assets.open("privacy_onboarding.html").bufferedReader().use { it.readText() }
        }.getOrDefault("")
    }
    val privacySpanned = remember(privacyHtml) {
        HtmlCompat.fromHtml(privacyHtml, HtmlCompat.FROM_HTML_MODE_COMPACT)
    }

    var hasNavigatedAway by remember { mutableStateOf(false) }
    LaunchedEffect(step) {
        if (step == OnboardingStep.Done && !hasNavigatedAway) {
            hasNavigatedAway = true
            delay(400)
            onFinished()
        }
    }

    val birdBg = Color(0xFF0F1419)
    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
    ) {
        Column(Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.65f))
                    .padding(horizontal = 20.dp, vertical = 18.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(58.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(birdBg),
                    contentAlignment = Alignment.Center,
                ) {
                    Image(
                        painter = painterResource(R.drawable.ic_launcher_foreground),
                        contentDescription = null,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(7.dp),
                        contentScale = ContentScale.Fit,
                    )
                }
                Spacer(Modifier.width(16.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = ctx.getString(R.string.onboarding_title),
                        style = MaterialTheme.typography.headlineSmall,
                    )
                    Text(
                        text = ctx.getString(R.string.onboarding_tagline),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
            }
            LazyColumn(
                Modifier
                    .then(
                        when (step) {
                            OnboardingStep.XWeb -> Modifier.weight(0.42f)
                            OnboardingStep.Done -> Modifier.weight(1f)
                            else -> Modifier.weight(1f)
                        },
                    )
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 16.dp),
            ) {
                when (step) {
                    OnboardingStep.Consent -> {
                        item {
                            Text(
                                text = ctx.getString(R.string.onboarding_consent_title),
                                style = MaterialTheme.typography.titleLarge,
                            )
                        }
                        item {
                            Text(
                                text = ctx.getString(R.string.onboarding_consent_body),
                                modifier = Modifier.padding(top = 8.dp),
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                        item {
                            Text(
                                text = ctx.getString(R.string.data_safety_play_summary),
                                modifier = Modifier.padding(top = 8.dp),
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                        item {
                            TextButton(onClick = { showPrivacyDialog = true }) {
                                Text(ctx.getString(R.string.onboarding_read_privacy))
                            }
                        }
                        item {
                            Button(
                                onClick = viewModel::acceptConsent,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 16.dp),
                            ) {
                                Text(ctx.getString(R.string.onboarding_consent_accept))
                            }
                        }
                    }
                    OnboardingStep.VpnSetup -> {
                        item {
                            Text(
                                text = ctx.getString(R.string.onboarding_vpn_title),
                                style = MaterialTheme.typography.titleLarge,
                            )
                        }
                        item {
                            Text(
                                text = ctx.getString(R.string.onboarding_vpn_body),
                                modifier = Modifier.padding(top = 8.dp),
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                        item {
                            Button(
                                onClick = {
                                    val i = viewModel.vpnPermissionIntent()
                                    if (i != null) vpnPermissionLauncher.launch(i)
                                    else viewModel.continueAfterVpnPermission()
                                },
                                enabled = !vpnBusy,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 16.dp),
                            ) {
                                Text(
                                    if (vpnBusy) {
                                        ctx.getString(R.string.onboarding_vpn_connecting)
                                    } else {
                                        ctx.getString(R.string.onboarding_vpn_button)
                                    },
                                )
                            }
                        }
                    }
                    OnboardingStep.Mailbox -> {
                        item {
                            Column(Modifier.fillMaxWidth()) {
                                Text(
                                    text = ctx.getString(R.string.onboarding_mailbox_title),
                                    style = MaterialTheme.typography.titleLarge,
                                )
                                Text(
                                    text = ctx.getString(R.string.onboarding_mailbox_body),
                                    modifier = Modifier.padding(top = 8.dp),
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                                OutlinedTextField(
                                    value = mailboxNameDraft,
                                    onValueChange = { mailboxNameDraft = it },
                                    label = { Text(ctx.getString(R.string.mailbox_name_label)) },
                                    placeholder = { Text(ctx.getString(R.string.mailbox_name_hint)) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 8.dp),
                                    singleLine = true,
                                )
                                if (settings.verificationAliasEmail.isNotBlank()) {
                                    OutlinedTextField(
                                        value = settings.verificationAliasEmail,
                                        onValueChange = {},
                                        readOnly = true,
                                        label = { Text("Alias email") },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(top = 8.dp),
                                        trailingIcon = {
                                            IconButton(onClick = {
                                                val cm =
                                                    ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                                cm.setPrimaryClip(
                                                    ClipData.newPlainText("alias", settings.verificationAliasEmail),
                                                )
                                            }) {
                                                Icon(Icons.Default.ContentCopy, contentDescription = null)
                                            }
                                        },
                                    )
                                }
                                Button(
                                    onClick = { viewModel.requestMailboxFromServer(mailboxNameDraft) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 12.dp),
                                ) {
                                    Text(ctx.getString(R.string.onboarding_request_alias))
                                }
                                if (BuildConfig.SHOW_ADVANCED_SETTINGS) {
                                    Button(
                                        onClick = viewModel::goToWebStep,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(top = 8.dp),
                                    ) {
                                        Text(ctx.getString(R.string.onboarding_continue_to_x))
                                    }
                                }
                            }
                        }
                    }
                    OnboardingStep.XWeb, OnboardingStep.Done -> {
                        item {
                            Column(Modifier.fillMaxWidth()) {
                                Text(
                                    text = ctx.getString(R.string.onboarding_web_title),
                                    style = MaterialTheme.typography.titleLarge,
                                )
                                Text(
                                    text = ctx.getString(R.string.onboarding_web_hint),
                                    modifier = Modifier.padding(top = 8.dp),
                                    style = MaterialTheme.typography.bodySmall,
                                )
                                if (BuildConfig.SHOW_ADVANCED_SETTINGS) {
                                    OutlinedTextField(
                                        value = screenName,
                                        onValueChange = viewModel::setScreenNameOverride,
                                        label = { Text(ctx.getString(R.string.onboarding_screen_name_hint)) },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(top = 8.dp),
                                        singleLine = true,
                                    )
                                }
                                TextButton(
                                    onClick = { verifySectionExpanded = !verifySectionExpanded },
                                    modifier = Modifier.padding(top = 4.dp),
                                ) {
                                    Text(stringResource(R.string.onboarding_verify_optional_expand))
                                }
                                if (verifySectionExpanded) {
                                    OutlinedTextField(
                                        value = manualUrl,
                                        onValueChange = viewModel::setManualVerifyUrl,
                                        label = { Text(ctx.getString(R.string.onboarding_manual_link_hint)) },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(top = 8.dp),
                                        singleLine = true,
                                    )
                                    Button(
                                        onClick = viewModel::openManualVerifyLink,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(top = 8.dp),
                                    ) {
                                        Text(ctx.getString(R.string.onboarding_open_manual_link))
                                    }
                                }
                                if (BuildConfig.SHOW_ADVANCED_SETTINGS) {
                                    TextButton(
                                        onClick = { XLoginCustomTabs.openLoginFlow(ctx) },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(top = 4.dp),
                                    ) {
                                        Text(stringResource(R.string.onboarding_open_login_browser_tab))
                                    }
                                }
                                Button(
                                    onClick = viewModel::tryCaptureFromGlobalCookies,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 12.dp),
                                ) {
                                    Text(ctx.getString(R.string.onboarding_save_session))
                                }
                            }
                        }
                    }
                }
                if (status.isNotBlank()) {
                    item {
                        Text(
                            text = status,
                            modifier = Modifier.padding(top = 8.dp),
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
                err?.let { e ->
                    item {
                        Text(
                            text = e,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.padding(top = 8.dp),
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            }
        if (showPrivacyDialog) {
            AlertDialog(
                onDismissRequest = { showPrivacyDialog = false },
                confirmButton = {
                    TextButton(onClick = { showPrivacyDialog = false }) {
                        Text(ctx.getString(R.string.onboarding_close))
                    }
                },
                title = { Text(ctx.getString(R.string.legal_privacy_html_title)) },
                text = {
                    AndroidView(
                        factory = { wctx ->
                            TextView(wctx).apply {
                                movementMethod = LinkMovementMethod.getInstance()
                                text = privacySpanned
                                setTextIsSelectable(true)
                            }
                        },
                        update = { tv -> tv.text = privacySpanned },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 360.dp),
                    )
                },
            )
        }
        if (step == OnboardingStep.XWeb) {
            AndroidView(
                factory = { wctx ->
                    WebView(wctx).apply {
                        val webSettings = getSettings()
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                            webSettings.safeBrowsingEnabled = true
                        }
                        webSettings.javaScriptEnabled = true
                        webSettings.loadsImagesAutomatically = false
                        webSettings.javaScriptCanOpenWindowsAutomatically = false
                        webSettings.setGeolocationEnabled(false)
                        webSettings.mixedContentMode =
                            WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                        webSettings.cacheMode = WebSettings.LOAD_DEFAULT
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                            setRendererPriorityPolicy(
                                WebView.RENDERER_PRIORITY_BOUND,
                                true,
                            )
                        }
                        CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
                        CookieManager.getInstance().setAcceptCookie(true)
                        webViewClient = object : WebViewClient() {
                            override fun shouldOverrideUrlLoading(
                                view: WebView?,
                                request: WebResourceRequest?,
                            ): Boolean = false

                            override fun onPageFinished(view: WebView?, url: String?) {
                                url?.let { viewModel.onPageFinished(it) }
                            }
                        }
                        loadUrl("https://x.com/i/flow/login")
                        webViewHolder = this
                    }
                },
                update = { wv -> webViewHolder = wv },
                onRelease = { wv ->
                    webViewHolder = null
                    wv.stopLoading()
                    wv.loadDataWithBaseURL(null, "", "text/html", "utf-8", null)
                    wv.clearHistory()
                    wv.removeAllViews()
                    wv.destroy()
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .heightIn(min = 280.dp),
            )
        }
        }
    }
}
