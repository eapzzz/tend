@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package io.github.eapzzz.tend.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.Text
import androidx.compose.material3.toPath
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.graphics.shapes.Morph
import io.github.eapzzz.tend.data.Entry
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import tend.core.IconCatalog
import tend.core.Project
import tend.core.Task

/** Everything a task row needs to know about its neighbours, computed once per list. */
class TaskLookup(tasks: List<Entry<Task>>, done: List<Entry<Task>>, projects: List<Entry<Project>>) {
    val projects = projects.associateBy { it.id }
    private val all = tasks + done
    val byId = all.associateBy { it.id }
    val children = all.filter { it.value.parentId != null }.groupBy { it.value.parentId!! }

    fun project(t: Task) = t.projectId?.let { projects[it] }
    fun hue(t: Task): Hue = t.color?.let(Hue::of)?.takeIf { it != Hue.neutral } ?: project(t)?.let { hueOf(it) } ?: Hue.neutral
    /** Glyph for the pill: the chosen icon, else one guessed from the title (emoji win over a guess). */
    fun glyph(t: Task): String? = t.icon ?: if (t.emoji == null) IconCatalog.guess(t.title) else null
}

/** For widgets and notifications, which know no projects: a task with no colour takes its project's. Only to draw, never to save. */
fun List<Entry<Task>>.coloured(projects: List<Entry<Project>>): List<Entry<Task>> {
    val look = TaskLookup(emptyList(), emptyList(), projects)
    return map { e -> look.hue(e.value).takeIf { it != Hue.neutral }?.let { e.copy(value = e.value.copy(color = it.name)) } ?: e }
}

fun hueOf(p: Entry<Project>): Hue = p.value.hue?.let { Hue.of(it) } ?: Hue.auto(p.id)

fun durationLabel(min: Int): String = when {
    min < 60 -> "$min min"
    min % 60 == 0 -> "${min / 60} godz."
    else -> "${min / 60} godz. ${min % 60} min"
}

/** The check ring's colour: the priority, or a quiet outline without one. */
fun ringColor(priority: Int): Color = if (priority < 4) priorityColor(priority) else Tok.text3

/** "dziś", "do pt 25 gru", "3 dni po terminie", with a colour that warms up as the day comes. */
fun deadlineLabel(d: LocalDate, today: LocalDate): Pair<String, Color> {
    val days = ChronoUnit.DAYS.between(today, d)
    return when {
        days < 0 -> "${tend.core.Pl.days(-days)} po terminie" to Tok.danger
        days == 0L -> "termin dziś" to Tok.danger
        days <= 2 -> "do ${if (days == 1L) "jutra" else Dates.short(d, today)}" to priorityColor(2)
        else -> "do ${Dates.short(d, today)}" to Tok.text2
    }
}

/** A number that rolls to its next value. */
@Composable
fun Rolling(n: Int, style: TextStyle, color: Color, modifier: Modifier = Modifier) {
    AnimatedContent(
        n, modifier,
        transitionSpec = {
            val up = targetState > initialState
            (slideInVertically(Motion.spatial()) { if (up) it else -it } + fadeIn(tween(160))) togetherWith (slideOutVertically(tween(160)) { if (up) -it else it } + fadeOut(tween(100)))
        },
        label = "roll",
    ) { Text("$it", style = style, color = color) }
}

/** Rows rise one after another when a list opens; later arrivals are left to the list's own animation. */
fun Modifier.rise(index: Int, openedAt: Long): Modifier = composed {
    val late = index > 11 || reducedMotionFlag || System.currentTimeMillis() - openedAt > 350
    val p = remember { Animatable(if (late) 1f else 0f) }
    LaunchedEffect(Unit) { if (p.value < 1f) { delay(28L * index); p.animateTo(1f, Motion.spatial()) } }
    graphicsLayer { alpha = p.value.coerceIn(0f, 1f); translationY = (1f - p.value) * 36.dp.toPx() }
}

/** A title that is struck through by a line running along the words, across wrapped lines too. */
@Composable
fun StrikeText(text: String, done: Boolean, style: TextStyle, modifier: Modifier = Modifier, maxLines: Int = 2) {
    val p by animateFloatAsState(if (done) 1f else 0f, if (reducedMotionFlag) tween(0) else tween(340, easing = FastOutSlowInEasing), label = "strike")
    val color by animateColorAsState(if (done) Tok.text3 else Tok.text, tween(340), label = "ink")
    var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
    Text(
        text, style = style, color = color, maxLines = maxLines, overflow = TextOverflow.Ellipsis, onTextLayout = { layout = it },
        modifier = modifier.drawWithContent {
            drawContent()
            val l = layout ?: return@drawWithContent
            if (p <= 0f) return@drawWithContent
            var left = p * (0 until l.lineCount).sumOf { (l.getLineRight(it) - l.getLineLeft(it)).toDouble() }.toFloat()
            for (i in 0 until l.lineCount) {
                val w = minOf(left, l.getLineRight(i) - l.getLineLeft(i))
                if (w <= 0f) break
                val y = l.getLineTop(i) + (l.getLineBottom(i) - l.getLineTop(i)) * 0.54f
                drawLine(color, Offset(l.getLineLeft(i), y), Offset(l.getLineLeft(i) + w, y), 2.dp.toPx(), StrokeCap.Round)
                left -= w
            }
        },
    )
}

/**
 * Hollow ring. Done, it blooms into a filled cookie in [color] with a check, turning a little as
 * it grows, with a few sparks. [ring] is the outline before that; a [soft] ring has a light fill.
 */
@Composable
fun CheckRing(color: Color, done: Boolean, size: Dp = 26.dp, ring: Color = color, soft: Boolean = false, onToggle: (Boolean) -> Unit) {
    var burst by remember { mutableIntStateOf(0) }
    val p by animateFloatAsState(if (done) 1f else 0f, spring(dampingRatio = 0.55f, stiffness = 500f), label = "ring")
    val morph = remember { Morph(MaterialShapes.Circle, MaterialShapes.Cookie9Sided) }
    Box(
        Modifier.size(48.dp).clip(CircleShape).clickable(role = Role.Checkbox) { if (!done) burst++; onToggle(!done) }
            .semantics { contentDescription = if (done) "Zrobione, cofnij" else "Oznacz jako zrobione" },
        contentAlignment = Alignment.Center,
    ) {
        Burst(burst, color, Modifier.size(size * 2.2f))
        Canvas(Modifier.size(size)) {
            val stroke = 2.5.dp.toPx()
            val q = p.coerceIn(0f, 1f)
            if (soft && q < 1f) drawCircle(ring, alpha = 0.18f * (1f - q))
            if (q < 1f) drawCircle(ring, radius = this.size.minDimension / 2 - stroke / 2, style = Stroke(stroke), alpha = 1f - q * 0.6f)
            if (p > 0.02f) {
                val path = morph.toPath(q)
                val m = Matrix(); m.translate(this.size.width / 2, this.size.height / 2); m.rotateZ(45f * q); m.scale(this.size.width * p * 1.12f, this.size.height * p * 1.12f); m.translate(-0.5f, -0.5f)
                path.transform(m)
                drawPath(path, color)
            }
        }
        if (p > 0.3f) Glyph("check", Modifier.graphicsLayer { scaleX = p; scaleY = p; alpha = ((p - 0.3f) / 0.5f).coerceIn(0f, 1f) }, size = size * 0.7f, tint = color.onTone, weight = 700)
    }
}

/**
 * Swipe right to finish, left for the quick changes. Past the threshold the colour fills in, the
 * icon pops and the phone ticks; a finished row leaves in the direction of the swipe.
 */
@Composable
fun SwipeRow(shape: Shape, modifier: Modifier = Modifier, onRight: () -> Unit, onLeft: () -> Unit, content: @Composable () -> Unit) {
    val haptics = rememberHaptics()
    val scope = rememberCoroutineScope()
    val offset = remember { Animatable(0f) }
    var width by remember { mutableIntStateOf(1) }
    var armed by remember { mutableStateOf(false) }
    val right by rememberUpdatedState(onRight)
    val left by rememberUpdatedState(onLeft)
    val pop by animateFloatAsState(if (armed) 1.25f else 0.9f, Motion.fastSpatial(), label = "pop")
    Box(modifier.onSizeChanged { width = it.width }) {
        val x = offset.value
        if (x != 0f) {
            val done = x > 0
            val color = if (done) Tok.palette("leaf") else Tok.accent
            val bg by animateColorAsState(if (armed) color else Tones.container(color), Motion.effect(), label = "bg")
            val ink = if (armed) color.onTone else Tones.onContainer(color)
            Row(
                Modifier.matchParentSize().clip(shape).background(bg).padding(horizontal = 24.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = if (done) Arrangement.Start else Arrangement.End,
            ) {
                val icon: @Composable () -> Unit = { Glyph(if (done) "check" else "tune", Modifier.graphicsLayer { scaleX = pop; scaleY = pop }, size = 24.dp, tint = ink, weight = 700) }
                if (done) icon()
                Text(if (done) "Zrobione" else "Zmień", style = Ty.chip, color = ink, modifier = Modifier.padding(horizontal = 12.dp))
                if (!done) icon()
            }
        }
        Box(
            Modifier.offset { IntOffset(x.roundToInt(), 0) }.pointerInput(Unit) {
                val threshold = { width * 0.28f }
                detectHorizontalDragGestures(
                    onDragEnd = {
                        val v = offset.value
                        armed = false
                        scope.launch {
                            if (v > threshold()) {
                                offset.animateTo(width.toFloat(), tween(180))
                                right()
                                // Normally the row is gone by now; if it stays (undone, still listed), bring it back.
                                delay(500); offset.animateTo(0f, Motion.spatial())
                            } else {
                                if (v < -threshold()) left()
                                offset.animateTo(0f, Motion.fastSpatial())
                            }
                        }
                    },
                    onDragCancel = { armed = false; scope.launch { offset.animateTo(0f, Motion.fastSpatial()) } },
                ) { change, drag ->
                    change.consume()
                    scope.launch { offset.snapTo((offset.value + drag).coerceIn(-width * 0.6f, width * 0.8f)) }
                    val now = abs(offset.value) > threshold()
                    if (now != armed) { armed = now; haptics.threshold() }
                }
            },
        ) { content() }
    }
}

@Composable
private fun MetaItem(glyph: String, text: String, color: Color = Tok.text2) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Glyph(glyph, size = 15.dp, tint = color)
        if (text.isNotEmpty()) Text(text, style = Ty.footnote, color = color, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(start = 4.dp))
    }
}

/** What a task carries, in the order it matters: priority, deadline, when, where, and the small things. */
@Composable
fun TaskMeta(t: Task, look: TaskLookup, today: LocalDate, showDate: Boolean, showProject: Boolean, modifier: Modifier = Modifier) {
    val planned = Dates.parse(t.plannedDate)
    val project = if (showProject) look.project(t) else null
    val due = Dates.parse(t.deadline)
    val showHour = t.plannedTime != null
    if (t.priority == 4 && due == null && !(showDate && planned != null) && !showHour && project == null && t.checklist.isEmpty() && t.notes.isBlank() && t.tags.isEmpty() && (t.durationMin ?: 0) == 0 && t.repeat == null) return
    FlowRow(modifier.padding(top = 5.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
        if (t.priority < 4) MetaItem("flag", "P${t.priority}", priorityColor(t.priority))
        due?.let { val (label, c) = deadlineLabel(it, today); MetaItem("hourglass_top", label, if (t.completedAt != null) Tok.text3 else c) }
        if (showHour) MetaItem("schedule", listOfNotNull(planned?.takeIf { showDate }?.let { Dates.short(it, today) }, t.plannedTime).joinToString(" "))
        else if (showDate && planned != null) MetaItem("event", Dates.short(planned, today))
        t.durationMin?.takeIf { it > 0 }?.let { MetaItem("timelapse", durationLabel(it)) }
        project?.let { MetaItem("folder", it.value.name, hueOf(it).color) }
        if (t.checklist.isNotEmpty()) MetaItem("check_box", "${t.checklist.count { it.done }}/${t.checklist.size}")
        t.tags.forEach { MetaItem("label", it) }
        if (t.repeat != null) MetaItem("repeat", "")
        if (t.notes.isNotBlank()) MetaItem("sticky_note_2", "")
    }
}

/**
 * Lets a completion play out (bloom, strike, a beat) before the task is saved as done and its row
 * folds away; a second tap within that beat takes it back.
 */
class Completion(private val ui: Ui, private val haptics: Haptics, private val e: Entry<Task>) {
    private val saved = e.value.completedAt != null
    private var closing by mutableStateOf(false)
    private var job: Job? = null
    val done get() = saved || closing

    fun finish(wait: Long = 620) {
        if (done) return
        haptics.complete()
        closing = true
        job = ui.app.scope.launch { delay(if (reducedMotionFlag) 0 else wait); ui.finish(e) }
    }

    fun toggle() = when {
        closing -> { job?.cancel(); closing = false; haptics.tick() }
        saved -> { haptics.tick(); ui.launch { ui.repo.setDone(e, false) } }
        else -> finish()
    }
}

@Composable
fun rememberCompletion(e: Entry<Task>): Completion {
    val ui = LocalUi.current
    val haptics = rememberHaptics()
    return remember(e.id, e.value) { Completion(ui, haptics, e) }
}

/** The look of one task in any list: a ring that wears the priority, the title, what it carries, its icon. */
@Composable
fun TaskBody(
    e: Entry<Task>, look: TaskLookup, shape: Shape, completion: Completion, modifier: Modifier = Modifier, bg: Color = Tok.card,
    showDate: Boolean = true, showProject: Boolean = true, originKey: String = e.id, trailing: (@Composable () -> Unit)? = null,
) {
    val t = e.value
    val c = taskColor(look, t)
    Row(
        Modifier.fillMaxWidth().clip(shape).background(bg).then(modifier).heightIn(min = 64.dp).padding(start = 6.dp, end = 12.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CheckRing(if (t.priority < 4) priorityColor(t.priority) else Tok.accent, completion.done, ring = ringColor(t.priority), soft = t.priority < 4) { completion.toggle() }
        Column(Modifier.weight(1f).padding(start = 4.dp, end = 10.dp, top = 6.dp, bottom = 6.dp)) {
            StrikeText(t.title, completion.done, Ty.rowStrong, maxLines = 3)
            TaskMeta(t, look, Dates.today(), showDate, showProject)
        }
        if (trailing != null) trailing() else Box(
            Modifier.size(40.dp).onGloballyPositioned { Origins.rects[originKey] = it.boundsInRoot() }.clip(CircleShape).background(Tones.container(c)),
            contentAlignment = Alignment.Center,
        ) { TaskGlyph(t, look.glyph(t), 22.dp, Tones.onContainer(c)) }
    }
}

/** A task row in lists: tap opens, right finishes, left or a long press opens the quick changes. */
@Composable
fun TaskLine(e: Entry<Task>, look: TaskLookup, shape: Shape, modifier: Modifier = Modifier, bg: Color = Tok.card, showDate: Boolean = true, showProject: Boolean = true, onQuick: (Entry<Task>) -> Unit) {
    val ui = LocalUi.current
    val haptics = rememberHaptics()
    val completion = rememberCompletion(e)
    SwipeRow(shape, modifier, onRight = { completion.finish(0) }, onLeft = { onQuick(e) }) {
        TaskBody(e, look, shape, completion, Modifier.combinedClickable(onLongClick = { haptics.long(); onQuick(e) }) { ui.openTask(e) }, bg, showDate, showProject)
    }
}

/** A quiet line of finished tasks that unfolds. */
@Composable
fun DoneToggle(count: Int, open: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) = MoreToggle("Zrobione", open, count, modifier, onClick)

@Composable
fun MoreToggle(label: String, open: Boolean, count: Int?, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val turn by animateFloatAsState(if (open) 180f else 0f, Motion.fastSpatial(), label = "turn")
    Row(
        modifier.padding(top = 14.dp, bottom = 6.dp).clip(CircleShape).clickable(onClick = onClick).padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (count != null) Glyph("task_alt", Modifier.padding(end = 8.dp), size = 18.dp, tint = Tok.text2)
        Text(label, style = Ty.chip, color = Tok.text2)
        if (count != null) Rolling(count, Ty.chip, Tok.text3, Modifier.padding(start = 8.dp))
        Glyph("expand_more", Modifier.padding(start = 4.dp).graphicsLayer { rotationZ = turn }, size = 20.dp, tint = Tok.text2)
    }
}
