package dev.privater.nitterdroid.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dev.privater.nitterdroid.BuildConfig
import dev.privater.nitterdroid.R
import dev.privater.nitterdroid.settings.DefaultMediaView
import dev.privater.nitterdroid.settings.GalleryColumnSize
import dev.privater.nitterdroid.ui.SettingsViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    onRedoOnboarding: () -> Unit = {},
    onNavigateAccounts: () -> Unit = {},
) {
    val ctx = LocalContext.current
    val s by viewModel.settings.collectAsState()
    val mailboxLoading by viewModel.mailboxLoading.collectAsState()
    val mailboxStatus by viewModel.mailboxStatus.collectAsState()
    val mailboxError by viewModel.mailboxError.collectAsState()
    var mailboxNameDraft by rememberSaveable { mutableStateOf("") }

    LaunchedEffect(Unit) {
        viewModel.reloadSessionsFromDisk()
    }

    LazyColumn(Modifier.fillMaxWidth()) {
        item { SectionTitle("Account") }
        item {
            OutlinedTextField(
                value = s.activeAccountScreenName.ifBlank { "—" },
                onValueChange = {},
                readOnly = true,
                label = { Text("Account attivo (Browse / Graph)") },
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp).fillMaxWidth(),
                singleLine = true,
            )
        }
        item {
            Button(
                onClick = onNavigateAccounts,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp).fillMaxWidth(),
            ) {
                Text(
                    if (BuildConfig.SHOW_ADVANCED_SETTINGS) {
                        "Gestisci account, pool sessioni, WireGuard per account"
                    } else {
                        "Gestisci account"
                    },
                )
            }
        }
        item { SectionTitle("Profilo X · alias email") }
        item {
            Text(
                stringResource(R.string.settings_mailbox_help),
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
            )
        }
        item {
            OutlinedTextField(
                value = mailboxNameDraft,
                onValueChange = { mailboxNameDraft = it },
                label = { Text(stringResource(R.string.mailbox_name_label)) },
                placeholder = { Text(stringResource(R.string.mailbox_name_hint)) },
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp).fillMaxWidth(),
                singleLine = true,
            )
        }
        item {
            if (s.verificationAliasEmail.isNotBlank()) {
                OutlinedTextField(
                    value = s.verificationAliasEmail,
                    onValueChange = {},
                    readOnly = true,
                    label = { Text(stringResource(R.string.settings_mailbox_alias_label)) },
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp).fillMaxWidth(),
                    trailingIcon = {
                        IconButton(onClick = {
                            val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cm.setPrimaryClip(
                                ClipData.newPlainText("alias", s.verificationAliasEmail),
                            )
                        }) {
                            Icon(Icons.Default.ContentCopy, contentDescription = null)
                        }
                    },
                )
            }
        }
        item {
            Button(
                onClick = { viewModel.requestMailboxAlias(mailboxNameDraft) },
                enabled = !mailboxLoading,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp).fillMaxWidth(),
            ) {
                Text(stringResource(R.string.settings_mailbox_create))
            }
        }
        if (mailboxStatus.isNotBlank() || !mailboxError.isNullOrBlank()) {
            item {
                Column(Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                    if (mailboxStatus.isNotBlank()) {
                        Text(
                            mailboxStatus,
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                    mailboxError?.let { err ->
                        Text(
                            err,
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(top = 4.dp),
                        )
                    }
                }
            }
        }
        item {
            Button(
                onClick = { viewModel.prepareRedoOnboarding(onRedoOnboarding) },
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp).fillMaxWidth(),
            ) {
                Text("Rifai onboarding X")
            }
        }
        if (BuildConfig.SHOW_ADVANCED_SETTINGS) {
        item { SectionTitle("Server (link generati)") }
        item {
            OutlinedTextField(
                value = s.hostname,
                onValueChange = { v -> viewModel.patchSettings { it.copy(hostname = v) } },
                label = { Text("Hostname (come nitter.conf)") },
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp).fillMaxWidth(),
                singleLine = true,
            )
        }
        item {
            OutlinedTextField(
                value = s.title,
                onValueChange = { v -> viewModel.patchSettings { it.copy(title = v) } },
                label = { Text("Titolo app / pagine") },
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp).fillMaxWidth(),
                singleLine = true,
            )
        }
        item {
            LabeledSwitch(
                label = "HTTPS per link generati",
                checked = s.useHttpsForGeneratedLinks,
                onCheckedChange = { c -> viewModel.patchSettings { it.copy(useHttpsForGeneratedLinks = c) } },
            )
        }

        item { SectionTitle("Cache (locale)") }
        item {
            IntField(
                label = "listMinutes",
                value = s.listMinutes,
                onChange = { v -> viewModel.patchSettings { it.copy(listMinutes = v) } },
            )
        }
        item {
            IntField(
                label = "rssMinutes",
                value = s.rssMinutes,
                onChange = { v -> viewModel.patchSettings { it.copy(rssMinutes = v) } },
            )
        }

        item { SectionTitle("Config") }
        item {
            OutlinedTextField(
                value = s.hmacKey,
                onValueChange = { v -> viewModel.patchSettings { it.copy(hmacKey = v) } },
                label = { Text("hmacKey (firma URL media)") },
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp).fillMaxWidth(),
                singleLine = true,
            )
        }
        item {
            LabeledSwitch("base64Media", s.base64Media) { c ->
                viewModel.patchSettings { it.copy(base64Media = c) }
            }
        }
        item {
            LabeledSwitch("enableRSS", s.enableRSS) { c ->
                viewModel.patchSettings { it.copy(enableRSS = c) }
            }
        }
        item {
            LabeledSwitch("enableRSSUserTweets", s.enableRSSUserTweets) { c ->
                viewModel.patchSettings { it.copy(enableRSSUserTweets = c) }
            }
        }
        item {
            LabeledSwitch("enableRSSUserReplies", s.enableRSSUserReplies) { c ->
                viewModel.patchSettings { it.copy(enableRSSUserReplies = c) }
            }
        }
        item {
            LabeledSwitch("enableRSSUserMedia", s.enableRSSUserMedia) { c ->
                viewModel.patchSettings { it.copy(enableRSSUserMedia = c) }
            }
        }
        item {
            LabeledSwitch("enableRSSSearch", s.enableRSSSearch) { c ->
                viewModel.patchSettings { it.copy(enableRSSSearch = c) }
            }
        }
        item {
            LabeledSwitch("enableRSSList", s.enableRSSList) { c ->
                viewModel.patchSettings { it.copy(enableRSSList = c) }
            }
        }
        item {
            LabeledSwitch("enableDebug", s.enableDebug) { c ->
                viewModel.patchSettings { it.copy(enableDebug = c) }
            }
        }
        item {
            OutlinedTextField(
                value = s.proxy,
                onValueChange = { v -> viewModel.patchSettings { it.copy(proxy = v) } },
                label = { Text("proxy (http/https)") },
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp).fillMaxWidth(),
                singleLine = true,
            )
        }
        item {
            OutlinedTextField(
                value = s.proxyAuth,
                onValueChange = { v -> viewModel.patchSettings { it.copy(proxyAuth = v) } },
                label = { Text("proxyAuth") },
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp).fillMaxWidth(),
                singleLine = true,
            )
        }
        item {
            OutlinedTextField(
                value = s.apiProxy,
                onValueChange = { v -> viewModel.patchSettings { it.copy(apiProxy = v) } },
                label = { Text("apiProxy (nitter-proxy)") },
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp).fillMaxWidth(),
                singleLine = true,
            )
        }
        item { SectionTitle("Tunnel WireGuard (in-app, 1 tap su Browse)") }
        item {
            Text(
                "Fallback globale se un account non ha config dedicata (schermata Account).",
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
            )
        }
        item {
            OutlinedTextField(
                value = s.wireGuardConfig,
                onValueChange = { v -> viewModel.patchSettings { it.copy(wireGuardConfig = v) } },
                label = { Text("Config WireGuard (formato wg-quick)") },
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp).fillMaxWidth(),
                minLines = 8,
                maxLines = 24,
            )
        }
        item {
            Text(
                "Se manca IncludedApplications, viene aggiunto solo per questo pacchetto. Non usare insieme ExcludedApplications. Con tunnel attivo puoi lasciare vuoto il proxy HTTP.",
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
            )
        }
        item {
            LabeledSwitch("disableTid", s.disableTid) { c ->
                viewModel.patchSettings { it.copy(disableTid = c) }
            }
        }
        item {
            IntField("maxConcurrentReqs", s.maxConcurrentReqs) { v ->
                viewModel.patchSettings { it.copy(maxConcurrentReqs = v) }
            }
        }
        item {
            IntField("maxRetries", s.maxRetries) { v ->
                viewModel.patchSettings { it.copy(maxRetries = v) }
            }
        }
        item {
            LongField("retryDelayMs", s.retryDelayMs) { v ->
                viewModel.patchSettings { it.copy(retryDelayMs = v) }
            }
        }

        item { SectionTitle("Preferenze (come prefs_impl.nim)") }
        item {
            OutlinedTextField(
                value = s.theme,
                onValueChange = { v -> viewModel.patchSettings { it.copy(theme = v) } },
                label = { Text("Theme") },
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp).fillMaxWidth(),
                singleLine = true,
            )
        }
        item { LabeledSwitch("Infinite scrolling", s.infiniteScroll) { c -> viewModel.patchSettings { it.copy(infiniteScroll = c) } } }
        item { LabeledSwitch("Sticky profile", s.stickyProfile) { c -> viewModel.patchSettings { it.copy(stickyProfile = c) } } }
        item { LabeledSwitch("Sticky navbar", s.stickyNav) { c -> viewModel.patchSettings { it.copy(stickyNav = c) } } }
        item { LabeledSwitch("Bidirectional text", s.bidiSupport) { c -> viewModel.patchSettings { it.copy(bidiSupport = c) } } }
        item { LabeledSwitch("Hide tweet stats", s.hideTweetStats) { c -> viewModel.patchSettings { it.copy(hideTweetStats = c) } } }
        item { LabeledSwitch("Hide profile banner", s.hideBanner) { c -> viewModel.patchSettings { it.copy(hideBanner = c) } } }
        item { LabeledSwitch("Hide pinned tweets", s.hidePins) { c -> viewModel.patchSettings { it.copy(hidePins = c) } } }
        item { LabeledSwitch("Hide replies", s.hideReplies) { c -> viewModel.patchSettings { it.copy(hideReplies = c) } } }
        item { LabeledSwitch("Hide community notes", s.hideCommunityNotes) { c -> viewModel.patchSettings { it.copy(hideCommunityNotes = c) } } }
        item { LabeledSwitch("Square avatars", s.squareAvatars) { c -> viewModel.patchSettings { it.copy(squareAvatars = c) } } }
        item { LabeledSwitch("MP4 playback (gif)", s.mp4Playback) { c -> viewModel.patchSettings { it.copy(mp4Playback = c) } } }
        item { LabeledSwitch("HLS playback", s.hlsPlayback) { c -> viewModel.patchSettings { it.copy(hlsPlayback = c) } } }
        item { LabeledSwitch("Proxy videos (locale)", s.proxyVideos) { c -> viewModel.patchSettings { it.copy(proxyVideos = c) } } }
        item { LabeledSwitch("Mute videos", s.muteVideos) { c -> viewModel.patchSettings { it.copy(muteVideos = c) } } }
        item { LabeledSwitch("Autoplay gifs", s.autoplayGifs) { c -> viewModel.patchSettings { it.copy(autoplayGifs = c) } } }
        item { LabeledSwitch("Compact gallery", s.compactGallery) { c -> viewModel.patchSettings { it.copy(compactGallery = c) } } }

        item {
            EnumDropdown(
                label = "Gallery column size",
                options = GalleryColumnSize.entries,
                selected = s.gallerySize,
                labelOf = { it.label },
                onSelect = { e -> viewModel.patchSettings { it.copy(gallerySize = e) } },
            )
        }
        item {
            EnumDropdown(
                label = "Default media view",
                options = DefaultMediaView.entries,
                selected = s.defaultMediaView,
                labelOf = { it.label },
                onSelect = { e -> viewModel.patchSettings { it.copy(defaultMediaView = e) } },
            )
        }
        item {
            OutlinedTextField(
                value = s.replaceTwitter,
                onValueChange = { v -> viewModel.patchSettings { it.copy(replaceTwitter = v) } },
                label = { Text("Twitter → Nitter host") },
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp).fillMaxWidth(),
                singleLine = true,
            )
        }
        item {
            OutlinedTextField(
                value = s.replaceYouTube,
                onValueChange = { v -> viewModel.patchSettings { it.copy(replaceYouTube = v) } },
                label = { Text("YouTube → Piped/Invidious") },
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp).fillMaxWidth(),
                singleLine = true,
            )
        }
        item {
            OutlinedTextField(
                value = s.replaceReddit,
                onValueChange = { v -> viewModel.patchSettings { it.copy(replaceReddit = v) } },
                label = { Text("Reddit → Teddit/Libreddit") },
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp).fillMaxWidth(),
                singleLine = true,
            )
        }

        item { SectionTitle("Profilo X (solo lettura)") }
        item {
            OutlinedTextField(
                value = s.primaryScreenName.ifBlank { "—" },
                onValueChange = {},
                readOnly = true,
                label = { Text("Profilo fisso (@screen)") },
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp).fillMaxWidth(),
                singleLine = true,
            )
        }

        item { SectionTitle("Sessioni (JSONL, cifrato)") }
        item {
            Text(
                "Una sessione per riga, come il file richiesto da Nitter. Wiki: github.com/zedeus/nitter/wiki/Creating-session-tokens",
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
            )
        }
        item {
            OutlinedTextField(
                value = viewModel.sessionsJsonl,
                onValueChange = viewModel::onSessionsJsonlChange,
                label = { Text("sessions.jsonl") },
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp).fillMaxWidth(),
                minLines = 5,
            )
        }
        item {
            Button(
                onClick = viewModel::saveSessionsJsonl,
                modifier = Modifier.padding(16.dp).fillMaxWidth(),
            ) {
                Text("Salva sessioni")
            }
        }
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleMedium,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 4.dp),
    )
}

@Composable
private fun LabeledSwitch(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun IntField(
    label: String,
    value: Int,
    onChange: (Int) -> Unit,
) {
    var text by remember(value) { mutableStateOf(value.toString()) }
    OutlinedTextField(
        value = text,
        onValueChange = { t ->
            text = t
            t.toIntOrNull()?.let(onChange)
        },
        label = { Text(label) },
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp).fillMaxWidth(),
        singleLine = true,
    )
}

@Composable
private fun LongField(
    label: String,
    value: Long,
    onChange: (Long) -> Unit,
) {
    var text by remember(value) { mutableStateOf(value.toString()) }
    OutlinedTextField(
        value = text,
        onValueChange = { t ->
            text = t
            t.toLongOrNull()?.let(onChange)
        },
        label = { Text(label) },
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp).fillMaxWidth(),
        singleLine = true,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun <T : Enum<T>> EnumDropdown(
    label: String,
    options: List<T>,
    selected: T,
    labelOf: (T) -> String,
    onSelect: (T) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = !expanded },
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp).fillMaxWidth(),
    ) {
        OutlinedTextField(
            value = labelOf(selected),
            onValueChange = {},
            readOnly = true,
            label = { Text(label) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            modifier = Modifier.menuAnchor().fillMaxWidth(),
        )
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
        ) {
            options.forEach { opt ->
                DropdownMenuItem(
                    text = { Text(labelOf(opt)) },
                    onClick = {
                        onSelect(opt)
                        expanded = false
                    },
                )
            }
        }
    }
}
