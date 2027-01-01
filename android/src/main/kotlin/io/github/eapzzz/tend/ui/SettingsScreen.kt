package io.github.eapzzz.tend.ui

import android.app.StatusBarManager
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.graphics.drawable.Icon
import io.github.eapzzz.tend.R
import io.github.eapzzz.tend.widget.AddTile
import io.github.eapzzz.tend.widget.AddWidgetReceiver
import io.github.eapzzz.tend.widget.TodayWidgetReceiver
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
    var dayEdit by remember { mutableStateOf<String?>(null) }
    val alarm = app.alarm.at.collectAsStateWithLifecycle().value.takeIf { !ui.data.demo }
    val feed by ui.data.feed.collectAsStateWithLifecycle()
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

    val demoSwitch: @Composable () -> Unit = {
        GroupSwitch(
            "Tryb demo", prefs.demo,
            sub = if (ui.data.demo) "Dane są zmyślone. Twoje są bezpieczne i wrócą po wyłączeniu; przypomnienia i widżety cały czas biorą je same." else "Zmyślone dane, żeby pokazać Tend innym. Twoje zostają nietknięte.",
            glyph = "theater_comedy", iconHue = Hue.of("coral"), onChange = ui::showDemo,
        )
    }

    LazyColumn(Modifier.fillMaxSize().background(Ink.night)) {
        item(key = "header") { TabHeader("Ustawienia", null) }
        item(key = "body") {
            Column(Modifier.padding(horizontal = 16.dp)) {
                // The server's address is nobody else's business.
                if (ui.data.demo) {
                    SectionTitle("Pokaz", Modifier.padding(horizontal = 6.dp))
                    Group { demoSwitch() }
                } else {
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
                }

                SectionTitle("Dzień", Modifier.padding(horizontal = 6.dp))
                val day = shared.day
                fun setDay(d: tend.core.DayBounds) = ui.launch { ui.repo.savePrefs(shared.copy(day = d)) }
                Group {
                    GroupSwitch("Pobudka i dobranoc", day.on, sub = "Każdy dzień w planie zaczyna się pobudką i kończy dobranocą. Bez powiadomień.", glyph = "wb_twilight", iconHue = Hue.of("marigold")) { v -> setDay(day.copy(on = v)) }
                    androidx.compose.animation.AnimatedVisibility(day.on, enter = androidx.compose.animation.expandVertically(Motion.spatial()) + androidx.compose.animation.fadeIn(), exit = androidx.compose.animation.shrinkVertically(Motion.spatial()) + androidx.compose.animation.fadeOut()) {
                        Column {
                            GroupDivider()
                            GroupSwitch(
                                "Pobudka z budzika", day.fromAlarm,
                                sub = "Bierze godzinę z Daybreak albo z budzika w telefonie i pamięta ją przez cały dzień. " + (alarm?.let { "Najbliższy: ${Dates.short(java.time.LocalDate.of(it.year, it.month.ordinal + 1, it.day))} ${"%02d:%02d".format(it.hour, it.minute)}." } ?: "Teraz żaden nie jest ustawiony."),
                                glyph = "alarm", iconHue = Hue.of("marigold"),
                            ) { v -> setDay(day.copy(fromAlarm = v)) }
                            GroupDivider()
                            GroupRow("Pobudka w tygodniu", glyph = "wb_sunny", iconHue = Hue.of("marigold"), sub = wakeSummary(day.wake), onClick = { dayEdit = "wake" })
                            GroupDivider()
                            GroupRow("Sen", glyph = "bedtime", iconHue = Hue.of("periwinkle"), value = Pl2.left(day.sleepMin), sub = "Tyle przed pobudką wypada dobranoc", onClick = { dayEdit = "sleep" })
                        }
                    }
                }

                SectionTitle("Szkoła", Modifier.padding(horizontal = 6.dp))
                Group {
                    GroupSwitch(
                        "Lekcje na osi dnia", shared.school,
                        sub = when {
                            feed == null || feed?.status == "unconfigured" -> "Blok od pierwszej do ostatniej lekcji. Najpierw zaloguj się do Librusa w aplikacji Szkoła."
                            else -> "Blok od pierwszej do ostatniej lekcji, z zastępstwami i odwołanymi. W dni wolne go nie ma."
                        },
                        glyph = "school", iconHue = Hue.of("deepblue"),
                    ) { v -> ui.launch { ui.repo.savePrefs(shared.copy(school = v)) } }
                }
                SectionTitle("Wygląd", Modifier.padding(horizontal = 6.dp))
                Group {
                    GroupSwitch("Kolory z tapety", prefs.wallpaperColors, sub = "Material You: barwy aplikacji z twojej tapety", glyph = "wallpaper", iconHue = Hue.of(shared.accent)) { v -> set { it.copy(wallpaperColors = v) } }
                    androidx.compose.animation.AnimatedVisibility(!prefs.wallpaperColors, enter = androidx.compose.animation.expandVertically(Motion.spatial()) + androidx.compose.animation.fadeIn(), exit = androidx.compose.animation.shrinkVertically(Motion.spatial()) + androidx.compose.animation.fadeOut()) {
                        Column {
                            GroupDivider()
                            GroupRow("Kolor aplikacji", glyph = "palette", iconHue = Hue.of(shared.accent), value = Palette.labels[shared.accent], chevron = false)
                            Box(Modifier.padding(start = 14.dp, end = 14.dp, bottom = 12.dp)) {
                                // Recolours the app at once; tasks keep their own colours.
                                HuePicker(shared.accent) { key -> ui.launch { ui.repo.savePrefs(shared.copy(accent = key)) } }
                            }
                        }
                    }
                }
                SectionTitle("Powiadomienia", Modifier.padding(horizontal = 6.dp))
                Group {
                    GroupSwitch("Przypomnienia o zadaniach", prefs.alerts, sub = "Na początku i na końcu zadania, chyba że zadanie ma własne", icon = Icons.Rounded.Notifications, iconHue = Hue.of("coral")) { v -> set { it.copy(alerts = v) } }
                    GroupDivider()
                    GroupSwitch("Live Update", prefs.liveUpdates, sub = "Odliczanie trwającego zadania i zapowiedź kwadrans przed. Bez chwil i zadań krótszych niż 10 min", icon = Icons.Rounded.Timer, iconHue = Hue.of("sky")) { v -> set { it.copy(liveUpdates = v) } }
                    GroupDivider()
                    GroupSwitch("Poranna notka", shared.morningNote, sub = "Kwadrans po pobudce: lekcje, zastępstwa i pierwsza ważna rzecz", glyph = "wb_twilight", iconHue = Hue.of("marigold")) { v -> ui.launch { ui.repo.savePrefs(shared.copy(morningNote = v)) } }
                    GroupDivider()
                    GroupSwitch("Wieczorna notka", shared.eveningNote, sub = "Godzinę przed snem: sprawdziany i lekcje na jutro oraz co zostało", glyph = "bedtime", iconHue = Hue.of("night")) { v -> ui.launch { ui.repo.savePrefs(shared.copy(eveningNote = v)) } }
                }
                SectionTitle("Poza aplikacją", Modifier.padding(horizontal = 6.dp))
                Group {
                    GroupRow("Widżet Dziś", glyph = "view_agenda", iconHue = Hue.of("sky"), sub = "Co teraz, co dalej i zadania do odhaczenia", onClick = { pin(context, TodayWidgetReceiver::class.java) })
                    GroupDivider()
                    GroupRow("Widżet Dodaj", glyph = "add_circle", iconHue = Hue.of("sky"), sub = "Plus na ekranie głównym; rozciągnięty staje się polem", onClick = { pin(context, AddWidgetReceiver::class.java) })
                    if (android.os.Build.VERSION.SDK_INT >= 33) {
                        GroupDivider()
                        GroupRow("Kafelek Dodaj zadanie", glyph = "grid_view", iconHue = Hue.of("sky"), sub = "W szybkich ustawieniach, dostępny z każdej aplikacji", onClick = { offerTile(context) })
                    }
                }
                SectionTitle("Zadania", Modifier.padding(horizontal = 6.dp))
                Group {
                    GroupSwitch("Nowe zadania na oglądany dzień", prefs.captureToShownDay, sub = "Dotyczy plusa w Planie. Wyłączone: trafiają do Inboxu", icon = Icons.Rounded.Inbox, iconHue = Hue.of("sky")) { v -> set { it.copy(captureToShownDay = v) } }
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
                    GroupSwitch("Małe celebracje", prefs.celebrate, sub = "Iskry przy odhaczaniu", icon = Icons.Rounded.Celebration, iconHue = Hue.of("coral")) { v -> set { it.copy(celebrate = v) } }
                    GroupDivider()
                    GroupSwitch("Ogranicz animacje", prefs.reducedMotion, sub = "Same przenikania, bez sprężyn i iskier", icon = Icons.Rounded.Animation, iconHue = Hue.of("slate")) { v -> set { it.copy(reducedMotion = v) } }
                }

                SectionTitle("Dane", Modifier.padding(horizontal = 6.dp))
                Group {
                    if (!ui.data.demo) {
                        demoSwitch()
                        GroupDivider()
                        GroupRow("Zapisz kopię danych", sub = "Wszystko w jednym pliku JSON", icon = Icons.Rounded.Download, iconHue = Hue.of("teal"), onClick = { exporter.launch("tend-${LocalDate.now()}.json") })
                        GroupDivider()
                    }
                    GroupRow("Dane na tym telefonie", sub = "Bez reklam i śledzenia. Zadania i reszta trafiają tylko na twój serwer. Okładki i ceny są pobierane ze Steama i sklepów.", icon = Icons.Rounded.PhoneAndroid, chevron = false)
                }

                SectionTitle("O aplikacji", Modifier.padding(horizontal = 6.dp))
                Group {
                    GroupRow("Tend", emoji = "🌿", value = "wersja $version", chevron = false)
                    GroupDivider()
                    GroupRow("Google Sans Flex", sub = "Czcionka, SIL Open Font License 1.1", icon = Icons.Rounded.TextFields, onClick = { license = "Google Sans Flex" to R.raw.ofl_sans_flex })
                    GroupDivider()
                    GroupRow("Material Symbols", sub = "Ikony, Apache License 2.0", icon = Icons.Rounded.TextFields, onClick = { license = "Material Symbols" to R.raw.apache_symbols })
                    GroupDivider()
                    GroupRow("Python i librus-synergia", sub = "Połączenie Szkoły z Librusem, MIT i inne", glyph = "school", onClick = { license = "Python i librus-synergia" to R.raw.python_parts })
                }
                Spacer(Modifier.height(40.dp))
                Spacer(Modifier.windowInsetsBottomHeight(WindowInsets.navigationBars))
            }
        }
    }

    if (editingServer) ServerSheet(server) { editingServer = false }
    if (pickingTab) StartTabSheet(prefs.startTab, { pickingTab = false }) { t -> set { it.copy(startTab = t.name) }; pickingTab = false }
    license?.let { (name, res) -> LicenseSheet(name, res) { license = null } }
    when (dayEdit) {
        "wake" -> WakeSheet(shared.day, onDismiss = { dayEdit = null }) { d -> ui.launch { ui.repo.savePrefs(shared.copy(day = d)) } }
        "sleep" -> SleepSheet(shared.day.sleepMin, onDismiss = { dayEdit = null }) { m -> ui.launch { ui.repo.savePrefs(shared.copy(day = shared.day.copy(sleepMin = m))) }; dayEdit = null }
    }
}

private val dayNames = listOf("Poniedziałek", "Wtorek", "Środa", "Czwartek", "Piątek", "Sobota", "Niedziela")

/** "Pn–Pt 07:00 · Sb–Nd 08:30", or each day when they differ. */
private fun wakeSummary(w: List<String>): String {
    val work = w.take(5).distinct()
    val free = w.drop(5).distinct()
    return if (work.size == 1 && free.size == 1) "Pn–Pt ${work[0]} · Sb–Nd ${free[0]}"
    else w.mapIndexed { i, t -> "${listOf("Pn", "Wt", "Śr", "Cz", "Pt", "Sb", "Nd")[i]} $t" }.joinToString(" · ")
}

/** The weekly wake-up plan: tap a day, turn the wheel. A budzik, when on, wins over this. */
@Composable
private fun WakeSheet(day: tend.core.DayBounds, onDismiss: () -> Unit, onChange: (tend.core.DayBounds) -> Unit) {
    var w by remember { mutableStateOf(day.wake) }
    var open by remember { mutableStateOf<Int?>(null) }
    FloatingSheet(onDismiss) {
        SheetTitle("Pobudka w tygodniu") { }
        CardGroup {
            w.forEachIndexed { i, t ->
                CardRow(null, dayNames[i], t, chevron = false, onClick = { open = if (open == i) null else i })
                androidx.compose.animation.AnimatedVisibility(open == i, enter = androidx.compose.animation.expandVertically(Motion.spatial()) + androidx.compose.animation.fadeIn(), exit = androidx.compose.animation.shrinkVertically(Motion.spatial()) + androidx.compose.animation.fadeOut()) {
                    Box(Modifier.background(Tok.card)) {
                        TimeWheel(Dates.minutesOf(t), 0) { m -> w = w.toMutableList().also { it[i] = Dates.hhmm(m) }; onChange(day.copy(wake = w)) }
                    }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        Text("Zmiana jednego dnia w planie dotyczy tylko tego dnia; tutaj ustawiasz zwykły tydzień.", style = Ty.footnote, color = Tok.text3, modifier = Modifier.padding(horizontal = 8.dp))
        Spacer(Modifier.height(16.dp))
        PrimaryButton("Gotowe", onClick = onDismiss)
    }
}

@Composable
private fun SleepSheet(current: Int, onDismiss: () -> Unit, onPick: (Int) -> Unit) {
    val haptics = rememberHaptics()
    FloatingSheet(onDismiss) {
        SheetTitle("Ile snu") { }
        Text("Dobranoc pojawi się w planie tyle przed następną pobudką.", style = Ty.meta, color = Tok.text2)
        Spacer(Modifier.height(16.dp))
        androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(360, 390, 420, 450, 480, 510, 540).forEach { m ->
                Pill(Pl2.left(m), selected = m == current) { haptics.tick(); onPick(m) }
            }
        }
        Spacer(Modifier.height(12.dp))
    }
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

/** Asks the launcher to place a widget; it shows its own dialog. */
private fun pin(context: Context, receiver: Class<*>) {
    AppWidgetManager.getInstance(context).requestPinAppWidget(ComponentName(context, receiver), null, null)
}

@androidx.annotation.RequiresApi(33)
private fun offerTile(context: Context) {
    context.getSystemService(StatusBarManager::class.java).requestAddTileService(
        ComponentName(context, AddTile::class.java), context.getString(R.string.add_task), Icon.createWithResource(context, R.drawable.ic_add_task), context.mainExecutor,
    ) { }
}
