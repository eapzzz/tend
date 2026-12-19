package io.github.eapzzz.tend.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.LocalOffer
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.eapzzz.tend.data.Entry
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters
import java.util.UUID
import tend.core.Pl
import tend.core.Project
import tend.core.Task

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TaskSheet(entry: Entry<Task>, look: TaskLookup, busy: Map<LocalDate, Int>, onClose: () -> Unit) {
    val ui = LocalUi.current
    val haptics = rememberHaptics()
    var draft by remember(entry.id) { mutableStateOf(entry.value) }
    var saved by remember(entry.id) { mutableStateOf(entry.value) }
    var sheet by remember { mutableStateOf<String?>(null) }
    var step by remember { mutableStateOf("") }
    val today = Dates.today()
    val hue = draft.projectId?.let { look.projects[it] }?.let { hueOf(it) } ?: Hue.neutral

    fun update(t: Task) {
        draft = t
        saved = t
        ui.launch { ui.repo.saveTask(entry.id, t) }
    }

    fun close() {
        if (draft != saved && draft.title.isNotBlank()) ui.launch { ui.repo.saveTask(entry.id, draft) }
        onClose()
    }

    TendSheet(::close) {
        Column(Modifier.verticalScroll(rememberScrollState())) {
            Row(verticalAlignment = Alignment.Top) {
                CheckCircle(draft.completedAt != null, draft.priority, hue, size = 28) { now ->
                    ui.launch { ui.repo.setDone(Entry(entry.id, entry.updatedAt, draft), now) }
                    draft = draft.copy(completedAt = if (now) System.currentTimeMillis() else null)
                    saved = draft
                    if (now) close()
                }
                BasicTextField(
                    draft.title, { draft = draft.copy(title = it) },
                    textStyle = MaterialTheme.typography.headlineMedium.copy(color = Ink.text),
                    cursorBrush = SolidColor(Ink.marigold),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    modifier = Modifier.weight(1f).padding(top = 10.dp, start = 4.dp),
                )
                Box(Modifier.padding(start = 8.dp, top = 4.dp).clickable { sheet = "emoji" }) {
                    EmojiTile(draft.emoji ?: look.emoji(draft), if (hue == Hue.neutral) Hue.of("periwinkle") else hue, 44.dp)
                }
            }
            draft.parentId?.let { look.byId[it] }?.let { parent ->
                Text("Krok w: ${parent.value.title}", style = MaterialTheme.typography.bodySmall, color = Ink.muted, modifier = Modifier.padding(start = 48.dp))
            }

            Spacer(Modifier.height(14.dp))
            val planned = Dates.parse(draft.plannedDate)
            val saturday = today.with(TemporalAdjusters.nextOrSame(DayOfWeek.SATURDAY))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                val quick = listOf(Triple("☀️", "Dziś", today), Triple("🌅", "Jutro", today.plusDays(1)), Triple("🛋️", "Weekend", saturday))
                items(quick) { (e, l, d) -> Pill(l, emoji = e, selected = planned == d) { haptics.tick(); update(draft.copy(plannedDate = d.toString())) } }
                item { Pill("Inbox", emoji = "📥", selected = planned == null && draft.projectId == null) { haptics.tick(); update(draft.copy(plannedDate = null, plannedTime = null)) } }
            }

            Spacer(Modifier.height(14.dp))
            Group {
                GroupRow(
                    "Kiedy", icon = Icons.Rounded.CalendarMonth, iconHue = Hue.of("marigold"),
                    value = planned?.let { Dates.short(it, today) } ?: "bez daty",
                    valueColor = if (planned?.isBefore(today) == true) Ink.danger else if (planned != null) Ink.text else Ink.muted,onClick = { sheet = "plan" })
                GroupDivider()
                GroupRow(
                    "Godzina", icon = Icons.Rounded.Schedule, iconHue = Hue.of("sky"),
                    value = draft.plannedTime?.let { t -> draft.durationMin?.let { "$t, ${durationLabel(it)}" } ?: t } ?: "dowolna",
                    valueColor = if (draft.plannedTime != null) Ink.text else Ink.muted,onClick = { sheet = "time" })
                GroupDivider()
                val deadline = Dates.parse(draft.deadline)
                GroupRow(
                    "Termin", icon = Icons.Rounded.Flag, iconHue = Hue.of("coral"),
                    value = deadline?.let { d ->
                        val days = ChronoUnit.DAYS.between(today, d)
                        Dates.short(d, today) + when { days < 0 -> " (minął)"; days in 1..14 -> " (za ${Pl.days(days)})"; else -> "" }
                    } ?: "brak",
                    valueColor = if (deadline != null) Hue.of("coral").color else Ink.muted,onClick = { sheet = "deadline" })
                GroupDivider()
                val project = draft.projectId?.let { look.projects[it] }
                GroupRow(
                    "Projekt", icon = Icons.Rounded.Folder, iconHue = project?.let { hueOf(it) } ?: Hue.of("lilac"),
                    value = project?.let { listOfNotNull(it.value.emoji, it.value.name).joinToString(" ") } ?: "brak",
                    valueColor = project?.let { hueOf(it).color } ?: Ink.muted,onClick = { sheet = "project" })
                GroupDivider()
                GroupRow("Priorytet", icon = Icons.Rounded.Bolt, iconHue = Hue.of("peach"), chevron = false, trailing = {
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        (1..4).forEach { p ->
                            val on = draft.priority == p
                            Box(
                                Modifier.size(34.dp).clip(CircleShape).background(if (on) priorityColor(p).copy(alpha = if (p == 4) 0.3f else 0.9f) else Color.Transparent)
                                    .clickable { haptics.tick(); update(draft.copy(priority = p)) },
                                contentAlignment = Alignment.Center,
                            ) {
                                if (p == 4) Icon(Icons.Rounded.Close, "Bez priorytetu", Modifier.size(16.dp), tint = if (on) Ink.text else Ink.faint)
                                else Icon(Icons.Rounded.Flag, "Priorytet $p", Modifier.size(18.dp), tint = if (on) Ink.night else priorityColor(p))
                            }
                        }
                    }
                })
                GroupDivider()
                GroupRow(
                    "Tagi", icon = Icons.Rounded.LocalOffer, iconHue = Hue.of("teal"),
                    value = draft.tags.joinToString(" ") { "@$it" }.ifEmpty { "brak" },
                    valueColor = if (draft.tags.isEmpty()) Ink.muted else Hue.of("teal").color,onClick = { sheet = "tags" })
            }

            if (draft.parentId == null) {
                val steps = look.children[entry.id].orEmpty().sortedBy { it.value.createdAt }
                val doneSteps = steps.count { it.value.completedAt != null }
                SectionTitle("Kroki") { if (steps.isNotEmpty()) Text("$doneSteps z ${steps.size}", style = MaterialTheme.typography.labelLarge, color = Ink.muted) }
                if (steps.isNotEmpty()) {
                    LinearProgressIndicator(
                        progress = { doneSteps.toFloat() / steps.size },
                        modifier = Modifier.fillMaxWidth().height(4.dp).clip(CircleShape),
                        color = if (hue == Hue.neutral) Ink.marigold else hue.color, trackColor = Ink.surface2, drawStopIndicator = {},
                    )
                    Spacer(Modifier.height(6.dp))
                }
                Group {
                    steps.forEach { c ->
                        Row(Modifier.fillMaxWidth().padding(end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                            CheckCircle(c.value.completedAt != null, c.value.priority, hue, size = 22) { ui.launch { ui.repo.setDone(c, it) } }
                            Text(c.value.title, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f), color = if (c.value.completedAt != null) Ink.faint else Ink.text)
                            val onToday = c.value.plannedDate == today.toString()
                            Pill(if (onToday) "na dziś" else "Dziś", emoji = "☀️".takeIf { !onToday }, selected = onToday) {
                                haptics.tick()
                                ui.launch { ui.repo.saveTask(c.id, c.value.copy(plannedDate = if (onToday) null else today.toString())) }
                            }
                        }
                        GroupDivider()
                    }
                    Row(Modifier.fillMaxWidth().heightIn(min = 52.dp).padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Add, null, tint = Ink.muted)
                        Spacer(Modifier.width(12.dp))
                        Box(Modifier.weight(1f)) {
                            if (step.isEmpty()) Text("Dodaj krok", style = MaterialTheme.typography.bodyLarge, color = Ink.faint)
                            BasicTextField(
                                step, { step = it },
                                textStyle = MaterialTheme.typography.bodyLarge.copy(color = Ink.text),
                                cursorBrush = SolidColor(Ink.marigold), singleLine = true,
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done, capitalization = KeyboardCapitalization.Sentences),
                                keyboardActions = KeyboardActions(onDone = {
                                    val title = step.trim()
                                    if (title.isNotEmpty()) {
                                        haptics.confirm()
                                        ui.launch { ui.repo.saveTask(UUID.randomUUID().toString(), Task(title = title, parentId = entry.id, projectId = draft.projectId, createdAt = System.currentTimeMillis())) }
                                    }
                                    step = ""
                                }),
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }
            }

            SectionTitle("Notatka")
            Box(Modifier.fillMaxWidth().clip(MaterialTheme.shapes.large).background(Ink.surface2).padding(16.dp).heightIn(min = 72.dp)) {
                if (draft.notes.isEmpty()) Text("Szczegóły, linki, myśli…", style = MaterialTheme.typography.bodyLarge, color = Ink.faint)
                BasicTextField(
                    draft.notes, { draft = draft.copy(notes = it) },
                    textStyle = MaterialTheme.typography.bodyLarge.copy(color = Ink.text),
                    cursorBrush = SolidColor(Ink.marigold),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            Spacer(Modifier.height(18.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Dodane ${Dates.relativeTime(draft.createdAt)}", style = MaterialTheme.typography.bodySmall, color = Ink.faint, modifier = Modifier.weight(1f))
                Pill("Usuń", icon = Icons.Rounded.DeleteOutline, hue = Hue.of("coral")) {
                    ui.launch { ui.repo.deleteTask(entry) }
                    ui.undoable("Usunięto: ${entry.value.title}") { ui.repo.restoreTask(entry) }
                    onClose()
                }
            }
        }
    }

    when (sheet) {
        "plan" -> DateSheet("Kiedy się tym zajmiesz?", Dates.parse(draft.plannedDate), busy, onDismiss = { sheet = null }) {
            update(draft.copy(plannedDate = it?.toString(), plannedTime = if (it == null) null else draft.plannedTime))
        }
        "deadline" -> DateSheet("Na kiedy musi być gotowe?", Dates.parse(draft.deadline), accent = Hue.of("coral").color, onDismiss = { sheet = null }) {
            update(draft.copy(deadline = it?.toString()))
        }
        "time" -> TimeSheet(draft.plannedTime, draft.durationMin, onDismiss = { sheet = null }) { t, len ->
            update(draft.copy(plannedTime = t, durationMin = if (t == null) null else len, plannedDate = draft.plannedDate ?: if (t != null) today.toString() else null))
        }
        "project" -> ProjectPickerSheet(draft.projectId, onDismiss = { sheet = null }) { update(draft.copy(projectId = it)) }
        "tags" -> TagSheet(draft.tags, look, onDismiss = { sheet = null }) { update(draft.copy(tags = it)) }
        "emoji" -> TendSheet({ sheet = null }) {
            Text("Symbol zadania", style = MaterialTheme.typography.headlineMedium)
            Text("Bez symbolu zadanie pokazuje symbol projektu.", style = MaterialTheme.typography.bodySmall, color = Ink.muted)
            Spacer(Modifier.height(12.dp))
            EmojiPicker(draft.emoji, if (hue == Hue.neutral) Hue.of("periwinkle") else hue) { update(draft.copy(emoji = it)); sheet = null }
        }
    }
}

@Composable
fun ProjectPickerSheet(selected: String?, onDismiss: () -> Unit, onPick: (String?) -> Unit) {
    val ui = LocalUi.current
    val haptics = rememberHaptics()
    val projects by ui.repo.projects.collectAsStateWithLifecycle()
    var creating by remember { mutableStateOf(false) }
    TendSheet(onDismiss) {
        Text("Projekt", style = MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.height(14.dp))
        Group {
            GroupRow("Bez projektu", emoji = "📥", chevron = false, onClick = { haptics.tick(); onPick(null); onDismiss() }, trailing = {
                if (selected == null) Icon(Icons.Rounded.Check, null, tint = Ink.marigold)
            })
            projects.filter { !it.value.archived }.sortedBy { it.value.order }.forEach { p ->
                GroupDivider()
                val hue = hueOf(p)
                GroupRow(p.value.name, emoji = p.value.emoji ?: "•", iconHue = hue, chevron = false, onClick = { haptics.tick(); onPick(p.id); onDismiss() }, trailing = {
                    if (p.id == selected) Icon(Icons.Rounded.Check, null, tint = hue.color)
                })
            }
            GroupDivider()
            GroupRow("Nowy projekt", icon = Icons.Rounded.Add, onClick = { creating = true })
        }
    }
    if (creating) ProjectEditSheet(null, onDismiss = { creating = false }) { onPick(it); onDismiss() }
}

/** Create or edit a project: live preview, name, symbol and colour. */
@Composable
fun ProjectEditSheet(existing: Entry<Project>?, onDismiss: () -> Unit, onSaved: (String) -> Unit = {}) {
    val ui = LocalUi.current
    val haptics = rememberHaptics()
    val projects by ui.repo.projects.collectAsStateWithLifecycle()
    var name by remember { mutableStateOf(existing?.value?.name.orEmpty()) }
    var emoji by remember { mutableStateOf(existing?.value?.emoji) }
    var hueName by remember { mutableStateOf(existing?.let { hueOf(it).name } ?: Hue.all.random().name) }
    val hue = Hue.of(hueName)
    TendSheet(onDismiss) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            EmojiTile(emoji, hue, 64.dp)
            Spacer(Modifier.width(16.dp))
            Box(Modifier.weight(1f)) {
                if (name.isEmpty()) Text("Nazwa projektu", style = MaterialTheme.typography.headlineMedium, color = Ink.faint)
                BasicTextField(
                    name, { name = it }, singleLine = true,
                    textStyle = MaterialTheme.typography.headlineMedium.copy(color = Ink.text),
                    cursorBrush = SolidColor(hue.color),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
        SectionTitle("Kolor")
        HuePicker(hueName) { hueName = it }
        SectionTitle("Symbol")
        EmojiPicker(emoji, hue) { emoji = it }
        Spacer(Modifier.height(20.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            if (existing != null) {
                Pill(if (existing.value.archived) "Przywróć" else "Archiwizuj", icon = Icons.Rounded.Archive) {
                    ui.launch { ui.repo.saveProject(existing.id, existing.value.copy(archived = !existing.value.archived)) }
                    onDismiss()
                    if (!existing.value.archived) ui.back()
                }
            }
            Spacer(Modifier.weight(1f))
            BigButton(if (existing == null) "Utwórz" else "Zapisz", enabled = name.isNotBlank(), color = hue.color, onColor = Tok.onAccent) {
                haptics.confirm()
                val value = (existing?.value ?: Project(name = "", order = projects.size)).copy(name = name.trim(), emoji = emoji, hue = hueName)
                ui.launch { onSaved(ui.repo.saveProject(existing?.id, value)) }
                onDismiss()
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TagSheet(tags: List<String>, look: TaskLookup, onDismiss: () -> Unit, onChange: (List<String>) -> Unit) {
    val haptics = rememberHaptics()
    var current by remember { mutableStateOf(tags) }
    var text by remember { mutableStateOf("") }
    val known = remember(look) { look.byId.values.flatMap { it.value.tags }.groupingBy { it }.eachCount().entries.sortedByDescending { it.value }.map { it.key } }
    fun set(next: List<String>) { current = next; onChange(next) }
    TendSheet(onDismiss) {
        Text("Tagi", style = MaterialTheme.typography.headlineMedium)
        Text("Np. @szybkie, @telefon, @na-mieście. Przy dodawaniu wystarczy wpisać @tag.", style = MaterialTheme.typography.bodySmall, color = Ink.muted)
        Spacer(Modifier.height(14.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            current.forEach { t -> Pill("@$t", selected = true, hue = Hue.of("teal"), icon = Icons.Rounded.Close) { haptics.tick(); set(current - t) } }
        }
        Spacer(Modifier.height(10.dp))
        Box(Modifier.fillMaxWidth().clip(CircleShape).background(Ink.surface2).padding(horizontal = 18.dp, vertical = 14.dp)) {
            if (text.isEmpty()) Text("Nowy tag", color = Ink.faint, style = MaterialTheme.typography.bodyLarge)
            BasicTextField(
                text, { text = it.replace(" ", "-").removePrefix("@") }, singleLine = true,
                textStyle = MaterialTheme.typography.bodyLarge.copy(color = Ink.text), cursorBrush = SolidColor(Ink.marigold),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { if (text.isNotBlank() && text !in current) { haptics.confirm(); set(current + text.trim()) }; text = "" }),
                modifier = Modifier.fillMaxWidth(),
            )
        }
        val suggestions = known.filter { it !in current && (text.isEmpty() || it.startsWith(text, true)) }.take(12)
        if (suggestions.isNotEmpty()) {
            SectionTitle("Używane")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                suggestions.forEach { t -> Pill("@$t", hue = Hue.of("teal")) { haptics.tick(); set(current + t) } }
            }
        }
    }
}
