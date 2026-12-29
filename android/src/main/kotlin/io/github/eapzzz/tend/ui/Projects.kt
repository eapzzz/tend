@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package io.github.eapzzz.tend.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.eapzzz.tend.data.Entry
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.datetime.toKotlinLocalDate
import tend.core.Pl
import tend.core.Project
import tend.core.Task
import tend.core.TaskOrder

/** Every project as a tonal card; the way in from Więcej. */
@Composable
fun ProjectsScreen() {
    val ui = LocalUi.current
    val projects by ui.repo.projects.collectAsStateWithLifecycle()
    val tasks by ui.repo.tasks.collectAsStateWithLifecycle()
    val done by ui.repo.doneTasks.collectAsStateWithLifecycle()
    val stored by ui.repo.stored.collectAsStateWithLifecycle()
    var creating by remember { mutableStateOf(false) }
    val active = projects.filter { !it.value.archived }.sortedBy { it.value.order }
    val today = Dates.today()
    val openBy = remember(tasks, stored, today) { ui.repo.expand(tasks, stored, today, today).filter { it.value.parentId == null }.groupBy { it.value.projectId } }
    val doneBy = remember(done) { done.filter { it.value.parentId == null }.groupBy { it.value.projectId } }
    val opened = remember { System.currentTimeMillis() }
    val archived = projects.filter { it.value.archived }.sortedBy { it.value.name }
    var showArchived by rememberSaveable { mutableStateOf(false) }
    // The last cell is always the "new project" card.
    val cells: List<Entry<Project>?> = active + null
    LazyColumn(Modifier.fillMaxSize()) {
        item(key = "header") {
            TabHeader("Projekty", if (active.isEmpty()) "Np. Dom, Szkoła, Tend. Przy dodawaniu wystarczy wpisać #nazwa." else "${active.size} ${Pl.plural(active.size.toLong(), "projekt", "projekty", "projektów")}")
            Spacer(Modifier.height(8.dp))
        }
        itemsIndexed(cells.chunked(2), key = { _, row -> row.joinToString { it?.id ?: "new" } }) { i, row ->
            Row(Modifier.animateItem().padding(horizontal = 16.dp, vertical = 5.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEachIndexed { j, p ->
                    val cell = Modifier.weight(1f).rise(i * 2 + j, opened)
                    if (p == null) NewProjectCard(cell) { creating = true }
                    else {
                        val open = openBy[p.id].orEmpty()
                        ProjectCard(p, open.size, open.count { Dates.parse(it.value.plannedDate)?.let { d -> !d.isAfter(today) } == true }, doneBy[p.id].orEmpty().size, cell) { ui.open(Route.Project(p.id)) }
                    }
                }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
        if (archived.isNotEmpty()) item(key = "archive") { MoreToggle("Archiwum: ${archived.size}", showArchived, null, Modifier.animateItem().padding(start = 14.dp)) { showArchived = !showArchived } }
        if (showArchived) items(archived.chunked(2), key = { row -> row.joinToString { it.id } }) { row ->
            Row(Modifier.animateItem().padding(horizontal = 16.dp, vertical = 5.dp).alpha(0.6f), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { p -> ProjectCard(p, openBy[p.id].orEmpty().size, 0, doneBy[p.id].orEmpty().size, Modifier.weight(1f)) { ui.open(Route.Project(p.id)) } }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
        bottomClearance()
    }
    if (creating) ProjectEditSheet(null, onDismiss = { creating = false }) { id -> ui.open(Route.Project(id)) }
}

@Composable
private fun ProjectCard(p: Entry<Project>, open: Int, due: Int, finished: Int, modifier: Modifier, onClick: () -> Unit) {
    val hue = hueOf(p)
    Column(
        modifier.aspectRatio(1.05f).clip(RoundedCornerShape(28.dp))
            .background(Tones.container(hue.color))
            .pressable(onClick = onClick).padding(16.dp),
    ) {
        Row(verticalAlignment = Alignment.Top) {
            Box(Modifier.size(48.dp).clip(MaterialShapes.Cookie7Sided.toShape()).background(hue.color), contentAlignment = Alignment.Center) {
                Text(p.value.emoji ?: p.value.name.take(1).uppercase(), style = Ty.navTitle, color = hue.color.onTone)
            }
            Spacer(Modifier.weight(1f))
            val total = open + finished
            if (total > 0) ProgressRing(finished.toFloat() / total, hue.color, Modifier.size(30.dp), stroke = 3.5.dp)
        }
        Spacer(Modifier.weight(1f))
        Text(p.value.name, style = Ty.navTitle, color = Tones.onContainer(hue.color), maxLines = 2, overflow = TextOverflow.Ellipsis)
        Text(
            when {
                open == 0 && finished > 0 -> "wszystko zrobione"
                open == 0 -> "pusto"
                due > 0 -> "$open ${Pl.plural(open.toLong(), "otwarte", "otwarte", "otwartych")}, $due na dziś"
                else -> "$open ${Pl.plural(open.toLong(), "otwarte", "otwarte", "otwartych")}"
            },
            style = Ty.meta, color = Tones.onContainer(hue.color).copy(alpha = if (due > 0) 1f else 0.7f),
        )
    }
}

@Composable
private fun NewProjectCard(modifier: Modifier, onClick: () -> Unit) {
    Column(
        modifier.aspectRatio(1.05f).clip(RoundedCornerShape(28.dp)).background(Tok.card).pressable(onClick = onClick).padding(16.dp),
        verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.size(52.dp).clip(MaterialShapes.Cookie9Sided.toShape()).background(Tok.accentContainer), contentAlignment = Alignment.Center) {
            Glyph("add", size = 26.dp, tint = Tok.onAccentContainer)
        }
        Spacer(Modifier.height(10.dp))
        Text("Nowy projekt", style = Ty.rowStrong, color = Tok.text)
    }
}

/** One project: its colour on top, its tasks on the sheet. The + adds straight into it. */
@Composable
fun ProjectScreen(id: String) {
    val ui = LocalUi.current
    val tasks by ui.repo.tasks.collectAsStateWithLifecycle()
    val done by ui.repo.doneTasks.collectAsStateWithLifecycle()
    val projects by ui.repo.projects.collectAsStateWithLifecycle()
    val stored by ui.repo.stored.collectAsStateWithLifecycle()
    val project = projects.firstOrNull { it.id == id } ?: return Gone(Route.Project(id))
    val look = remember(tasks, done, projects) { TaskLookup(tasks, done, projects) }
    val hue = hueOf(project)
    val ink = Tones.onContainer(hue.color)
    val today = Dates.today()
    var editing by remember { mutableStateOf(false) }
    var quick by remember { mutableStateOf<Entry<Task>?>(null) }
    var showDone by rememberSaveable { mutableStateOf(false) }
    val opened = remember { System.currentTimeMillis() }

    val order = remember(today) { TaskOrder.by(today.toKotlinLocalDate()) }
    // As everywhere: of a series only today's occurrence.
    val mine = remember(tasks, stored, id, today) {
        ui.repo.expand(tasks, stored, today, today).filter { it.value.projectId == id && it.value.parentId == null }.sortedWith { a, b -> order.compare(a.value, b.value) }
    }
    val finished = done.filter { it.value.projectId == id && it.value.parentId == null }
    val (dated, loose) = mine.partition { it.value.plannedDate != null }
    val total = mine.size + finished.size

    Box(Modifier.fillMaxSize().background(Tok.bgTop)) {
        LazyColumn(Modifier.fillMaxSize()) {
            item(key = "header") {
                Column(Modifier.fillMaxWidth().background(Tones.container(hue.color)).statusBarsPadding().padding(bottom = 48.dp)) {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp)) {
                        GlassCircle("arrow_back", tint = ink, label = "Wstecz") { ui.back() }
                        Spacer(Modifier.weight(1f))
                        GlassCircle("edit", tint = ink, label = "Edytuj projekt") { editing = true }
                    }
                    Row(Modifier.padding(horizontal = 22.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f).padding(end = 16.dp)) {
                            Text(listOfNotNull(project.value.emoji, project.value.name).joinToString(" "), style = Ty.largeTitle, color = ink)
                            Text(
                                listOfNotNull(
                                    "${mine.size} ${Pl.plural(mine.size.toLong(), "otwarte", "otwarte", "otwartych")}",
                                    mine.mapNotNull { Dates.parse(it.value.deadline) }.minOrNull()?.let { "najbliższy termin ${Dates.short(it, today)}" },
                                ).joinToString(" · "),
                                style = Ty.meta, color = ink.copy(alpha = 0.8f), modifier = Modifier.padding(top = 4.dp),
                            )
                        }
                        if (total > 0) ProgressRing(finished.size.toFloat() / total, hue.color, Modifier.size(64.dp), stroke = 7.dp, track = ink.copy(alpha = 0.15f)) {
                            Text("${finished.size * 100 / total}%", style = Ty.chip, color = ink)
                        }
                    }
                }
            }
            item(key = "edge") { Box(Modifier.fillMaxWidth().background(Tones.container(hue.color)).height(32.dp).clip(RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp)).background(Tok.bgTop)) }
            if (mine.isEmpty()) item(key = "empty") {
                EmptyState(if (finished.isEmpty()) "add_task" else "task_alt", if (finished.isEmpty()) "Jeszcze pusto" else "Wszystko zrobione", "Plusem na dole dodasz coś prosto do tego projektu.", Modifier.animateItem())
            }
            taskSection("loose", if (dated.isEmpty()) null else "Bez dnia", loose, look, opened, showProject = false) { quick = it }
            taskSection("dated", if (loose.isEmpty()) null else "Zaplanowane", dated.sortedBy { it.value.plannedDate + (it.value.plannedTime ?: "") }, look, opened, showProject = false, offset = loose.size) { quick = it }
            doneSection(finished, look, showDone, { showDone = !showDone }) { quick = it }
            bottomClearance()
        }
    }
    if (editing) ProjectEditSheet(project, onDismiss = { editing = false })
    quick?.let { e -> QuickChangeSheet(e) { quick = null } }
}

@Composable
fun ProjectPickerSheet(selected: String?, onDismiss: () -> Unit, onPick: (String?) -> Unit) {
    val projects by LocalUi.current.repo.projects.collectAsStateWithLifecycle()
    val haptics = rememberHaptics()
    var creating by remember { mutableStateOf(false) }
    FloatingSheet(onDismiss) {
        SheetTitle("Projekt") { }
        CardGroup {
            CardRow("inbox", "Bez projektu", glyphTint = Tok.text2, chevron = false, onClick = { haptics.tick(); onPick(null) }, trailing = { if (selected == null) Glyph("check", tint = Tok.accent) })
            projects.filter { !it.value.archived }.sortedBy { it.value.order }.forEach { p ->
                CardRow("folder", listOfNotNull(p.value.emoji, p.value.name).joinToString(" "), glyphTint = hueOf(p).color, chevron = false, onClick = { haptics.tick(); onPick(p.id) }, trailing = { if (p.id == selected) Glyph("check", tint = hueOf(p).color) })
            }
            CardRow("add", "Nowy projekt", onClick = { creating = true })
        }
    }
    if (creating) ProjectEditSheet(null, onDismiss = { creating = false }) { onPick(it) }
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
    FloatingSheet(onDismiss) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            EmojiTile(emoji, hue, 64.dp)
            Spacer(Modifier.width(16.dp))
            Box(Modifier.weight(1f)) {
                if (name.isEmpty()) Text("Nazwa projektu", style = Ty.navTitle, color = Tok.text3)
                BasicTextField(
                    name, { name = it }, singleLine = true,
                    textStyle = Ty.navTitle.copy(color = Tok.text),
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
                Pill(if (existing.value.archived) "Przywróć" else "Archiwizuj", glyph = "inventory_2") {
                    ui.launch { ui.repo.saveProject(existing.id, existing.value.copy(archived = !existing.value.archived)) }
                    onDismiss()
                    if (!existing.value.archived) ui.back()
                }
            }
            Spacer(Modifier.weight(1f))
            BigButton(if (existing == null) "Utwórz" else "Zapisz", enabled = name.isNotBlank(), color = hue.color, onColor = hue.color.onTone) {
                haptics.confirm()
                val value = (existing?.value ?: Project(name = "", order = projects.size)).copy(name = name.trim(), emoji = emoji, hue = hueName)
                val same = if (existing == null) ui.repo.projectNamed(name) else null
                if (same != null) { ui.toast("Ten projekt już jest: ${same.value.name}"); onSaved(same.id) }
                else ui.launch { onSaved(ui.repo.saveProject(existing?.id, value)) }
                onDismiss()
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TagSheet(tags: List<String>, look: TaskLookup, onDismiss: () -> Unit, onChange: (List<String>) -> Unit) {
    val haptics = rememberHaptics()
    var current by remember { mutableStateOf(tags) }
    var text by remember { mutableStateOf("") }
    val known = remember(look) { look.byId.values.flatMap { it.value.tags }.groupingBy { it }.eachCount().entries.sortedByDescending { it.value }.map { it.key } }
    fun set(next: List<String>) { current = next; onChange(next) }
    fun add() { val t = text.trim(); if (t.isNotEmpty() && t !in current) { haptics.confirm(); set(current + t) }; text = "" }
    // A tag typed but not confirmed still counts.
    FloatingSheet({ add(); onDismiss() }) {
        Text("Tagi", style = Ty.navTitle)
        Text("Np. @szybkie, @telefon, @na-mieście. Przy dodawaniu wystarczy wpisać @tag.", style = Ty.footnote, color = Tok.text2)
        Spacer(Modifier.height(14.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            current.forEach { t -> Pill("@$t", selected = true, hue = Hue.of("teal"), glyph = "close") { haptics.tick(); set(current - t) } }
        }
        Spacer(Modifier.height(10.dp))
        Box(Modifier.fillMaxWidth().clip(CircleShape).background(Tok.control).padding(horizontal = 18.dp, vertical = 14.dp)) {
            if (text.isEmpty()) Text("Nowy tag", color = Tok.text3, style = Ty.row)
            BasicTextField(
                text, { text = it.replace(" ", "-").removePrefix("@") }, singleLine = true,
                textStyle = Ty.row.copy(color = Tok.text), cursorBrush = SolidColor(Tok.accent),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { add() }),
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
