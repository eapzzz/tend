@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package io.github.eapzzz.tend.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.material3.toShape
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.horizontalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.eapzzz.tend.data.Entry
import java.time.LocalDate
import java.time.LocalTime
import java.time.temporal.ChronoUnit
import java.util.UUID
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.datetime.toKotlinLocalDate
import tend.core.Alert
import tend.core.Anchor
import tend.core.Check
import tend.core.Freq
import tend.core.IconCatalog
import tend.core.IconCategory
import tend.core.Palette
import tend.core.QuickAdd
import tend.core.Repeat
import tend.core.Scope
import tend.core.Task

/** What the editor is opened on. */
sealed interface EditTarget {
    data class Existing(val entry: Entry<Task>) : EditTarget
    data class New(val date: LocalDate?, val startMin: Int?, val inbox: Boolean = false) : EditTarget
}

private val months3 = listOf("sty", "lut", "mar", "kwi", "maj", "cze", "lip", "sie", "wrz", "paź", "lis", "gru")
private val days3 = listOf("pon", "wt", "śr", "czw", "pt", "sob", "nd")
private fun dateLong(d: LocalDate) = "${days3[d.dayOfWeek.value - 1]}, ${d.dayOfMonth} ${months3[d.monthValue - 1]} ${d.year}"
private fun relative(d: LocalDate, today: LocalDate): String {
    val n = ChronoUnit.DAYS.between(today, d)
    return when (n) { 0L -> "Dziś"; 1L -> "Jutro"; -1L -> "Wczoraj"; in 2..Long.MAX_VALUE -> "Za ${tend.core.Pl.days(n)}"; else -> "${tend.core.Pl.days(-n)} temu" }
}

private fun nextQuarter(): Int = LocalTime.now().let { ((it.hour * 60 + it.minute) / 15 + 1) * 15 }.coerceAtMost(23 * 60 + 45)

/**
 * Structured's task editor, full height: a header in the task colour with the big pill, then
 * grouped cards. New tasks go through Title → When → Details like the recording.
 */
@Composable
fun Editor(target: EditTarget, onClose: () -> Unit) {
    val ui = LocalUi.current
    val haptics = rememberHaptics()
    val projects by ui.repo.projects.collectAsStateWithLifecycle()
    val tasks by ui.repo.tasks.collectAsStateWithLifecycle()
    val done by ui.repo.doneTasks.collectAsStateWithLifecycle()
    val prefs by ui.repo.prefs.collectAsStateWithLifecycle()
    val today = Dates.today()
    val isNew = target is EditTarget.New
    // An occurrence has no rule of its own; it shows (and can change) its series' rule.
    val before = remember {
        (target as? EditTarget.Existing)?.entry?.value?.let { t ->
            val sid = t.seriesId
            if (sid != null && t.repeat == null) t.copy(repeat = ui.repo.tasks.value.firstOrNull { it.id == sid }?.value?.repeat) else t
        }
    }
    val id = remember { (target as? EditTarget.Existing)?.entry?.id ?: UUID.randomUUID().toString() }
    var task by remember {
        mutableStateOf(
            before ?: (target as EditTarget.New).let { n ->
                if (n.inbox) Task(title = "", createdAt = System.currentTimeMillis()) else Task(
                    title = "", createdAt = System.currentTimeMillis(), plannedDate = (n.date ?: today).toString(),
                    plannedTime = Dates.hhmm(n.startMin ?: if ((n.date ?: today) == today) nextQuarter() else 9 * 60), durationMin = 15,
                )
            },
        )
    }
    var step by remember { mutableIntStateOf(if (isNew) 0 else 2) }
    var projectName by remember { mutableStateOf<String?>(null) }
    var sheet by remember { mutableStateOf<String?>(null) }
    var askScope by remember { mutableStateOf<String?>(null) }
    var confirmDiscard by remember { mutableStateOf(false) }
    val scroll = rememberScrollState()
    val look = remember(tasks, done, projects) { TaskLookup(tasks, done, projects) }
    val color = Palette.key(task.color)?.let { Tok.palette(it) } ?: look.project(task)?.let { hueOf(it).color } ?: Tok.accent
    val header by animateColorAsState(color.headerShade(), Motion.slowEffect(), label = "header")
    val ink by animateColorAsState(Tones.onContainer(color), Motion.slowEffect(), label = "ink")
    val date = Dates.parse(task.plannedDate)
    val start = task.plannedTime?.let { Dates.minutesOf(it) }
    val past = date != null && (date < today || date == today && start != null && start + (task.durationMin ?: 0) <= LocalTime.now().let { it.hour * 60 + it.minute })
    val glyph = task.icon ?: IconCatalog.guess(task.title) ?: if (isNew && task.title.isBlank()) "edit_note" else "circle"

    fun save(scope: Scope = Scope.THIS) {
        val t = task.copy(title = task.title.trim())
        ui.launch {
            val withProject = projectName?.let { t.copy(projectId = ui.repo.ensureProject(it)) } ?: t
            if (isNew) ui.repo.saveTask(id, withProject) else ui.repo.saveEdit(id, before!!, withProject, scope)
        }
    }

    fun close() {
        if (isNew) {
            if (task.title.isNotBlank() && step > 0) confirmDiscard = true else onClose()
            return
        }
        if (task != before && task.title.isNotBlank()) {
            val sid = before?.seriesId
            if (sid != null && task.repeat != before.repeat) {
                if (task.repeat != null) { askScope = "repeat"; return }
                // "Raz": the series ends with this day, which stays as a single task.
                ui.launch { ui.repo.endSeries(sid, before.occurrenceDate ?: before.plannedDate!!); ui.repo.saveEdit(id, before, task, Scope.THIS) }
                ui.toast("Seria kończy się na tym dniu")
                onClose(); return
            }
            if (sid != null) { askScope = "save"; return }
            save()
        }
        onClose()
    }

    fun create() {
        if (task.title.isBlank()) return
        haptics.complete()
        save()
        ui.toast("Dodane: ${task.title.trim()}")
        onClose()
    }

    androidx.activity.compose.BackHandler { close() }
    val focusManager = androidx.compose.ui.platform.LocalFocusManager.current
    val keyboard = androidx.compose.ui.platform.LocalSoftwareKeyboardController.current
    LaunchedEffect(step) { if (step > 0) { focusManager.clearFocus(); keyboard?.hide() } }

    Column(Modifier.fillMaxSize().background(Tok.sheet)) {
        // ------------------------------------------------ header
        val expanded = scroll.value < 60
        Box(Modifier.fillMaxWidth().background(header)) {
            Column(Modifier.fillMaxWidth()) {
                Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                    GlassCircle("close", tint = ink) { close() }
                    Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                        androidx.compose.animation.AnimatedVisibility(!expanded, enter = fadeIn(), exit = fadeOut()) {
                            Text(task.title.ifBlank { "Nowe zadanie" }, style = Ty.navTitle, color = ink, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(horizontal = 12.dp))
                        }
                    }
                    if (!isNew) GlassCircle("more_vert", tint = ink) { sheet = "more" } else Spacer(Modifier.size(44.dp))
                }
                AnimatedVisibility(expanded, enter = expandVertically(Motion.spatial()) + fadeIn(Motion.effect()), exit = shrinkVertically(Motion.spatial()) + fadeOut(Motion.fastEffect())) {
                    HeaderBody(
                        task, step, color, ink, glyph, past, isNew,
                        onTitle = { task = task.copy(title = it) },
                        onDone = { d -> task = task.copy(completedAt = if (d) System.currentTimeMillis() else null); if (d) haptics.complete() },
                        onPalette = { sheet = "style" },
                        onSubmit = { if (step == 0) step = 1 },
                    )
                }
            }
        }

        // ------------------------------------------------ body
        AnimatedContent(
            step,
            transitionSpec = {
                val forward = targetState > initialState
                (fadeIn(tween(220, 60)) + slideInHorizontally(Motion.spatial()) { if (forward) it / 5 else -it / 5 }) togetherWith
                    (fadeOut(tween(100)) + slideOutHorizontally(Motion.spatial()) { if (forward) -it / 8 else it / 8 })
            },
            label = "step", modifier = Modifier.weight(1f),
        ) { s ->
            when (s) {
                0 -> TitleStep(task.title, tasks + done, look) { picked ->
                    task = task.copy(
                        title = picked.title, icon = picked.icon, color = picked.color, durationMin = picked.durationMin ?: task.durationMin,
                        plannedTime = picked.plannedTime ?: task.plannedTime, projectId = picked.projectId,
                    )
                    step = if ((target as EditTarget.New).inbox) 2 else 1
                }
                1 -> WhenStep(task, today, onTask = { task = it }, onDate = { sheet = "date" })
                else -> DetailsStep(
                    task, look, today, prefs.energyOn, isNew, scroll,
                    projectName = projectName,
                    onTask = { task = it }, onSheet = { sheet = it },
                    onDelete = { if (before?.seriesId != null) askScope = "delete" else { ui.launch { ui.repo.deleteTask(Entry(id, 0, before!!)) }; ui.undoable("Usunięte: ${before!!.title}") { ui.repo.restoreTask(Entry(id, 0, before)) }; onClose() } },
                )
            }
        }
        Box(Modifier.fillMaxWidth().imePadding().navigationBarsPadding().padding(horizontal = 16.dp, vertical = 10.dp)) {
            when {
                step == 0 -> PrimaryButton("Dalej", enabled = task.title.isNotBlank()) {
                    // Quick add still works: "jutro 17 30 min siłownia" fills the date, time and length.
                    val parsed = QuickAdd.parse(task.title, today.toKotlinLocalDate())
                    task = task.copy(
                        title = parsed.title.ifBlank { task.title },
                        plannedDate = parsed.plannedDate ?: task.plannedDate,
                        plannedTime = parsed.plannedTime ?: task.plannedTime,
                        durationMin = parsed.durationMin ?: task.durationMin,
                        deadline = parsed.deadline ?: task.deadline,
                        priority = if (parsed.priority != 4) parsed.priority else task.priority,
                        tags = (task.tags + parsed.tags).distinct(),
                    )
                    projectName = parsed.project ?: projectName
                    step = if ((target as EditTarget.New).inbox && parsed.plannedDate == null && parsed.plannedTime == null) 2 else 1
                }
                step == 1 -> PrimaryButton("Dalej") { step = 2 }
                isNew -> PrimaryButton("Utwórz zadanie", enabled = task.title.isNotBlank()) { create() }
            }
        }
    }

    when (sheet) {
        "date" -> DatePickSheet("Data", date, allowNone = true, onDismiss = { sheet = null }) { d -> task = task.copy(plannedDate = d?.toString(), plannedTime = if (d == null) null else task.plannedTime); sheet = null }
        "deadline" -> DatePickSheet("Termin", Dates.parse(task.deadline), allowNone = true, onDismiss = { sheet = null }) { d -> task = task.copy(deadline = d?.toString()); sheet = null }
        "time" -> TimeSheet(task, onDismiss = { sheet = null }) { task = it }
        "repeat" -> RepeatSheet(task.repeat, date ?: today, onDismiss = { sheet = null }) { r -> task = task.copy(repeat = r) }
        "alerts" -> AlertsSheet(task.alerts ?: prefs.defaultAlerts, onDismiss = { sheet = null }) { task = task.copy(alerts = it) }
        "style" -> StyleSheet(task, tasks + done, onDismiss = { sheet = null }) { task = it }
        "project" -> ProjectPickerSheet(task.projectId, onDismiss = { sheet = null }) { p -> task = task.copy(projectId = p); projectName = null; sheet = null }
        "energy" -> EnergySheet(task.energy, onDismiss = { sheet = null }) { task = task.copy(energy = it); sheet = null }
        "more" -> FloatingSheet({ sheet = null }) {
            SheetTitle("Zadanie") { sheet = null }
            CardGroup {
                CardRow("content_copy".takeIf { IconCatalog.codepoint(it) != null } ?: "add", "Duplikuj", chevron = false, divider = true, onClick = {
                    ui.launch { ui.repo.saveTask(UUID.randomUUID().toString(), task.copy(completedAt = null, createdAt = System.currentTimeMillis(), seriesId = null, occurrenceDate = null)) }
                    ui.toast("Zduplikowane"); sheet = null
                })
                CardRow("inbox", "Przenieś do Inboxu", chevron = false, onClick = { task = task.copy(plannedDate = null, plannedTime = null); sheet = null })
            }
        }
    }
    askScope?.let { what ->
        ScopeSheet(
            when (what) { "delete" -> "Usunąć to zadanie?"; "repeat" -> "Zmienić powtarzanie?"; else -> "Zapisać zmiany?" },
            destructive = what == "delete", allowThis = what != "repeat", onDismiss = { askScope = null },
        ) { scope ->
            if (what == "delete") ui.launch { ui.repo.deleteScoped(Entry(id, 0, before!!), scope) } else save(scope)
            askScope = null
            onClose()
        }
    }
    if (confirmDiscard) FloatingSheet({ confirmDiscard = false }) {
        Text("Odrzucić zmiany?", style = Ty.rowStrong, modifier = Modifier.padding(bottom = 14.dp))
        PrimaryButton("Odrzuć", color = Tok.danger) { confirmDiscard = false; onClose() }
        Spacer(Modifier.height(8.dp))
        PrimaryButton("Wróć do edycji", color = Tok.control) { confirmDiscard = false }
    }
}

@Composable
private fun HeaderBody(
    task: Task, step: Int, color: Color, ink: Color, glyph: String, past: Boolean, isNew: Boolean,
    onTitle: (String) -> Unit, onDone: (Boolean) -> Unit, onPalette: () -> Unit, onSubmit: () -> Unit,
) {
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { if (isNew && step == 0) focus.requestFocus() }
    val len = task.durationMin
    val capsule = step > 1 && task.plannedTime != null && (len ?: 0) > 0
    val h by animateDpAsState(if (capsule) (160f + (len ?: 0).coerceAtMost(120) * 0.35f).dp else 75.dp, Motion.slowSpatial(), label = "pill")
    val filled = (past || task.completedAt != null) && step > 0
    Row(
        Modifier.fillMaxWidth().padding(start = 30.dp, end = 14.dp, top = 14.dp, bottom = 24.dp)
            .drawBehind {
                // The header continues the timeline through the pill.
                val x = 30.dp.toPx() + 37.5.dp.toPx() - 30.dp.toPx()
                drawLine(ink.copy(alpha = 0.18f), Offset(x, -40.dp.toPx()), Offset(x, size.height + 24.dp.toPx()), 3.dp.toPx())
            },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box {
            Box(
                Modifier.width(75.dp).height(h).clip(CircleShape).background(if (filled) color else ink.copy(alpha = 0.1f)).border(3.dp, color, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                AnimatedContent(glyph, transitionSpec = { (scaleIn(Motion.fastSpatial(), initialScale = 0.4f) + fadeIn()) togetherWith (scaleOut(targetScale = 0.4f) + fadeOut()) }, label = "glyph") { g ->
                    if (g == "circle") TaskGlyph(task, null, 34.dp, if (filled) color.onTone else color) else Glyph(g, size = 34.dp, tint = if (filled) color.onTone else color)
                }
            }
            if (step > 1) Box(
                Modifier.align(Alignment.BottomStart).offset(x = (-14).dp, y = (-4).dp).size(38.dp)
                    .clip(androidx.compose.material3.MaterialShapes.Cookie6Sided.toShape()).background(color).clickable(onClick = onPalette),
                contentAlignment = Alignment.Center,
            ) { Glyph("palette", size = 20.dp, tint = color.onTone) }
        }
        Spacer(Modifier.width(22.dp))
        Column(Modifier.weight(1f)) {
            if (step > 0 && task.plannedTime != null) {
                val s = Dates.minutesOf(task.plannedTime!!)
                Text(if ((len ?: 0) > 0) "${task.plannedTime}–${Dates.hhmm(s + len!!)} (${durationLabel(len)})" else task.plannedTime!!, style = Ty.meta, color = ink.copy(alpha = 0.75f))
                Spacer(Modifier.height(2.dp))
            }
            BasicTextField(
                task.title, { v -> if ('\n' in v) onSubmit() else onTitle(v) },
                textStyle = Ty.editorTitle.copy(color = ink),
                cursorBrush = SolidColor(ink),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Next),
                keyboardActions = KeyboardActions(onNext = { onSubmit() }),
                modifier = Modifier.fillMaxWidth().focusRequester(focus),
                decorationBox = { inner ->
                    Column {
                        Box {
                            if (task.title.isEmpty()) Text("Np. Odpisać na maile", style = Ty.editorTitle, color = ink.copy(alpha = 0.45f))
                            inner()
                        }
                        Spacer(Modifier.height(6.dp))
                        Box(Modifier.fillMaxWidth().height(2.dp).clip(CircleShape).background(ink.copy(alpha = 0.35f)))
                    }
                },
            )
            if (step > 0 && (task.repeat != null || task.checklist.isNotEmpty() || task.notes.isNotBlank())) {
                Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (task.repeat != null || task.seriesId != null) Glyph("repeat", size = 17.dp, tint = ink.copy(alpha = 0.75f))
                    if (task.checklist.isNotEmpty()) Row(verticalAlignment = Alignment.CenterVertically) {
                        Glyph("check_box", size = 17.dp, tint = ink.copy(alpha = 0.75f))
                        Text(" ${task.checklist.count { it.done }}/${task.checklist.size}", style = Ty.meta, color = ink.copy(alpha = 0.75f))
                    }
                    if (task.notes.isNotBlank()) Glyph("sticky_note_2", size = 17.dp, tint = ink.copy(alpha = 0.75f))
                }
            }
        }
        if (step > 0) CheckRing(color, task.completedAt != null, 26.dp) { onDone(it) }
    }
}

// ------------------------------------------------------------------ steps

@Composable
private fun TitleStep(query: String, all: List<Entry<Task>>, look: TaskLookup, onPick: (Task) -> Unit) {
    val q = query.trim().lowercase()
    val suggestions = remember(q, all) {
        all.asSequence().map { it.value }.filter { it.parentId == null && it.title.isNotBlank() && (q.isEmpty() || it.title.lowercase().contains(q)) }
            .distinctBy { it.title.lowercase() }.sortedByDescending { it.createdAt }.take(8).toList()
    }
    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        if (suggestions.isNotEmpty()) {
            SectionLabel("Sugestie")
            CardGroup(plain = true) {
                LazyColumn {
                    items(suggestions.size) { i ->
                        val t = suggestions[i]
                        Row(Modifier.fillMaxWidth().clickable { onPick(t) }.padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                            Glyph(t.icon ?: IconCatalog.guess(t.title) ?: "circle", size = 26.dp, tint = taskColor(look, t))
                            Spacer(Modifier.width(16.dp))
                            Column(Modifier.weight(1f)) {
                                if (t.plannedTime != null) Text(
                                    t.plannedTime + ((t.durationMin ?: 0).takeIf { it > 0 }?.let { "–${Dates.hhmm(Dates.minutesOf(t.plannedTime!!) + it)} (${durationLabel(it)})" } ?: ""),
                                    style = Ty.footnote, color = Tok.text3,
                                )
                                Text(t.title, style = Ty.rowStrong, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                        if (i < suggestions.lastIndex) HorizontalDivider(Modifier.padding(start = 58.dp, end = 16.dp), thickness = 1.dp, color = Tok.divider)
                    }
                }
            }
        }
    }
}

/** 0 is a moment: a point in time with no length. */
private val durations = listOf(0, 5, 15, 30, 45, 60, 90)
private fun durationChip(m: Int) = when {
    m == 0 -> "Chwila"
    m < 60 -> "$m min"
    m % 60 == 0 -> "${m / 60} godz."
    else -> "${m / 60},5 godz."
}

@Composable
private fun WhenStep(task: Task, today: LocalDate, onTask: (Task) -> Unit, onDate: () -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
        Spacer(Modifier.height(18.dp))
        val d = Dates.parse(task.plannedDate)
        CardGroup { CardRow("calendar_month", d?.let { dateLong(it) } ?: "Bez daty (Inbox)", d?.let { relative(it, today) }, onClick = onDate) }
        TimeBlock(task, onTask)
    }
}

/** The "Godzina" wheel and "Czas trwania" chips, shared by the When step and the time sheet. */
@Composable
private fun TimeBlock(task: Task, onTask: (Task) -> Unit) {
    SectionLabel("Godzina", trailing = {
        Text(
            if (task.plannedTime == null) "Ustaw" else "Bez godziny", style = Ty.chip, color = Tok.accent,
            modifier = Modifier.clip(CircleShape).clickable { onTask(task.copy(plannedTime = if (task.plannedTime == null) Dates.hhmm(nextQuarter()) else null)) }.padding(horizontal = 10.dp, vertical = 4.dp),
        )
    })
    if (task.plannedTime != null) {
        CardGroup(plain = true) {
            TimeWheel(Dates.minutesOf(task.plannedTime!!), task.durationMin ?: 0) { onTask(task.copy(plannedTime = Dates.hhmm(it))) }
        }
        SectionLabel("Czas trwania")
        val cur = task.durationMin?.takeIf { it > 0 } ?: 0
        androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            (durations + listOfNotNull(cur.takeIf { it !in durations })).forEach { m ->
                val sel = cur == m
                val bg by animateColorAsState(if (sel) Tok.accent else Tok.card, Motion.effect(), label = "dur")
                val fg by animateColorAsState(if (sel) Tok.onAccent else Tok.text, Motion.effect(), label = "durInk")
                val r by animateDpAsState(if (sel) 22.dp else 12.dp, Motion.fastSpatial(), label = "durShape")
                Row(
                    Modifier.height(44.dp).clip(RoundedCornerShape(r)).background(bg).clickable { onTask(task.copy(durationMin = m.takeIf { it > 0 })) }.padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AnimatedVisibility(sel, enter = expandHorizontally(Motion.fastSpatial()) + fadeIn(), exit = shrinkHorizontally(Motion.fastSpatial()) + fadeOut()) {
                        Glyph(if (m == 0) "radio_button_checked" else "check", Modifier.padding(end = 6.dp), size = 18.dp, tint = fg, weight = 600)
                    }
                    Text(durationChip(m), style = Ty.chip, color = fg)
                }
            }
        }
        Text(
            if (cur == 0) "Chwila to punkt w czasie, bez długości: telefon, leki, wyjście z domu." else "Od ${task.plannedTime} do ${Dates.hhmm(Dates.minutesOf(task.plannedTime!!) + cur)}.",
            style = Ty.footnote, color = Tok.text3, modifier = Modifier.padding(start = 8.dp, top = 10.dp),
        )
    }
}

/** A 5-minute wheel; the centred start shows the whole range in an app-colour capsule. */
@Composable
internal fun TimeWheel(startMin: Int, len: Int, onChange: (Int) -> Unit) {
    val haptics = rememberHaptics()
    val rowH = 36.dp
    val rowPx = with(LocalDensity.current) { rowH.toPx() }
    val state = rememberLazyListState(initialFirstVisibleItemIndex = (startMin / 5).coerceIn(0, 287))
    val fling = rememberSnapFlingBehavior(state)
    var centre by remember { mutableIntStateOf(startMin / 5) }
    LaunchedEffect(state) {
        snapshotFlow { state.firstVisibleItemIndex + if (state.firstVisibleItemScrollOffset > rowPx / 2) 1 else 0 }
            .distinctUntilChanged().collect { i ->
                if (i != centre) { centre = i; haptics.tick(); onChange(i * 5) }
            }
    }
    Box(Modifier.fillMaxWidth().height(rowH * 5), contentAlignment = Alignment.Center) {
        Box(Modifier.width(196.dp).height(48.dp).clip(CircleShape).background(Tok.accentContainer))
        LazyColumn(state = state, flingBehavior = fling, contentPadding = PaddingValues(vertical = rowH * 2), modifier = Modifier.fillMaxSize()) {
            items(288) { i ->
                val m = i * 5
                val sel = i == centre
                val distance = kotlin.math.abs(i - centre)
                Box(Modifier.fillMaxWidth().height(rowH), contentAlignment = Alignment.Center) {
                    Text(
                        if (sel && len > 0) "${Dates.hhmm(m)}–${Dates.hhmm(m + len)}" else Dates.hhmm(m),
                        style = if (sel) Ty.rowStrong.copy(fontSize = 19.sp) else Ty.row,
                        color = if (sel) Tok.onAccentContainer else Tok.text.copy(alpha = (0.55f - distance * 0.18f).coerceAtLeast(0.08f)),
                    )
                }
            }
        }
    }
}

@Composable
private fun DetailsStep(
    task: Task, look: TaskLookup, today: LocalDate, energyOn: Boolean, isNew: Boolean, scroll: androidx.compose.foundation.ScrollState,
    projectName: String?, onTask: (Task) -> Unit, onSheet: (String) -> Unit, onDelete: () -> Unit,
) {
    val haptics = rememberHaptics()
    val d = Dates.parse(task.plannedDate)
    Column(Modifier.fillMaxSize().verticalScroll(scroll).padding(horizontal = 16.dp)) {
        Spacer(Modifier.height(18.dp))
        CardGroup {
            CardRow("calendar_month", d?.let { dateLong(it) } ?: "Bez daty (Inbox)", d?.let { relative(it, today) }, divider = true, onClick = { onSheet("date") })
            val s = task.plannedTime?.let { Dates.minutesOf(it) }
            CardRow(
                "schedule", if (s == null) "Dodaj godzinę" else if ((task.durationMin ?: 0) > 0) "${task.plannedTime}–${Dates.hhmm(s + task.durationMin!!)}" else task.plannedTime!!,
                task.durationMin?.takeIf { s != null && it > 0 }?.let { durationLabel(it) }, titleColor = if (s == null) Tok.text2 else Tok.text,
                divider = true, onClick = { onSheet("time") },
            )
            task.repeat?.let { r -> CardRow("repeat", repeatLabel(r), repeatDetail(r, d ?: today), divider = true, onClick = { onSheet("repeat") }) }
            val alerts = task.alerts
            CardRow(if (alerts?.isEmpty() == true) "notifications_off" else "notifications", alerts?.let { if (it.isEmpty()) "Bez przypomnień" else tend.core.Pl.plural(it.size.toLong(), "przypomnienie", "przypomnienia", "przypomnień").let { w -> "${it.size} $w" } } ?: "Domyślne przypomnienia", glyphTint = Tok.text2, onClick = { onSheet("alerts") })
        }
        Row(Modifier.padding(top = 14.dp).horizontalScrollRow(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (task.repeat == null) Chip("repeat", "Powtarzaj") { onSheet("repeat") }
            Chip("folder", projectName ?: look.project(task)?.value?.name ?: "Projekt") { onSheet("project") }
            Chip("flag", task.deadline?.let { "Termin: ${Dates.short(LocalDate.parse(it))}" } ?: "Termin") { onSheet("deadline") }
            if (energyOn) Chip("bolt", energyLabel(task.energy)) { onSheet("energy") }
        }
        Spacer(Modifier.height(14.dp))
        CardGroup(plain = true) {
            task.checklist.forEach { c ->
                Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(44.dp).clickable { haptics.tick(); onTask(task.copy(checklist = task.checklist.map { if (it.id == c.id) it.copy(done = !it.done) else it })) }, contentAlignment = Alignment.CenterStart) {
                        Glyph(if (c.done) "check_box" else "check_box_outline_blank", size = 24.dp, tint = Tok.accent)
                    }
                    BasicTextField(
                        c.title, { v -> onTask(task.copy(checklist = task.checklist.map { if (it.id == c.id) it.copy(title = v) else it })) },
                        textStyle = Ty.row.copy(color = if (c.done) Tok.text3 else Tok.text, textDecoration = if (c.done) TextDecoration.LineThrough else null),
                        cursorBrush = SolidColor(Tok.accent), modifier = Modifier.weight(1f).padding(vertical = 14.dp),
                    )
                    Box(Modifier.size(40.dp).clickable { onTask(task.copy(checklist = task.checklist - c)) }, contentAlignment = Alignment.Center) { Glyph("close", size = 20.dp, tint = Tok.text3) }
                }
                HorizontalDivider(Modifier.padding(horizontal = 16.dp), thickness = 1.dp, color = Tok.divider)
            }
            var newCheck by remember { mutableStateOf("") }
            Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                Glyph("check_box_outline_blank", size = 24.dp, tint = Tok.text3)
                Spacer(Modifier.width(20.dp))
                BasicTextField(
                    newCheck, { newCheck = it },
                    textStyle = Ty.row.copy(color = Tok.text), cursorBrush = SolidColor(Tok.accent), singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = {
                        if (newCheck.isNotBlank()) { onTask(task.copy(checklist = task.checklist + Check(UUID.randomUUID().toString(), newCheck.trim()))); newCheck = "" }
                    }),
                    modifier = Modifier.weight(1f).padding(vertical = 16.dp),
                    decorationBox = { inner -> Box { if (newCheck.isEmpty()) Text("Dodaj podzadanie", style = Ty.row, color = Tok.text3); inner() } },
                )
            }
            HorizontalDivider(Modifier.padding(horizontal = 16.dp), thickness = 1.dp, color = Tok.divider)
            BasicTextField(
                task.notes, { onTask(task.copy(notes = it)) },
                textStyle = Ty.row.copy(color = Tok.text), cursorBrush = SolidColor(Tok.accent),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                modifier = Modifier.fillMaxWidth().heightIn(min = 130.dp).padding(16.dp),
                decorationBox = { inner -> Box { if (task.notes.isEmpty()) Text("Notatki, linki do spotkań, numery telefonów…", style = Ty.row, color = Tok.text3); inner() } },
            )
        }
        if (!isNew) {
            Spacer(Modifier.height(18.dp))
            PrimaryButton("Usuń zadanie", color = Tok.dangerContainer, glyph = "delete", onClick = onDelete)
        }
        Spacer(Modifier.height(40.dp))
    }
}

@Composable
private fun Modifier.horizontalScrollRow(): Modifier = horizontalScroll(rememberScrollState())

@Composable
private fun Chip(glyph: String, label: String, onClick: () -> Unit) {
    Row(
        Modifier.height(44.dp).clip(CircleShape).background(Tok.card).clickable(onClick = onClick).padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Glyph(glyph, size = 20.dp, tint = Tok.text)
        Spacer(Modifier.width(8.dp))
        Text(label, style = Ty.row, maxLines = 1)
    }
}

// ------------------------------------------------------------------ labels

private val weekdaysFull = listOf("poniedziałek", "wtorek", "środa", "czwartek", "piątek", "sobota", "niedziela")
fun repeatLabel(r: Repeat): String = when (r.freq) {
    Freq.DAILY -> if (r.every == 1) "Codziennie" else "Co ${r.every} dni"
    Freq.WEEKLY -> if (r.every == 1) "Co tydzień" else "Co ${r.every} tygodnie"
    Freq.MONTHLY -> if (r.every == 1) "Co miesiąc" else "Co ${r.every} miesiące"
} + if (r.afterDone) " od zrobienia" else ""

private fun repeatDetail(r: Repeat, start: LocalDate): String = when (r.freq) {
    Freq.WEEKLY -> (r.weekdays.ifEmpty { listOf(start.dayOfWeek.value) }).sorted().joinToString(", ") { if (r.weekdays.size > 1) days3[it - 1] else weekdaysFull[it - 1] }
    Freq.MONTHLY -> "${start.dayOfMonth}. dnia"
    Freq.DAILY -> ""
}

private fun energyLabel(e: Int?) = when (e) { null -> "Energia"; -1 -> "Relaks"; 0 -> "Neutralne"; else -> "Wysiłek $e" }

// ------------------------------------------------------------------ sheets

@Composable
fun DatePickSheet(title: String, initial: LocalDate?, allowNone: Boolean, onDismiss: () -> Unit, onPick: (LocalDate?) -> Unit) {
    var month by remember { mutableStateOf((initial ?: Dates.today()).withDayOfMonth(1)) }
    val today = Dates.today()
    FloatingSheet(onDismiss) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("${Dates.month(month.monthValue).replaceFirstChar { it.uppercase() }} ${month.year}", style = Ty.navTitle, modifier = Modifier.weight(1f))
            RoundButton("chevron_left") { month = month.minusMonths(1) }
            Spacer(Modifier.width(6.dp))
            RoundButton("chevron_right") { month = month.plusMonths(1) }
            Spacer(Modifier.width(6.dp))
            Text("Dziś", style = Ty.chip, color = Tok.onAccentContainer, modifier = Modifier.clip(CircleShape).background(Tok.accentContainer).clickable { onPick(today) }.padding(horizontal = 14.dp, vertical = 8.dp))
        }
        Spacer(Modifier.height(12.dp))
        Row { days3.forEach { Text(it, Modifier.weight(1f), style = Ty.footnote.copy(fontSize = 11.sp), color = Tok.text3, textAlign = TextAlign.Center) } }
        val lead = month.dayOfWeek.value - 1
        val count = month.lengthOfMonth()
        for (week in 0 until (lead + count + 6) / 7) {
            Row(Modifier.padding(vertical = 3.dp)) {
                for (i in 0 until 7) {
                    val n = week * 7 + i - lead + 1
                    Box(Modifier.weight(1f).height(40.dp), contentAlignment = Alignment.Center) {
                        if (n in 1..count) {
                            val d = month.withDayOfMonth(n)
                            val sel = d == initial
                            Box(
                                Modifier.size(40.dp).clip(if (sel) androidx.compose.material3.MaterialShapes.Cookie9Sided.toShape() else CircleShape).background(if (sel) Tok.accent else Color.Transparent)
                                    .then(if (d == today && !sel) Modifier.border(2.dp, Tok.accent.copy(alpha = 0.6f), CircleShape) else Modifier).clickable { onPick(d) },
                                contentAlignment = Alignment.Center,
                            ) {
                                Text("$n", style = Ty.dayNumber.copy(fontSize = 16.sp), color = if (sel) Tok.onAccent else if (d == today) Tok.accent else if (d < today) Tok.text3 else Tok.text)
                            }
                        }
                    }
                }
            }
        }
        if (allowNone) {
            Spacer(Modifier.height(10.dp))
            PrimaryButton(if (title == "Termin") "Bez terminu" else "Bez daty (do Inboxu)", color = Tok.control) { onPick(null) }
        }
    }
}

@Composable
private fun TimeSheet(task: Task, onDismiss: () -> Unit, onTask: (Task) -> Unit) {
    var t by remember { mutableStateOf(task) }
    FloatingSheet(onDismiss, scroll = false) {
        SheetTitle("Godzina", onDismiss)
        TimeBlock(t) { t = it; onTask(it) }
        Spacer(Modifier.height(14.dp))
        PrimaryButton("Gotowe", onClick = onDismiss)
    }
}

@Composable
private fun RepeatSheet(current: Repeat?, start: LocalDate, onDismiss: () -> Unit, onSet: (Repeat?) -> Unit) {
    var r by remember { mutableStateOf(current) }
    fun set(v: Repeat?) { r = v; onSet(v) }
    val options = listOf<Pair<String, Freq?>>("Raz" to null, "Codziennie" to Freq.DAILY, "Co tydzień" to Freq.WEEKLY, "Co miesiąc" to Freq.MONTHLY)
    FloatingSheet(onDismiss) {
        SheetTitle("Powtarzanie", onDismiss)
        Row(Modifier.fillMaxWidth().height(50.dp).clip(CircleShape).background(Tok.card).padding(5.dp)) {
            options.forEach { (label, f) ->
                val sel = r?.freq == f
                val bg by animateColorAsState(if (sel) Tok.accent else Color.Transparent, label = "freq")
                Box(Modifier.weight(1f).fillMaxSize().clip(CircleShape).background(bg).clickable { set(f?.let { Repeat(it, weekdays = if (it == Freq.WEEKLY) listOf(start.dayOfWeek.value) else emptyList()) }) }, contentAlignment = Alignment.Center) {
                    Text(label, style = Ty.chip.copy(fontSize = 13.5.sp), color = if (sel) Tok.onAccent else Tok.text2, maxLines = 1)
                }
            }
        }
        val cur = r
        if (cur != null) {
            Spacer(Modifier.height(16.dp))
            CardGroup {
                CardRow(null, "Co ile", null, chevron = false, divider = true, trailing = {
                    RoundButton("remove") { if (cur.every > 1) set(cur.copy(every = cur.every - 1)) }
                    Text("${cur.every}", style = Ty.rowStrong, modifier = Modifier.width(36.dp), textAlign = TextAlign.Center)
                    RoundButton("add") { set(cur.copy(every = (cur.every + 1).coerceAtMost(30))) }
                })
                CardRow(null, "Licz od zrobienia", null, chevron = false, trailing = { TendSwitch(cur.afterDone) { set(cur.copy(afterDone = it)) } })
            }
            if (cur.freq == Freq.WEEKLY && !cur.afterDone) {
                Spacer(Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    (1..7).forEach { wd ->
                        val on = wd in cur.weekdays
                        Box(
                            Modifier.weight(1f).height(44.dp).clip(RoundedCornerShape(if (on) 22.dp else 12.dp)).background(if (on) Tok.accent else Tok.card)
                                .clickable { val next = if (on) cur.weekdays - wd else cur.weekdays + wd; if (next.isNotEmpty()) set(cur.copy(weekdays = next.sorted())) },
                            contentAlignment = Alignment.Center,
                        ) { Text(days3[wd - 1], style = Ty.chip.copy(fontSize = 13.sp), color = if (on) Tok.onAccent else Tok.text2) }
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            Text("Powtarza się od ${dateLong(start)}.", style = Ty.footnote, color = Tok.text3, modifier = Modifier.padding(horizontal = 6.dp))
        }
        Spacer(Modifier.height(14.dp))
        PrimaryButton("Gotowe", onClick = onDismiss)
    }
}

@Composable
fun TendSwitch(on: Boolean, onChange: (Boolean) -> Unit) {
    val haptics = rememberHaptics()
    androidx.compose.material3.Switch(
        on, { haptics.tick(); onChange(it) },
        thumbContent = { androidx.compose.animation.AnimatedVisibility(on, enter = scaleIn() + fadeIn(), exit = scaleOut() + fadeOut()) { Glyph("check", size = 16.dp, tint = Tok.accentContainer, weight = 700) } },
    )
}

private val alertPresets = listOf(
    Alert(Anchor.START, 0) to "Na początku", Alert(Anchor.END, 0) to "Na końcu", Alert(Anchor.START, -5) to "5 min przed",
    Alert(Anchor.START, -15) to "15 min przed", Alert(Anchor.START, -60) to "Godzinę przed",
)

@Composable
private fun AlertsSheet(current: List<Alert>, onDismiss: () -> Unit, onSet: (List<Alert>) -> Unit) {
    var list by remember { mutableStateOf(current) }
    FloatingSheet(onDismiss) {
        SheetTitle("Przypomnienia", onDismiss)
        CardGroup {
            alertPresets.forEachIndexed { i, (a, label) ->
                CardRow("notifications", label, null, glyphTint = Tok.text2, chevron = false, divider = i < alertPresets.lastIndex, trailing = {
                    TendSwitch(a in list) { on -> list = if (on) list + a else list - a; onSet(list) }
                })
            }
        }
        Text("Tend zacznie je wysyłać w etapie z powiadomieniami; ustawienia zapisują się już teraz.", style = Ty.footnote, color = Tok.text3, modifier = Modifier.padding(6.dp, 10.dp))
        PrimaryButton("Gotowe", onClick = onDismiss)
    }
}

@Composable
private fun EnergySheet(current: Int?, onDismiss: () -> Unit, onPick: (Int?) -> Unit) {
    FloatingSheet(onDismiss) {
        SheetTitle("Energia", onDismiss)
        CardGroup {
            listOf<Pair<Int?, String>>(-1 to "Relaks — oddaje energię", 0 to "Neutralne", 1 to "Lekki wysiłek", 2 to "Wysiłek", 3 to "Duży wysiłek", null to "Bez oceny").forEachIndexed { i, (v, label) ->
                CardRow(if (v == -1) "self_improvement" else if (v == null) "remove" else "local_fire_department", label, null, glyphTint = if (v == current) Tok.accent else Tok.text2, chevron = false, divider = i < 5, onClick = { onPick(v) })
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StyleSheet(task: Task, all: List<Entry<Task>>, onDismiss: () -> Unit, onTask: (Task) -> Unit) {
    var t by remember { mutableStateOf(task) }
    var query by remember { mutableStateOf("") }
    fun set(v: Task) { t = v; onTask(v) }
    val haptics = rememberHaptics()
    FloatingSheet(onDismiss) {
        SheetTitle("Kolor i ikona", onDismiss)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            items(Palette.keys) { k ->
                val sel = Palette.key(t.color) == k
                Box(
                    Modifier.size(40.dp).clip(if (sel) androidx.compose.material3.MaterialShapes.Cookie6Sided.toShape() else CircleShape).background(Tok.palette(k))
                        .clickable { haptics.tick(); set(t.copy(color = if (sel) null else k)) },
                    contentAlignment = Alignment.Center,
                ) { if (sel) Glyph("check", size = 20.dp, tint = Tok.palette(k).onTone, weight = 700) }
            }
        }
        val c = Palette.key(t.color)?.let { Tok.palette(it) } ?: Tok.accent
        @Composable
        fun grid(names: List<String>) = FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            names.forEach { n ->
                val sel = t.icon == n
                Box(
                    Modifier.size(46.dp).clip(if (sel) androidx.compose.material3.MaterialShapes.Cookie9Sided.toShape() else CircleShape).background(if (sel) c else Color.Transparent).clickable { haptics.tick(); set(t.copy(icon = n)) },
                    contentAlignment = Alignment.Center,
                ) { Glyph(n, size = 26.dp, tint = if (sel) c.onTone else Tok.text, fill = if (sel) 1f else 0f) }
            }
        }
        Spacer(Modifier.height(14.dp))
        Row(Modifier.fillMaxWidth().height(42.dp).clip(CircleShape).background(Tok.card).padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Glyph("search", size = 20.dp, tint = Tok.text3)
            Spacer(Modifier.width(8.dp))
            BasicTextField(query, { query = it }, textStyle = Ty.row.copy(color = Tok.text), cursorBrush = SolidColor(Tok.accent), singleLine = true, modifier = Modifier.weight(1f),
                decorationBox = { inner -> Box { if (query.isEmpty()) Text("Szukaj ikony", style = Ty.row, color = Tok.text3); inner() } })
        }
        if (query.isNotBlank()) {
            SectionLabel("Wyniki")
            grid(IconCatalog.search(query).map { it.name }.take(36))
        } else {
            val guessed = listOfNotNull(IconCatalog.guess(t.title)) + t.title.split(" ").filter { it.length >= 3 }.flatMap { IconCatalog.search(it).map { d -> d.name } }
            if (guessed.isNotEmpty()) { SectionLabel("Sugestie"); grid(guessed.distinct().take(6)) }
            val recent = all.mapNotNull { it.value.icon }.distinct().take(12)
            if (recent.isNotEmpty()) { SectionLabel("Ostatnio używane"); grid(recent) }
            IconCategory.entries.forEach { cat ->
                val names = IconCatalog.all.filter { it.category == cat }.map { it.name }
                if (names.isNotEmpty()) { SectionLabel(cat.label); grid(names) }
            }
        }
    }
}

@Composable
internal fun ScopeSheet(title: String, destructive: Boolean, allowThis: Boolean = true, onDismiss: () -> Unit, onPick: (Scope) -> Unit) {
    FloatingSheet(onDismiss) {
        Text(title, style = Ty.rowStrong, modifier = Modifier.fillMaxWidth().padding(bottom = 14.dp), textAlign = TextAlign.Center)
        val c = if (destructive) Tok.danger else Tok.accent
        listOf(Scope.THIS to "Tylko to zadanie", Scope.FUTURE to "To i wszystkie następne", Scope.ALL to "Wszystkie w serii").filter { allowThis || it.first != Scope.THIS }.forEach { (s, label) ->
            Box(Modifier.fillMaxWidth().padding(vertical = 4.dp).height(50.dp).clip(CircleShape).background(Tok.card).clickable { onPick(s) }, contentAlignment = Alignment.Center) {
                Text(label, style = Ty.rowStrong, color = c)
            }
        }
        Box(Modifier.fillMaxWidth().padding(top = 4.dp).height(50.dp).clip(CircleShape).background(Tok.control).clickable(onClick = onDismiss), contentAlignment = Alignment.Center) {
            Text("Anuluj", style = Ty.rowStrong)
        }
    }
}
