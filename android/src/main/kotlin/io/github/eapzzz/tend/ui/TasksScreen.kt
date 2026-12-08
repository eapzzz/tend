package io.github.eapzzz.tend.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Notes
import androidx.compose.material.icons.rounded.Autorenew
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Inbox
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.SubdirectoryArrowRight
import androidx.compose.material.icons.rounded.Tag
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.eapzzz.tend.data.Entry
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import tend.core.Project
import tend.core.Task

enum class TaskView(val label: String) { TODAY("Dziś"), INBOX("Inbox"), UPCOMING("Nadchodzące"), ALL("Wszystkie"), DONE("Zrobione") }

@Composable
fun TasksScreen(view: TaskView, onView: (TaskView) -> Unit) {
    val ui = LocalUi.current
    val tasks by ui.repo.tasks.collectAsStateWithLifecycle()
    val done by ui.repo.doneTasks.collectAsStateWithLifecycle()
    val projects by ui.repo.projects.collectAsStateWithLifecycle()
    val projectNames = remember(projects) { projects.associate { it.id to it.value.name } }
    var open by remember { mutableStateOf<String?>(null) }
    var showOverdue by rememberSaveable { mutableStateOf(false) }
    val today = Dates.today()

    val childCount = remember(tasks, done) { (tasks + done).groupingBy { it.value.parentId }.eachCount() }
    val doneChildren = remember(done) { done.groupingBy { it.value.parentId }.eachCount() }
    val byId = remember(tasks) { tasks.associateBy { it.id } }
    val topLevel = tasks.filter { it.value.parentId == null }
    fun planned(e: Entry<Task>) = Dates.parse(e.value.plannedDate)
    val order = compareBy<Entry<Task>>({ it.value.plannedTime ?: "99" }, { it.value.priority }, { it.value.createdAt })

    LazyColumn(Modifier.fillMaxSize()) {
        item(key = "header") {
            ScreenHeader(view.label, if (view == TaskView.TODAY) Dates.long(today) else null)
            LazyRow(contentPadding = PaddingValues(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(TaskView.entries) { v ->
                    FilterChip(selected = v == view, onClick = { onView(v) }, label = { Text(v.label) }, shape = CircleShape)
                }
            }
            Spacer(Modifier.height(8.dp))
        }

        fun rows(list: List<Entry<Task>>, showDate: Boolean = true) = items(list, key = { it.id }) { e ->
            TaskRow(
                e, projectNames[e.value.projectId], childCount[e.id] ?: 0, doneChildren[e.id] ?: 0,
                parentTitle = e.value.parentId?.let { byId[it]?.value?.title }, showDate = showDate,
                modifier = Modifier.animateItem(),
            ) { open = e.id }
        }

        when (view) {
            TaskView.TODAY -> {
                val overdue = tasks.filter { planned(it)?.isBefore(today) == true }.sortedWith(order)
                val todays = tasks.filter { planned(it) == today }.sortedWith(order)
                val soon = tasks.filter { t ->
                    val d = Dates.parse(t.value.deadline)
                    d != null && !d.isAfter(today.plusDays(3)) && planned(t)?.let { !it.isAfter(today) } != true
                }.sortedBy { it.value.deadline }
                if (overdue.isNotEmpty()) item(key = "overdue") {
                    OverdueRow(overdue.size, showOverdue, Modifier.animateItem(), onToggle = { showOverdue = !showOverdue }) {
                        ui.launch { overdue.forEach { ui.repo.saveTask(it.id, it.value.copy(plannedDate = today.toString())) } }
                    }
                }
                if (showOverdue) rows(overdue)
                rows(todays, showDate = false)
                if (soon.isNotEmpty()) {
                    sectionLabel("Zbliżające się terminy")
                    rows(soon)
                }
                if (overdue.isEmpty() && todays.isEmpty() && soon.isEmpty()) item(key = "empty") {
                    EmptyState(Icons.Rounded.WbSunny, "Nic na dziś", "Spokojnie. Dodaj coś przyciskiem +, albo wybierz z Inboxu.")
                }
            }
            TaskView.INBOX -> {
                val inbox = topLevel.filter { it.value.projectId == null && it.value.plannedDate == null }.sortedBy { it.value.createdAt }
                rows(inbox)
                if (inbox.isEmpty()) item(key = "empty") { EmptyState(Icons.Rounded.Inbox, "Inbox jest pusty", "Wszystko, co zapiszesz bez daty i projektu, wyląduje tutaj.") }
            }
            TaskView.UPCOMING -> {
                val upcoming = tasks.filter { planned(it)?.isAfter(today) == true }.groupBy { planned(it)!! }.toSortedMap()
                upcoming.forEach { (date, list) ->
                    sectionLabel(Dates.short(date, today).replaceFirstChar { it.uppercase() }, key = "d-$date")
                    rows(list.sortedWith(order), showDate = false)
                }
                if (upcoming.isEmpty()) item(key = "empty") { EmptyState(Icons.Rounded.CalendarToday, "Nic zaplanowanego", "Zadania z datą w przyszłości pojawią się tutaj.") }
            }
            TaskView.ALL -> {
                val groups = topLevel.groupBy { it.value.projectId }
                groups[null]?.let { sectionLabel("Bez projektu", "p-none"); rows(it.sortedWith(order)) }
                projects.sortedBy { it.value.order }.forEach { p ->
                    groups[p.id]?.let { sectionLabel(p.value.name, "p-${p.id}"); rows(it.sortedWith(order)) }
                }
            }
            TaskView.DONE -> {
                rows(done)
                if (done.isEmpty()) item(key = "empty") { EmptyState(Icons.Rounded.Check, "Jeszcze nic", "Tu zobaczysz to, co już zrobione.") }
            }
        }
        bottomClearance()
    }

    open?.let { id ->
        val entry = (tasks + done).firstOrNull { it.id == id }
        if (entry == null) open = null else TaskSheet(entry, projects, (tasks + done).filter { it.value.parentId == id }) { open = null }
    }
}

@Composable
private fun OverdueRow(count: Int, expanded: Boolean, modifier: Modifier, onToggle: () -> Unit, onMoveAll: () -> Unit) {
    Row(
        modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp).clip(MaterialTheme.shapes.medium)
            .background(MaterialTheme.colorScheme.surfaceContainerLow).clickable(onClick = onToggle).padding(start = 16.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            "Z poprzednich dni: $count" + if (expanded) "" else " · pokaż",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
        TextButton(onClick = onMoveAll) { Text("Wszystkie na dziś") }
    }
}

@Composable
fun TaskRow(
    e: Entry<Task>,
    project: String?,
    children: Int,
    doneChildren: Int,
    parentTitle: String?,
    showDate: Boolean,
    modifier: Modifier = Modifier,
    onOpen: () -> Unit,
) {
    val ui = LocalUi.current
    val t = e.value
    val today = Dates.today()
    val isDone = t.completedAt != null
    Row(
        modifier.fillMaxWidth().padding(horizontal = 8.dp).clip(MaterialTheme.shapes.medium).clickable(onClick = onOpen)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.Top,
    ) {
        CheckCircle(isDone, t.priority) { now ->
            ui.launch { ui.repo.setDone(e, now) }
            if (now) ui.undoable("Zrobione: ${t.title}") { ui.repo.setDone(e, false) }
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            if (parentTitle != null) MetaLabel(Icons.Rounded.SubdirectoryArrowRight, parentTitle)
            Text(
                t.title,
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 3,
                textDecoration = if (isDone) TextDecoration.LineThrough else null,
                color = if (isDone) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
            )
            val planned = Dates.parse(t.plannedDate)
            val deadline = Dates.parse(t.deadline)
            val hasMeta = (showDate && planned != null) || t.plannedTime != null || deadline != null || project != null ||
                children > 0 || t.rhythmId != null || t.notes.isNotBlank() || t.priority < 4 || t.tags.isNotEmpty()
            if (hasMeta) FlowRow(Modifier.padding(top = 3.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (showDate && planned != null) {
                    MetaLabel(Icons.Rounded.CalendarToday, Dates.short(planned, today), if (planned.isBefore(today)) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant)
                }
                t.plannedTime?.let { MetaLabel(Icons.Rounded.Schedule, it) }
                deadline?.let { MetaLabel(Icons.Rounded.Flag, "do ${Dates.short(it, today)}", MaterialTheme.colorScheme.tertiary) }
                if (t.priority < 4) MetaLabel(null, "p${t.priority}", priorityColor(t.priority))
                project?.let { MetaLabel(Icons.Rounded.Tag, it) }
                t.tags.forEach { MetaLabel(null, "@$it") }
                if (children > 0) MetaLabel(Icons.Rounded.Check, "$doneChildren/$children")
                if (t.rhythmId != null) MetaLabel(Icons.Rounded.Autorenew, "rytm")
                if (t.notes.isNotBlank()) MetaLabel(Icons.AutoMirrored.Rounded.Notes, "")
            }
        }
    }
}

/** Animated check: fills with a spring and a haptic tick, then reports after the animation reads. */
@Composable
fun CheckCircle(checked: Boolean, priority: Int, onChange: (Boolean) -> Unit) {
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    var pending by remember(checked) { mutableStateOf(checked) }
    val fill by animateFloatAsState(if (pending) 1f else 0f, spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMedium), label = "fill")
    val ring = priorityColor(priority)
    val bg by animateColorAsState(if (pending) MaterialTheme.colorScheme.primary else Color.Transparent, label = "bg")
    Box(
        Modifier.padding(top = 1.dp).size(26.dp).clip(CircleShape).background(bg)
            .border(2.dp, if (pending) MaterialTheme.colorScheme.primary else ring, CircleShape)
            .clickable {
                pending = !pending
                haptic.performHapticFeedback(if (pending) HapticFeedbackType.Confirm else HapticFeedbackType.ToggleOff)
                val target = pending
                scope.launch { delay(if (target) 280 else 0); onChange(target) }
            },
        contentAlignment = Alignment.Center,
    ) {
        Icon(Icons.Rounded.Check, if (checked) "Odznacz" else "Zrobione", Modifier.size(18.dp).scale(fill), tint = MaterialTheme.colorScheme.onPrimary)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TaskSheet(entry: Entry<Task>, projects: List<Entry<Project>>, children: List<Entry<Task>>, onClose: () -> Unit) {
    val ui = LocalUi.current
    var draft by remember(entry.id) { mutableStateOf(entry.value) }
    var picking by remember { mutableStateOf<String?>(null) } // "plan" | "deadline"
    var newProject by remember { mutableStateOf<String?>(null) }
    var subtask by remember { mutableStateOf("") }
    val today = Dates.today()

    fun close() {
        if (draft != entry.value && draft.title.isNotBlank()) ui.launch { ui.repo.saveTask(entry.id, draft) }
        onClose()
    }

    ModalBottomSheet(onDismissRequest = ::close, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
        Column(Modifier.padding(horizontal = 20.dp).padding(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            val clear = TextFieldDefaults.colors(
                focusedContainerColor = Color.Transparent, unfocusedContainerColor = Color.Transparent,
                focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent,
            )
            TextField(draft.title, { draft = draft.copy(title = it) }, textStyle = MaterialTheme.typography.headlineMedium, colors = clear, modifier = Modifier.fillMaxWidth())
            TextField(draft.notes, { draft = draft.copy(notes = it) }, placeholder = { Text("Notatka") }, colors = clear, modifier = Modifier.fillMaxWidth())

            Field("Kiedy się tym zajmę") {
                val planned = Dates.parse(draft.plannedDate)
                Choice("Dziś", planned == today) { draft = draft.copy(plannedDate = today.toString()) }
                Choice("Jutro", planned == today.plusDays(1)) { draft = draft.copy(plannedDate = today.plusDays(1).toString()) }
                Choice(planned?.takeIf { it != today && it != today.plusDays(1) }?.let { Dates.short(it, today) } ?: "Wybierz…", planned != null && planned != today && planned != today.plusDays(1)) { picking = "plan" }
                Choice("Bez daty", planned == null) { draft = draft.copy(plannedDate = null, plannedTime = null) }
                draft.plannedTime?.let { Choice("$it ✕", true) { draft = draft.copy(plannedTime = null) } }
            }
            Field("Termin (deadline)") {
                val d = Dates.parse(draft.deadline)
                Choice(d?.let { "do ${Dates.short(it, today)}" } ?: "Ustaw termin", d != null) { picking = "deadline" }
                if (d != null) Choice("Usuń termin", false) { draft = draft.copy(deadline = null) }
            }
            Field("Priorytet") {
                (1..4).forEach { p -> Choice(if (p == 4) "Brak" else "p$p", draft.priority == p, priorityColor(p)) { draft = draft.copy(priority = p) } }
            }
            Field("Projekt") {
                Choice("Brak", draft.projectId == null) { draft = draft.copy(projectId = null) }
                projects.sortedBy { it.value.order }.forEach { p -> Choice(p.value.name, draft.projectId == p.id) { draft = draft.copy(projectId = p.id) } }
                Choice("Nowy…", false) { newProject = "" }
            }
            newProject?.let { name ->
                OutlinedTextField(
                    name, { newProject = it }, label = { Text("Nazwa projektu") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = {
                        if (name.isNotBlank()) ui.launch { draft = draft.copy(projectId = ui.repo.ensureProject(name.trim())) }
                        newProject = null
                    }),
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            if (entry.value.parentId == null) Field("Kroki") {
                Column(Modifier.fillMaxWidth()) {
                    children.sortedBy { it.value.createdAt }.forEach { c ->
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 4.dp)) {
                            CheckCircle(c.value.completedAt != null, c.value.priority) { ui.launch { ui.repo.setDone(c, it) } }
                            Spacer(Modifier.width(10.dp))
                            Text(c.value.title, Modifier.weight(1f))
                            TextButton(onClick = { ui.launch { ui.repo.saveTask(c.id, c.value.copy(plannedDate = today.toString())) } }) {
                                Text(if (c.value.plannedDate == today.toString()) "na dziś ✓" else "Na dziś")
                            }
                        }
                    }
                    OutlinedTextField(
                        subtask, { subtask = it }, placeholder = { Text("Dodaj krok") }, singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = {
                            val title = subtask.trim()
                            if (title.isNotEmpty()) ui.launch {
                                ui.repo.saveTask(java.util.UUID.randomUUID().toString(), Task(title = title, parentId = entry.id, projectId = draft.projectId, createdAt = System.currentTimeMillis()))
                            }
                            subtask = ""
                        }),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            TextButton(onClick = {
                ui.launch { ui.repo.deleteTask(entry) }
                ui.undoable("Usunięto: ${entry.value.title}") { ui.repo.restoreTask(entry) }
                onClose()
            }) {
                Icon(Icons.Rounded.DeleteOutline, null, tint = MaterialTheme.colorScheme.error)
                Spacer(Modifier.width(6.dp))
                Text("Usuń", color = MaterialTheme.colorScheme.error)
            }
        }
    }

    when (picking) {
        "plan" -> PickDate(Dates.parse(draft.plannedDate), { draft = draft.copy(plannedDate = it.toString()) }) { picking = null }
        "deadline" -> PickDate(Dates.parse(draft.deadline), { draft = draft.copy(deadline = it.toString()) }) { picking = null }
    }
}

@Composable
fun Field(label: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) { content() }
    }
}

@Composable
fun Choice(label: String, selected: Boolean, accent: Color? = null, onClick: () -> Unit) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label, color = if (!selected && accent != null) accent else Color.Unspecified) },
        shape = CircleShape,
    )
}
