package dev.privater.nitterdroid.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import dev.privater.nitterdroid.BuildConfig
import dev.privater.nitterdroid.ui.AccountsViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccountsScreen(
    viewModel: AccountsViewModel,
    onAddAccount: () -> Unit,
    onBackToBrowse: () -> Unit,
) {
    val accounts by viewModel.accounts.collectAsState()
    val active by viewModel.activeAccountScreenName.collectAsState()
    val settings by viewModel.settings.collectAsState()
    var removeTarget by remember { mutableStateOf<String?>(null) }

    removeTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { removeTarget = null },
            title = { Text("Rimuovi account") },
            text = { Text("Rimuovere @${target.trim().removePrefix("@")} e le sue sessioni da questo dispositivo?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.removeAccount(target)
                        removeTarget = null
                    },
                ) { Text("Rimuovi") }
            },
            dismissButton = {
                TextButton(onClick = { removeTarget = null }) { Text("Annulla") }
            },
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Account") },
                navigationIcon = {
                    IconButton(onClick = onBackToBrowse) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Indietro")
                    }
                },
            )
        },
    ) { padding ->
        LazyColumn(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp),
        ) {
            item {
                Text(
                    "Account attivo: ${active.ifBlank { "—" }}",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(vertical = 8.dp),
                )
                if (BuildConfig.SHOW_ADVANCED_SETTINGS) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "Pool sessioni globale (stile Nitter server)",
                            modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Switch(
                            checked = settings.sessionPoolFallbackAll,
                            onCheckedChange = viewModel::setSessionPoolFallbackAll,
                        )
                    }
                    Text(
                        "Disattivato: solo la sessione dell'account attivo (consigliato con piu account).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(bottom = 12.dp),
                    )
                }
                Button(
                    onClick = onAddAccount,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 16.dp),
                ) {
                    Text("Aggiungi account X")
                }
            }
            items(accounts, key = { it.screenName.ifEmpty { "id:${it.id}" } }) { acc ->
                if (!acc.hasUsername) return@items
                AccountRow(
                    accScreen = acc.screenName,
                    kindLabel = acc.kind.name.lowercase(),
                    isActive = acc.screenName.equals(active, ignoreCase = true),
                    wgDraft = viewModel.wireGuardForAccount(settings, acc.screenName),
                    onSetActive = { viewModel.setActiveAccount(acc.screenName) },
                    onRemove = { removeTarget = acc.screenName },
                    onSaveWg = { cfg -> viewModel.saveWireGuardForAccount(acc.screenName, cfg) },
                    showWireGuardSection = BuildConfig.SHOW_ADVANCED_SETTINGS,
                )
            }
        }
    }
}

@Composable
private fun AccountRow(
    accScreen: String,
    kindLabel: String,
    isActive: Boolean,
    wgDraft: String,
    onSetActive: () -> Unit,
    onRemove: () -> Unit,
    onSaveWg: (String) -> Unit,
    showWireGuardSection: Boolean,
) {
    var expanded by remember { mutableStateOf(false) }
    var wgText by remember(wgDraft, expanded) { mutableStateOf(wgDraft) }
    Card(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
    ) {
        Column(Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("@$accScreen", style = MaterialTheme.typography.titleSmall)
                    Text("sessione: $kindLabel", style = MaterialTheme.typography.bodySmall)
                }
                if (!isActive) {
                    TextButton(onClick = onSetActive) { Text("Attiva") }
                } else {
                    Text("Attivo", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                }
            }
            Row(Modifier.fillMaxWidth()) {
                TextButton(onClick = onRemove) { Text("Rimuovi") }
                if (showWireGuardSection) {
                    TextButton(
                        onClick = {
                            expanded = !expanded
                            if (!expanded) wgText = wgDraft
                        },
                    ) {
                        Icon(
                            if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                            contentDescription = null,
                        )
                        Text("WireGuard", modifier = Modifier.padding(start = 4.dp))
                    }
                }
            }
            if (showWireGuardSection && expanded) {
                OutlinedTextField(
                    value = wgText,
                    onValueChange = { wgText = it },
                    label = { Text("wg-quick (opzionale per questo account)") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp),
                    minLines = 4,
                )
                Button(
                    onClick = { onSaveWg(wgText) },
                    modifier = Modifier.padding(top = 8.dp),
                ) {
                    Text("Salva tunnel per @$accScreen")
                }
            }
        }
    }
}
