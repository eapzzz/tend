package io.github.eapzzz.tend.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.eapzzz.tend.sync.SyncWorker

@Composable
fun SettingsScreen(onBack: () -> Unit) {
    val ui = LocalUi.current
    val settings = ui.app.settings
    val server by settings.server.collectAsStateWithLifecycle()
    val status by settings.status.collectAsStateWithLifecycle()
    var url by remember { mutableStateOf(server?.url ?: "https://") }
    var clientId by remember { mutableStateOf(server?.clientId.orEmpty()) }
    var secret by remember { mutableStateOf("") }

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(Modifier.statusBarsPadding().navigationBarsPadding().imePadding().verticalScroll(rememberScrollState())) {
            Row(Modifier.padding(start = 4.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Wróć") }
                Text("Ustawienia", style = MaterialTheme.typography.headlineMedium)
            }
            Column(Modifier.padding(horizontal = 20.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Serwer", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Aplikacja działa w pełni bez serwera. Serwer daje kopię w homelabie, wersję na komputerze i saldo z Sure. " +
                        "Dostęp chroni Cloudflare Access: wpisz dane tokenu serwisowego (Service Token).",
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(url, { url = it }, label = { Text("Adres serwera") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri), modifier = Modifier.fillMaxWidth())
                OutlinedTextField(clientId, { clientId = it }, label = { Text("CF-Access-Client-Id") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(
                    secret, { secret = it }, singleLine = true, visualTransformation = PasswordVisualTransformation(),
                    label = { Text("CF-Access-Client-Secret") },
                    placeholder = { if (server?.clientSecret?.isNotEmpty() == true) Text("zapisany — zostaw puste, by nie zmieniać") },
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Button(
                        onClick = {
                            settings.saveServer(url, clientId, secret.ifBlank { server?.clientSecret.orEmpty() })
                            secret = ""
                            SyncWorker.schedulePeriodic(ui.app)
                            ui.launch { ui.app.sync.sync() }
                        },
                        enabled = url.startsWith("http") && url.length > 10,
                    ) { Text("Zapisz i połącz") }
                    FilledTonalButton(onClick = { ui.launch { ui.app.sync.sync() } }, enabled = server != null && !status.running) {
                        Icon(Icons.Rounded.Sync, null)
                        Spacer(Modifier.width(6.dp))
                        Text(if (status.running) "Synchronizuję…" else "Synchronizuj")
                    }
                }
                Text(
                    when {
                        server == null -> "Nie połączono — dane są tylko na telefonie."
                        status.error != null -> "Błąd: ${status.error}"
                        status.lastSuccess != null -> "Ostatnia synchronizacja: ${Dates.relativeTime(status.lastSuccess!!)}"
                        else -> "Jeszcze nie synchronizowano."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (status.error != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.padding(top = 16.dp))
                Text("Tend 0.1.0 · wersja rozwojowa", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
