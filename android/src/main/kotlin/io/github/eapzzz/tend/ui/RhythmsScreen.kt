package io.github.eapzzz.tend.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Autorenew
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.eapzzz.tend.data.Entry
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.delay
import tend.core.Pl
import tend.core.Rhythm
import tend.core.RhythmEvent
import tend.core.Rhythms

private val Suggestions = listOf("Golenie", "Obcinanie paznokci", "Pranie pościeli", "Ścieranie kurzu", "Czyszczenie komputera")

@Composable
fun RhythmsScreen() {
    val ui = LocalUi.current
    val rhythms by ui.repo.rhythms.collectAsStateWithLifecycle()
    val events by ui.repo.events.collectAsStateWithLifecycle()
    val byRhythm = remember(events) { events.groupBy { it.value.rhythmId } }
    var adding by remember { mutableStateOf(false) }
    var open by remember { mutableStateOf<String?>(null) }
    // Re-read "now" every minute so "dziś" turns into "wczoraj" without a restart.
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) { while (true) { delay(60_000); now = System.currentTimeMillis() } }
    val zone = ZoneId.systemDefault()

    val active = rhythms.filter { !it.value.archived }
    // Longest overdue relative to its own habit first; purely ordering, never red styling.
    val sorted = active.sortedByDescending { r ->
        val s = Rhythms.summarize(byRhythm[r.id].orEmpty().map { it.value.at })
        val since = s.last?.let { Rhythms.daysSince(it, now, zone) } ?: Long.MAX_VALUE / 2
        since.toDouble() / (s.typicalDays?.last ?: 30)
    }

    LazyColumn(Modifier.fillMaxSize()) {
        item(key = "header") {
            ScreenHeader("Rytmy", "Kiedy ostatnio?") { IconButton(onClick = { adding = true }) { Icon(Icons.Rounded.Add, "Dodaj rytm") } }
        }
        items(sorted, key = { it.id }) { r ->
            RhythmCard(r, byRhythm[r.id].orEmpty(), now, zone, Modifier.animateItem()) { open = r.id }
        }
        if (active.isEmpty()) item(key = "empty") {
            EmptyState(Icons.Rounded.Autorenew, "Co chcesz obserwować?", "Bez streaków i presji — po prostu widzisz, kiedy ostatnio coś zrobiłeś. Kliknij, żeby dodać:") {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Suggestions.forEach { name -> SuggestionChip(onClick = { ui.launch { ui.repo.addRhythm(name) } }, label = { Text(name) }) }
                }
            }
        }
        bottomClearance()
    }

    if (adding) NameDialog("Nowy rytm", "np. Pranie kołdry", { adding = false }) { ui.launch { ui.repo.addRhythm(it) } }
    open?.let { id ->
        val r = rhythms.firstOrNull { it.id == id }
        if (r == null) open = null else RhythmSheet(r, byRhythm[id].orEmpty(), zone) { open = null }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun RhythmCard(r: Entry<Rhythm>, events: List<Entry<RhythmEvent>>, now: Long, zone: ZoneId, modifier: Modifier, onOpen: () -> Unit) {
    val ui = LocalUi.current
    val haptic = LocalHapticFeedback.current
    val summary = remember(events) { Rhythms.summarize(events.map { it.value.at }) }
    var menu by remember { mutableStateOf(false) }
    var pickDate by remember { mutableStateOf(false) }

    fun log(at: Long = System.currentTimeMillis(), label: String = "Zapisano") {
        haptic.performHapticFeedback(HapticFeedbackType.Confirm)
        ui.launch {
            val id = ui.repo.log(r.id, at)
            ui.undoable("$label: ${r.value.name}") {
                ui.repo.deleteEvent(Entry(id, 0, RhythmEvent(r.id, at)))
            }
        }
    }

    Surface(
        modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 5.dp),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Row(
            Modifier.combinedClickable(onClick = onOpen, onLongClick = { menu = true }).padding(start = 20.dp, end = 8.dp, top = 16.dp, bottom = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(r.value.name, style = MaterialTheme.typography.titleMedium)
                val label = summary.last?.let { Pl.ago(Rhythms.daysSince(it, now, zone)) } ?: "jeszcze nie"
                AnimatedContent(label, transitionSpec = { (slideInVertically { it / 2 } + fadeIn()) togetherWith fadeOut() }, label = "ago") {
                    Text(it, style = Numeral, color = MaterialTheme.colorScheme.primary)
                }
                Text(
                    summary.typicalDays?.let(Pl::typical) ?: when (summary.count) {
                        0 -> "Zapisz pierwszy raz"
                        else -> "Rytm pojawi się po kilku wpisach"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            FilledTonalButton(onClick = { log() }) {
                Icon(Icons.Rounded.Check, null, Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Zrobione")
            }
            Box {
                IconButton(onClick = { menu = true }) { Icon(Icons.Rounded.MoreVert, "Więcej") }
                DropdownMenu(menu, { menu = false }) {
                    DropdownMenuItem({ Text("Zrobione wczoraj") }, onClick = {
                        menu = false
                        log(LocalDate.now().minusDays(1).atTime(12, 0).atZone(zone).toInstant().toEpochMilli(), "Wczoraj")
                    })
                    DropdownMenuItem({ Text("Inna data…") }, onClick = { menu = false; pickDate = true })
                    DropdownMenuItem({ Text("Zaplanuj na dziś") }, onClick = {
                        menu = false
                        ui.launch {
                            ui.repo.planRhythm(r, LocalDate.now())
                            ui.snackbar.showSnackbar("Dodano do Dziś: ${r.value.name}")
                        }
                    })
                    DropdownMenuItem({ Text("Szczegóły") }, onClick = { menu = false; onOpen() })
                }
            }
        }
    }
    if (pickDate) PickDate(null, { d -> log(d.atTime(12, 0).atZone(zone).toInstant().toEpochMilli(), Dates.short(d).replaceFirstChar { it.uppercase() }) }) { pickDate = false }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RhythmSheet(r: Entry<Rhythm>, events: List<Entry<RhythmEvent>>, zone: ZoneId, onClose: () -> Unit) {
    val ui = LocalUi.current
    var name by remember(r.id) { mutableStateOf(r.value.name) }
    val summary = remember(events) { Rhythms.summarize(events.map { it.value.at }) }
    fun close() {
        if (name.isNotBlank() && name != r.value.name) ui.launch { ui.repo.saveRhythm(r.copy(value = r.value.copy(name = name.trim()))) }
        onClose()
    }
    ModalBottomSheet(onDismissRequest = ::close, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
        LazyColumn(Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            item {
                OutlinedTextField(name, { name = it }, label = { Text("Nazwa") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.size(12.dp))
                Text(
                    buildString {
                        append("Zapisano ${summary.count} ${Pl.plural(summary.count.toLong(), "raz", "razy", "razy")}")
                        summary.typicalDays?.let { append(" · ").append(Pl.typical(it)) }
                    },
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.size(8.dp))
                Text("Historia", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            items(events.sortedByDescending { it.value.at }, key = { it.id }) { e ->
                val d = Instant.ofEpochMilli(e.value.at).atZone(zone).toLocalDate()
                Row(Modifier.fillMaxWidth().animateItem(), verticalAlignment = Alignment.CenterVertically) {
                    Text(Dates.short(d).replaceFirstChar { it.uppercase() } + if (e.value.sourceTaskId != null) " · z zadania" else "", Modifier.weight(1f))
                    IconButton(onClick = {
                        ui.launch { ui.repo.deleteEvent(e) }
                        ui.undoable("Usunięto wpis") { ui.repo.restoreEvent(e) }
                    }) { Icon(Icons.Rounded.Close, "Usuń wpis") }
                }
            }
            item {
                TextButton(onClick = {
                    ui.launch { ui.repo.deleteRhythm(r) }
                    ui.undoable("Usunięto: ${r.value.name}") { ui.repo.saveRhythm(r) }
                    onClose()
                }, modifier = Modifier.padding(vertical = 16.dp)) {
                    Icon(Icons.Rounded.DeleteOutline, null, tint = MaterialTheme.colorScheme.error)
                    Spacer(Modifier.width(6.dp))
                    Text("Usuń rytm", color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}

@Composable
fun NameDialog(title: String, hint: String, onDismiss: () -> Unit, onSave: (String) -> Unit) {
    var text by remember { mutableStateOf("") }
    fun save() { if (text.isNotBlank()) onSave(text.trim()); onDismiss() }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                text, { text = it }, placeholder = { Text(hint) }, singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { save() }),
            )
        },
        confirmButton = { TextButton(onClick = ::save, enabled = text.isNotBlank()) { Text("Dodaj") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Anuluj") } },
    )
}
