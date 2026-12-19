package io.github.eapzzz.tend.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsBottomHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Animation
import androidx.compose.material.icons.rounded.Autorenew
import androidx.compose.material.icons.rounded.Celebration
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Inbox
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.eapzzz.tend.R
import tend.core.Palette
import io.github.eapzzz.tend.data.Prefs
import io.github.eapzzz.tend.data.ServerConfig
import io.github.eapzzz.tend.sync.SyncWorker
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun SettingsScreen() {
    val ui = LocalUi.current
    val app = ui.app
    val context = LocalContext.current
    val prefs by app.settings.ui.collectAsStateWithLifecycle()
    val shared by ui.repo.prefs.collectAsStateWithLifecycle()
    val server by app.settings.server.collectAsStateWithLifecycle()
    val status by app.settings.status.collectAsStateWithLifecycle()
    var editingServer by remember { mutableStateOf(false) }
    var pickingTab by remember { mutableStateOf(false) }
    var license by remember { mutableStateOf<Pair<String, Int>?>(null) }
    val version = remember { runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull() ?: "?" }
    fun set(change: (Prefs) -> Prefs) = app.settings.update(change)
    fun syncNow() = ui.launch {
        val r = app.sync.sync()
        ui.toast(if (r.isSuccess) "Zsynchronizowano" else "Nie udało się: ${r.exceptionOrNull()?.message}")
    }
    val exporter = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) ui.launch {
            val json = ui.repo.export()
            val ok = withContext(Dispatchers.IO) { runCatching { context.contentResolver.openOutputStream(uri)?.use { it.write(json.toByteArray()) } != null }.getOrDefault(false) }
            ui.toast(if (ok) "Kopia zapisana" else "Nie udało się zapisać pliku")
        }
    }

    LazyColumn(Modifier.fillMaxSize().background(Ink.night)) {
        item(key = "header") { TabHeader("Ustawienia", null) }
        item(key = "body") {
            Column(Modifier.padding(horizontal = 16.dp)) {
                SectionTitle("Synchronizacja", Modifier.padding(horizontal = 6.dp))
                Group {
                    GroupRow(
                        "Serwer", icon = Icons.Rounded.Cloud, iconHue = Hue.of("sky"),
                        value = server?.url?.removePrefix("https://")?.removePrefix("http://") ?: "nie ustawiono",
                        onClick = { editingServer = true },
                    )
                    if (server != null) {
                        GroupDivider()
                        GroupRow(
                            "Synchronizuj teraz", icon = Icons.Rounded.Sync, iconHue = Hue.of("sky"),
                            sub = when {
                                status.running -> "Trwa…"
                                status.error != null -> status.error
                                status.lastSuccess != null -> "Ostatnio ${Dates.relativeTime(status.lastSuccess!!)}"
                                else -> "Jeszcze nie synchronizowano"
                            },
                            onClick = if (status.running) null else ::syncNow,
                            trailing = if (status.running) ({ CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp, color = Ink.marigold) }) else null,
                        )
                    }
                }
                Text(
                    "Wszystko zapisuje się najpierw na telefonie i działa bez internetu. Serwer tylko łączy telefon z komputerem i podaje saldo z Sure.",
                    style = MaterialTheme.typography.bodySmall, color = Ink.faint, modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp),
                )

                SectionTitle("Wygląd", Modifier.padding(horizontal = 6.dp))
                Group {
                    GroupRow("Kolor aplikacji", glyph = "palette", iconHue = Hue.of(shared.accent), value = Palette.labels[shared.accent], chevron = false)
                    Box(Modifier.padding(start = 14.dp, end = 14.dp, bottom = 12.dp)) {
                        // Recolours the app at once; tasks keep their own colours.
                        HuePicker(shared.accent) { key -> ui.launch { ui.repo.savePrefs(shared.copy(accent = key)) } }
                    }
                }
                SectionTitle("Powiadomienia", Modifier.padding(horizontal = 6.dp))
                Group {
                    GroupSwitch("Przypomnienia o zadaniach", prefs.alerts, sub = "Na początku i na końcu zadania, chyba że zadanie ma własne", icon = Icons.Rounded.Notifications, iconHue = Hue.of("coral")) { v -> set { it.copy(alerts = v) } }
                    GroupDivider()
                    GroupSwitch("Live Update", prefs.liveUpdates, sub = "Trwające zadanie z odliczaniem na ekranie blokady i w powiadomieniach", icon = Icons.Rounded.Timer, iconHue = Hue.of("sky")) { v -> set { it.copy(liveUpdates = v) } }
                }
                SectionTitle("Zadania", Modifier.padding(horizontal = 6.dp))
                Group {
                    GroupSwitch("Nowe zadania na oglądany dzień", prefs.captureToShownDay, sub = "Wyłączone: wszystko trafia do Inboxa", icon = Icons.Rounded.Inbox, iconHue = Hue.of("sky")) { v -> set { it.copy(captureToShownDay = v) } }
                    GroupDivider()
                    GroupSwitch("Zrobione widoczne w planie dnia", prefs.showDoneInPlan, icon = Icons.Rounded.TaskAlt, iconHue = Hue.of("mint")) { v -> set { it.copy(showDoneInPlan = v) } }
                    GroupDivider()
                    GroupRow("Ekran startowy", icon = Icons.Rounded.Home, iconHue = Hue.of("peach"), value = Tab.fromStored(prefs.startTab).label, onClick = { pickingTab = true })
                }

                SectionTitle("Na radarze w planie dnia", Modifier.padding(horizontal = 6.dp))
                Group {
                    GroupSwitch("Rytmy po zwykłym czasie", prefs.rhythmsOnToday, icon = Icons.Rounded.Autorenew, iconHue = Hue.of("lilac")) { v -> set { it.copy(rhythmsOnToday = v) } }
                    GroupDivider()
                    GroupSwitch("Zakupy, na które cię stać", prefs.wishesOnToday, icon = Icons.Rounded.ShoppingBag, iconHue = Hue.of("mint")) { v -> set { it.copy(wishesOnToday = v) } }
                }

                SectionTitle("Odczucie", Modifier.padding(horizontal = 6.dp))
                Group {
                    GroupSwitch("Wibracje", prefs.haptics, icon = Icons.Rounded.Vibration, iconHue = Hue.of("periwinkle")) { v -> set { it.copy(haptics = v) } }
                    GroupDivider()
                    GroupSwitch("Małe celebracje", prefs.celebrate, sub = "Iskry przy odhaczaniu i karta „Dzień ogarnięty”", icon = Icons.Rounded.Celebration, iconHue = Hue.of("coral")) { v -> set { it.copy(celebrate = v) } }
                    GroupDivider()
                    GroupSwitch("Ogranicz animacje", prefs.reducedMotion, sub = "Same przenikania, bez sprężyn i iskier", icon = Icons.Rounded.Animation, iconHue = Hue.of("slate")) { v -> set { it.copy(reducedMotion = v) } }
                }

                SectionTitle("Dane", Modifier.padding(horizontal = 6.dp))
                Group {
                    GroupRow("Zapisz kopię danych", sub = "Wszystko w jednym pliku JSON", icon = Icons.Rounded.Download, iconHue = Hue.of("teal"), onClick = { exporter.launch("tend-${LocalDate.now()}.json") })
                    GroupDivider()
                    GroupRow("Dane na tym telefonie", sub = "Bez reklam i śledzenia. Zadania i reszta trafiają tylko na twój serwer. Okładki i ceny są pobierane ze Steama i sklepów.", icon = Icons.Rounded.PhoneAndroid, chevron = false)
                }

                SectionTitle("O aplikacji", Modifier.padding(horizontal = 6.dp))
                Group {
                    GroupRow("Tend", emoji = "🌿", value = "wersja $version", chevron = false)
                    GroupDivider()
                    GroupRow("Inter", sub = "Czcionka, SIL Open Font License 1.1", icon = Icons.Rounded.TextFields, onClick = { license = "Inter" to R.raw.ofl_inter })
                    GroupDivider()
                    GroupRow("Material Symbols", sub = "Ikony, Apache License 2.0", icon = Icons.Rounded.TextFields, onClick = { license = "Material Symbols" to R.raw.apache_symbols })
                }
                Spacer(Modifier.height(40.dp))
                Spacer(Modifier.windowInsetsBottomHeight(WindowInsets.navigationBars))
            }
        }
    }

    if (editingServer) ServerSheet(server) { editingServer = false }
    if (pickingTab) StartTabSheet(prefs.startTab, { pickingTab = false }) { t -> set { it.copy(startTab = t.name) }; pickingTab = false }
    license?.let { (name, res) -> LicenseSheet(name, res) { license = null } }
}

/** Address plus the Cloudflare Access service token. The owner types the secret; it is stored encrypted. */
@Composable
private fun ServerSheet(current: ServerConfig?, onDismiss: () -> Unit) {
    val ui = LocalUi.current
    val app = ui.app
    val context = LocalContext.current
    var url by remember { mutableStateOf(current?.url ?: "https://") }
    var clientId by remember { mutableStateOf(current?.clientId.orEmpty()) }
    var secret by remember { mutableStateOf("") }
    TendSheet(onDismiss) {
        Text("Serwer Tend", style = MaterialTheme.typography.headlineMedium)
        Text("Adres i token usługi z Cloudflare Access.", style = MaterialTheme.typography.bodyMedium, color = Ink.muted)
        SectionTitle("Adres")
        SoftField(url, { url = it }, "https://tend.example.com", icon = Icons.Rounded.Link, keyboard = KeyboardOptions(keyboardType = KeyboardType.Uri))
        SectionTitle("Token usługi")
        SoftField(clientId, { clientId = it }, "Client ID", icon = Icons.Rounded.Key, keyboard = KeyboardOptions(keyboardType = KeyboardType.Ascii))
        Spacer(Modifier.height(8.dp))
        SoftField(
            secret, { secret = it }, if (current?.clientSecret?.isNotEmpty() == true) "Client Secret (bez zmian)" else "Client Secret",
            icon = Icons.Rounded.Key, keyboard = KeyboardOptions(keyboardType = KeyboardType.Password), visual = PasswordVisualTransformation(),
        )
        Text(
            "Sekret jest szyfrowany kluczem z Android Keystore i nie trafia do kopii zapasowej.",
            style = MaterialTheme.typography.bodySmall, color = Ink.faint, modifier = Modifier.padding(top = 8.dp, start = 4.dp),
        )
        Spacer(Modifier.height(20.dp))
        BigButton("Zapisz i połącz", Modifier.fillMaxWidth(), enabled = url.trim().length > 8) {
            app.settings.saveServer(url, clientId, secret.ifBlank { current?.clientSecret.orEmpty() })
            SyncWorker.schedulePeriodic(context)
            ui.launch {
                val r = app.sync.sync()
                ui.toast(if (r.isSuccess) "Połączono z serwerem" else "Nie udało się: ${r.exceptionOrNull()?.message}")
            }
            onDismiss()
        }
        if (current != null) {
            Spacer(Modifier.height(10.dp))
            Pill("Odłącz serwer", Modifier.padding(start = 4.dp)) {
                app.settings.forgetServer()
                ui.toast("Serwer odłączony. Dane zostały na telefonie.")
                onDismiss()
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StartTabSheet(current: String, onDismiss: () -> Unit, onPick: (Tab) -> Unit) {
    TendSheet(onDismiss) {
        Text("Ekran startowy", style = MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.height(14.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Tab.entries.forEach { t -> Pill(t.label, selected = t == Tab.fromStored(current)) { onPick(t) } }
        }
    }
}

@Composable
private fun LicenseSheet(name: String, res: Int, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val text = remember(res) { context.resources.openRawResource(res).bufferedReader().use { it.readText() } }
    TendSheet(onDismiss) {
        Text(name, style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.height(10.dp))
        Row(Modifier.heightIn(max = 520.dp).verticalScroll(rememberScrollState())) {
            Text(text, style = MaterialTheme.typography.bodySmall, color = Ink.muted)
        }
    }
}
