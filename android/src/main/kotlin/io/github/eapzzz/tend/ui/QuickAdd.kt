@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package io.github.eapzzz.tend.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.Text
import androidx.compose.material3.toPath
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.graphics.shapes.Morph
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.eapzzz.tend.data.Entry
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.datetime.toKotlinLocalDate
import tend.core.ParsedTask
import tend.core.Pl
import tend.core.Project
import tend.core.QuickAdd
import tend.core.Task
import tend.core.Token
import tend.core.TokenKind
import tend.core.foldPl
import tend.core.over

/** An empty task to start quick add from. */
fun draft(day: java.time.LocalDate? = null, startMin: Int? = null, projectId: String? = null, title: String = "") = Task(
    title = title, createdAt = 0, plannedDate = day?.toString(), plannedTime = startMin?.let(Dates::hhmm), durationMin = startMin?.let { 30 }, projectId = projectId,
)

/** A thought typed but not saved comes back the next time quick add opens. shortcut: lives as long as the process. */
private object Unsent { var text = "" }

private fun tokenColor(t: Token, project: Entry<Project>?): Color = when (t.kind) {
    TokenKind.DATE, TokenKind.DURATION -> Tok.accent
    TokenKind.TIME -> Tok.tertiary
    TokenKind.DEADLINE -> priorityColor(2)
    TokenKind.PRIORITY -> priorityColor(t.label.last().digitToInt()).takeIf { t.label != "p4" } ?: Tok.text2
    TokenKind.PROJECT -> project?.let { hueOf(it).color } ?: Tok.palette("night")
    TokenKind.TAG -> Tok.palette("leaf")
}

/** Colours recognised words in place, so you see what was understood before saving. */
private class Highlight(val tokens: List<Token>, val project: Entry<Project>?) : VisualTransformation {
    override fun filter(text: AnnotatedString) = TransformedText(
        buildAnnotatedString {
            append(text)
            tokens.filter { it.end <= text.length }.forEach { val c = tokenColor(it, project); addStyle(SpanStyle(color = c, background = c.copy(alpha = 0.18f)), it.start, it.end) }
        },
        OffsetMapping.Identity,
    )
}

private enum class Tray { DAY, PRIORITY, DEADLINE, HOUR, PROJECT }

/**
 * The one way to add things: type, Enter, next thought. Words the parser knows turn into chips;
 * a chip opens its choices right there, above the keyboard. After saving, the panel stays with
 * the same day and project. [grow] shapes the panel while it opens and closes.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun QuickAddPanel(start: Task, grow: Modifier, onMore: (Task) -> Unit, onClose: () -> Unit) {
    val ui = LocalUi.current
    val haptics = rememberHaptics()
    val projects by ui.repo.projects.collectAsStateWithLifecycle()
    val tasks by ui.repo.tasks.collectAsStateWithLifecycle()
    val done by ui.repo.doneTasks.collectAsStateWithLifecycle()
    val focus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    val today = Dates.today()
    val kToday = today.toKotlinLocalDate()
    val keeps = start.title.isBlank() && start.notes.isBlank()
    var value by remember { mutableStateOf((if (keeps) Unsent.text else start.title).let { TextFieldValue(it, TextRange(it.length)) }) }
    var base by remember { mutableStateOf(start.copy(title = "")) }
    var tray by remember { mutableStateOf<Tray?>(null) }
    var sheet by remember { mutableStateOf<String?>(null) }
    var saved by remember { mutableIntStateOf(0) }
    var flown by remember { mutableStateOf("" to "") }

    val lines = value.text.lines().filter { it.isNotBlank() }
    val parsed = remember(value.text, kToday) { if (lines.size > 1) ParsedTask(title = value.text.trim()) else QuickAdd.parse(value.text, kToday) }
    val typedProject = parsed.project?.let { ui.repo.projectNamed(it) }
    val task = parsed.over(base, kToday).let { it.copy(projectId = typedProject?.id ?: it.projectId) }
    val project = task.projectId?.let { id -> projects.firstOrNull { it.id == id } }
    val ready = value.text.isNotBlank()

    /** Kept with every letter: a notification or a turned phone can take the panel away at any time. */
    fun keep(v: TextFieldValue) { value = v; if (keeps) Unsent.text = v.text }
    fun write(t: String) = keep(TextFieldValue(t, TextRange(t.length)))
    fun close() { keyboard?.hide(); onClose() }

    /** A button beats a typed word: then everything recognised moves from the text into the draft. */
    fun choose(kind: TokenKind, change: (Task) -> Task) {
        if (parsed.tokens.any { it.kind == kind }) {
            val known = parsed.tokens.filter { it.kind != TokenKind.PROJECT || typedProject != null || kind == TokenKind.PROJECT }
            write(known.sortedByDescending { it.start }.fold(value.text) { s, t -> s.removeRange(t.start, t.end) }.replace(Regex("\\s+"), " ").trim())
            base = task.copy(title = "")
        }
        base = change(base)
    }

    fun submit() {
        if (!ready) return
        val all = lines.map { QuickAdd.parse(it, kToday) }
        val from = base
        ui.launch {
            val ids = all.mapNotNull { it.project }.distinctBy { it.foldPl() }.associate { it.foldPl() to ui.repo.ensureProject(it) }
            // Newer tasks stand higher, so a pasted list goes in from its end to keep its order.
            all.asReversed().forEach { p -> ui.repo.add(p.over(from, kToday).let { it.copy(projectId = p.project?.foldPl()?.let(ids::get) ?: it.projectId) }) }
        }
        haptics.complete()
        flown = (if (all.size > 1) "${all.size} ${Pl.plural(all.size.toLong(), "zadanie", "zadania", "zadań")}" else all[0].title) to landing(task, project, parsed.project)
        saved++
        tray = null
        base = draft().copy(plannedDate = from.plannedDate, projectId = from.projectId, priority = start.priority)
        write("")
        // A task made from a place is one errand, not the start of a list.
        if (start.link != null) { ui.toast("Dodane: ${flown.first}"); onClose() }
    }

    BackHandler { if (tray != null) tray = null else close() }
    // Putting the keyboard away means "done here"; the calendar hides it too, but only for a moment.
    val ime = WindowInsets.isImeVisible
    var wasUp by remember { mutableStateOf(false) }
    LaunchedEffect(ime) { if (ime) wasUp = true else if (wasUp && sheet == null) close() }
    // A sheet that has just closed still holds the window for a moment; the keyboard comes when it lets go.
    val ours = LocalWindowInfo.current.isWindowFocused
    LaunchedEffect(sheet, ours) { if (sheet != null) wasUp = false else if (ours) { focus.requestFocus(); keyboard?.show() } }

    Box(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize().clickable(interactionSource = null, indication = null, onClickLabel = "Zamknij") { close() })
        Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth()) {
            Box(Modifier.fillMaxWidth().height(64.dp), contentAlignment = Alignment.BottomCenter) { Flight(saved, flown.first, flown.second) }
            Column(
                Modifier.fillMaxWidth().then(grow).clip(RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp)).background(Tok.sheet)
                    .pointerInput(Unit) { detectTapGestures { } } // a tap beside a button must not fall through and close the panel
                    .windowInsetsPadding(WindowInsets.ime.union(WindowInsets.navigationBars)),
            ) {
                Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 12.dp, top = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Landing(landing(task, project, parsed.project), task, project, Modifier.weight(1f))
                    AnimatedVisibility(saved > 0) {
                        Row(Modifier.padding(end = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                            Glyph("check", size = 18.dp, tint = Tok.palette("leaf"), weight = 700)
                            Rolling(saved, Ty.chip, Tok.palette("leaf"), Modifier.padding(start = 4.dp))
                        }
                    }
                    RoundButton("tune", label = "Wszystkie szczegóły", bg = Color.Transparent, tint = Tok.text2) {
                        val t = task
                        ui.launch { onMore(t.copy(title = if (ready) parsed.title else "", projectId = parsed.project?.let { ui.repo.ensureProject(it) } ?: t.projectId)) }
                        Unsent.text = ""
                    }
                }
                BasicTextField(
                    value,
                    { v ->
                        // A keyboard with its own Enter key writes a line break; a pasted list has more of them.
                        if (v.text.length == value.text.length + 1 && v.text.count { it == '\n' } > value.text.count { it == '\n' }) submit() else keep(v)
                    },
                    textStyle = Ty.navTitle.copy(color = Tok.text), cursorBrush = SolidColor(Tok.accent),
                    visualTransformation = Highlight(parsed.tokens, typedProject), maxLines = 6,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(onSend = { submit() }),
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp).heightIn(min = 30.dp).focusRequester(focus),
                    decorationBox = { inner ->
                        Box {
                            if (value.text.isEmpty()) Text(if (saved > 0) "Coś jeszcze?" else "Co masz w głowie?", style = Ty.navTitle, color = Tok.text3)
                            inner()
                        }
                    },
                )
                AnimatedVisibility(value.text.isEmpty() && saved == 0, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut(tween(80))) {
                    Text("Rozumiem np. „dentysta jutro 17 p1 do piątku #zdrowie”", style = Ty.footnote, color = Tok.text3, modifier = Modifier.padding(start = 20.dp, end = 20.dp, bottom = 10.dp))
                }
                Suggestions(
                    value.text, parsed.title.takeIf { ready && lines.size == 1 }.orEmpty(), tasks + done, projects,
                    onTitle = { t ->
                        val rest = parsed.tokens.joinToString(" ") { value.text.substring(it.start, it.end).trim() }
                        write("${t.title} $rest".trim() + " ")
                        base = base.copy(icon = t.icon, color = t.color, emoji = t.emoji, durationMin = base.durationMin ?: t.durationMin, projectId = base.projectId ?: t.projectId)
                    },
                    onProject = { p -> write(value.text.substringBeforeLast('#')); base = base.copy(projectId = p.id) },
                )
                Row(Modifier.fillMaxWidth().padding(bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    LazyRow(Modifier.weight(1f).fadeEnd(), horizontalArrangement = Arrangement.spacedBy(6.dp), contentPadding = PaddingValues(start = 16.dp, end = 24.dp)) {
                        items(Tray.entries, key = { it.name }) { k ->
                            val planned = Dates.parse(task.plannedDate)
                            val due = Dates.parse(task.deadline)
                            val (glyph, label, color) = when (k) {
                                Tray.DAY -> Triple("event", planned?.let { Dates.short(it, today).replaceFirstChar { c -> c.uppercase() } } ?: "Dzień", Tok.accent.takeIf { planned != null })
                                Tray.PRIORITY -> Triple("flag", if (task.priority < 4) "P${task.priority}" else "Priorytet", priorityColor(task.priority).takeIf { task.priority < 4 })
                                Tray.DEADLINE -> Triple("hourglass_top", due?.let { deadlineLabel(it, today).first } ?: "Termin", priorityColor(2).takeIf { due != null })
                                Tray.HOUR -> Triple("schedule", listOfNotNull(task.plannedTime, task.durationMin?.takeIf { it > 0 }?.let(::durationLabel)).joinToString(" · ").ifEmpty { "Godzina" }, Tok.tertiary.takeIf { task.plannedTime != null || task.durationMin != null })
                                Tray.PROJECT -> Triple("folder", project?.value?.name ?: parsed.project ?: "Projekt", project?.let { hueOf(it).color } ?: Tok.palette("night").takeIf { parsed.project != null })
                            }
                            PropertyChip(glyph, label, color, open = tray == k) { haptics.tick(); tray = if (tray == k) null else k }
                        }
                    }
                    SendButton(ready, saved, Modifier.padding(end = 14.dp)) { submit() }
                }
                AnimatedContent(
                    tray,
                    transitionSpec = {
                        (slideInVertically(Motion.spatial()) { it / 3 } + fadeIn(tween(160, 40))) togetherWith (slideOutVertically(tween(140)) { it / 4 } + fadeOut(tween(90))) using SizeTransform(clip = true) { _, _ -> Motion.spatial() }
                    },
                    label = "tray",
                ) { t ->
                    Column(Modifier.fillMaxWidth().padding(bottom = if (t == null) 0.dp else 14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        val pad = 16.dp
                        when (t) {
                            null -> Unit
                            Tray.DAY -> DayChoices(Dates.parse(task.plannedDate), "Bez dnia", pad, onCalendar = { sheet = "day" }) { d -> choose(TokenKind.DATE) { it.copy(plannedDate = d?.toString(), plannedTime = if (d == null) null else it.plannedTime) } }
                            Tray.PRIORITY -> PriorityChoices(task.priority, Modifier.padding(horizontal = pad)) { p -> choose(TokenKind.PRIORITY) { it.copy(priority = p) }; tray = null }
                            Tray.DEADLINE -> DayChoices(Dates.parse(task.deadline), "Bez terminu", pad, color = priorityColor(2), onCalendar = { sheet = "deadline" }) { d -> choose(TokenKind.DEADLINE) { it.copy(deadline = d?.toString()) } }
                            Tray.HOUR -> {
                                HourChoices(task.plannedTime, Dates.parse(task.plannedDate), task.durationMin?.takeIf { it > 0 } ?: 30, pad) { h -> choose(TokenKind.TIME) { it.copy(plannedTime = h, plannedDate = it.plannedDate ?: if (h != null) today.toString() else null, durationMin = it.durationMin ?: if (h != null) 30 else null) } }
                                LengthChoices(task.durationMin, pad) { m -> choose(TokenKind.DURATION) { it.copy(durationMin = m) } }
                            }
                            Tray.PROJECT -> ProjectChoices(task.projectId, pad, onNew = { sheet = "project" }) { id -> choose(TokenKind.PROJECT) { it.copy(projectId = id) }; tray = null }
                        }
                    }
                }
            }
        }
    }

    when (sheet) {
        "day" -> DatePickSheet("Kiedy?", Dates.parse(task.plannedDate), allowNone = false, onDismiss = { sheet = null }) { d -> choose(TokenKind.DATE) { it.copy(plannedDate = d.toString()) }; sheet = null }
        "deadline" -> DatePickSheet("Termin", Dates.parse(task.deadline), allowNone = false, onDismiss = { sheet = null }) { d -> choose(TokenKind.DEADLINE) { it.copy(deadline = d.toString()) }; sheet = null }
        "project" -> ProjectEditSheet(null, onDismiss = { sheet = null }) { id -> choose(TokenKind.PROJECT) { it.copy(projectId = id) } }
    }
}

/** Chips slide out of sight under a soft edge instead of being cut. */
private fun Modifier.fadeEnd() = graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }.drawWithContent {
    drawContent()
    drawRect(Brush.horizontalGradient(listOf(Color.Black, Color.Transparent), size.width - 28.dp.toPx(), size.width), blendMode = BlendMode.DstIn)
}

/** Where the task goes when you press Enter, in words. */
private fun landing(t: Task, project: Entry<Project>?, typed: String?): String {
    val day = Dates.parse(t.plannedDate)?.let { Dates.short(it).replaceFirstChar { c -> c.uppercase() } }
    val name = project?.value?.name ?: typed
    return when {
        day != null && t.plannedTime != null -> "$day o ${t.plannedTime}"
        day != null -> "$day, bez godziny"
        name != null -> name
        else -> "Inbox"
    } + if (day != null && name != null) " · $name" else ""
}

@Composable
private fun Landing(text: String, t: Task, project: Entry<Project>?, modifier: Modifier) {
    val color by animateColorAsState(project?.let { hueOf(it).color } ?: Tok.accent, Motion.effect(), label = "land")
    val glyph = when { t.plannedTime != null -> "view_agenda"; t.plannedDate != null -> "today"; project != null -> "folder"; else -> "inbox" }
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        AnimatedContent(glyph, transitionSpec = { fadeIn(tween(140)) togetherWith fadeOut(tween(90)) }, label = "glyph") { Glyph(it, size = 18.dp, tint = color) }
        AnimatedContent(
            text, Modifier.padding(start = 8.dp),
            transitionSpec = { (slideInVertically(Motion.spatial()) { it } + fadeIn(tween(140))) togetherWith (slideOutVertically(tween(140)) { -it } + fadeOut(tween(90))) }, label = "where",
        ) { Text(it, style = Ty.chip, color = color, maxLines = 1, overflow = TextOverflow.Ellipsis) }
    }
}

/** One property as a chip; it pops when a typed word fills it in. */
@Composable
private fun PropertyChip(glyph: String, label: String, color: Color?, open: Boolean, onClick: () -> Unit) {
    val bg by animateColorAsState(if (color != null) Tones.container(color) else Tok.control, Motion.effect(), label = "bg")
    val ink by animateColorAsState(if (color != null) Tones.onContainer(color) else Tok.text2, Motion.effect(), label = "ink")
    val r by animateDpAsState(if (open) 12.dp else 22.dp, Motion.fastSpatial(), label = "r")
    val pop = remember { Animatable(1f) }
    val first = remember { booleanArrayOf(true) }
    LaunchedEffect(label) { if (first[0]) first[0] = false else if (!reducedMotionFlag) { pop.snapTo(1.14f); pop.animateTo(1f, Motion.fastSpatial()) } }
    Row(
        Modifier.graphicsLayer { scaleX = pop.value; scaleY = pop.value }.height(44.dp).clip(RoundedCornerShape(r)).background(bg).clickable(onClick = onClick).padding(start = 12.dp, end = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Glyph(glyph, size = 19.dp, tint = color ?: Tok.text2, fill = if (color != null) 1f else 0f)
        Text(label, style = Ty.chip, color = ink, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(start = 7.dp).widthIn(max = 180.dp))
    }
}

/** A circle that blooms into a cookie once there is something to save, and turns with each save. */
@Composable
private fun SendButton(ready: Boolean, saved: Int, modifier: Modifier, onClick: () -> Unit) {
    val bloom by animateFloatAsState(if (ready) 1f else 0f, Motion.fastSpatial(), label = "bloom")
    val bg by animateColorAsState(if (ready) Tok.accent else Tok.control, Motion.effect(), label = "bg")
    val ink by animateColorAsState(if (ready) Tok.onAccent else Tok.text3, Motion.effect(), label = "ink")
    val turn by animateFloatAsState(if (reducedMotionFlag) 0f else saved * 160f, Motion.slowSpatial(), label = "turn")
    val morph = remember { Morph(MaterialShapes.Circle, MaterialShapes.Cookie9Sided) }
    Box(
        modifier.size(52.dp).drawBehind {
            val path = morph.toPath(bloom.coerceIn(0f, 1f))
            val m = Matrix(); m.translate(size.width / 2, size.height / 2); m.rotateZ(turn + 40f * bloom); m.scale(size.width, size.height); m.translate(-0.5f, -0.5f)
            path.transform(m)
            drawPath(path, bg)
        }.clip(CircleShape).clickable(enabled = ready, onClick = onClick).semantics { contentDescription = "Zapisz" },
        contentAlignment = Alignment.Center,
    ) { Glyph("arrow_upward", size = 26.dp, tint = ink, weight = 700) }
}

/** The saved task leaves as a pill flying up from the panel. */
@Composable
private fun Flight(n: Int, title: String, where: String) {
    if (n == 0) return
    val rise = remember(n) { Animatable(0f) }
    val fade = remember(n) { Animatable(1f) }
    LaunchedEffect(n) { launch { rise.animateTo(1f, Motion.spatial()) }; delay(750); fade.animateTo(0f, tween(260)) }
    Row(
        Modifier.padding(horizontal = 24.dp).graphicsLayer {
            val p = rise.value
            translationY = (1f - p) * 56.dp.toPx() - (1f - fade.value) * 28.dp.toPx() - 12.dp.toPx()
            alpha = fade.value * p.coerceIn(0f, 1f); scaleX = 0.8f + 0.2f * p; scaleY = 0.8f + 0.2f * p
        }.clip(CircleShape).background(Tok.accentContainer).padding(start = 6.dp, end = 16.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(28.dp).graphicsLayer { rotationZ = -180f * (1f - rise.value) }.clip(MaterialShapes.Cookie9Sided.toShape()).background(Tok.accent), contentAlignment = Alignment.Center) { Glyph("check", size = 18.dp, tint = Tok.onAccent, weight = 700) }
        Text(title, style = Ty.chip, color = Tok.onAccentContainer, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false).padding(start = 8.dp))
        Text(where, style = Ty.footnote, color = Tok.onAccentContainer.copy(alpha = 0.75f), maxLines = 1, modifier = Modifier.padding(start = 8.dp))
    }
}

/** Earlier tasks that start the same way (they bring their icon, length and project), or projects after "#". */
@Composable
private fun Suggestions(text: String, title: String, all: List<Entry<Task>>, projects: List<Entry<Project>>, onTitle: (Task) -> Unit, onProject: (Entry<Project>) -> Unit) {
    val hash = Regex("(?<!\\S)#(\\S*)$").find(text)?.groupValues?.get(1)
    val q = fold(title.trim())
    val found = remember(q, all) {
        if (q.length < 2) emptyList() else all.asSequence().map { it.value }.filter { t -> t.parentId == null && fold(t.title).let { it.startsWith(q) && it != q } }
            .sortedByDescending { it.createdAt }.distinctBy { fold(it.title) }.take(4).toList()
    }
    val named = if (hash == null) emptyList() else projects.filter { !it.value.archived && fold(it.value.name).contains(fold(hash)) }.take(6)
    AnimatedVisibility(named.isNotEmpty() || hash == null && found.isNotEmpty(), enter = expandVertically(Motion.spatial()) + fadeIn(), exit = shrinkVertically(Motion.spatial()) + fadeOut(tween(90))) {
        LazyRow(Modifier.padding(bottom = 10.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), contentPadding = PaddingValues(horizontal = 16.dp)) {
            if (hash != null) items(named, key = { it.id }) { p -> Choice(p.value.name, false, "folder", hueOf(p).color, Tok.card) { onProject(p) } }
            else items(found, key = { it.title }) { t -> Choice(t.title.take(40), false, "history", idle = Tok.card) { onTitle(t) } }
        }
    }
}
