@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package io.github.eapzzz.tend.ui

import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.material3.toShape
import androidx.compose.animation.core.animateFloat
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.eapzzz.tend.data.Entry
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit
import kotlinx.coroutines.delay
import tend.core.Task

/**
 * Structured's Focus screen: the task colour full screen, a countdown to the end, the task's
 * capsule drawn large, and its card with subtasks and notes.
 */
@Composable
fun FocusScreen(entry: Entry<Task>, onClose: () -> Unit) {
    val ui = LocalUi.current
    val haptics = rememberHaptics()
    val tasks by ui.repo.tasks.collectAsStateWithLifecycle()
    val done by ui.repo.doneTasks.collectAsStateWithLifecycle()
    val projects by ui.repo.projects.collectAsStateWithLifecycle()
    val look = remember(tasks, done, projects) { TaskLookup(tasks, done, projects) }
    val current = (tasks + done).filter { it.id == entry.id }.maxByOrNull { it.updatedAt } ?: entry
    val t = current.value
    val color = taskColor(look, t)
    val start = Dates.minutesOf(t.plannedTime ?: "00:00") * 60
    val end = start + (t.durationMin ?: 0) * 60
    // Counted from the task's own midnight, so a late evening can run past it.
    val midnight = (Dates.parse(t.plannedDate) ?: Dates.today()).atStartOfDay()
    fun clock() = ChronoUnit.SECONDS.between(midnight, LocalDateTime.now()).toInt()
    val nowSec by produceState(clock(), midnight) { while (true) { value = clock(); delay(1000) } }
    val left = (end - nowSec).coerceAtLeast(0)
    val progress = if (end > start) ((nowSec - start).toFloat() / (end - start)).coerceIn(0f, 1f) else 1f
    var panel by remember { mutableStateOf<String?>(null) }
    androidx.activity.compose.BackHandler(onBack = onClose)

    // The task's tonal container fills the screen; everything on it uses the matching ink.
    val bg = Tones.container(color)
    val ink = Tones.onContainer(color)
    val spin = androidx.compose.animation.core.rememberInfiniteTransition(label = "focus").animateFloat(0f, 360f, androidx.compose.animation.core.infiniteRepeatable(androidx.compose.animation.core.tween(60_000, easing = androidx.compose.animation.core.LinearEasing)), label = "spin")
    val shown by androidx.compose.animation.core.animateFloatAsState(progress, Motion.slowSpatial(), label = "progress")
    Box(Modifier.fillMaxSize().background(bg).clickable(enabled = false) {}) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = 16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Fokus", style = Ty.navTitle, color = ink, modifier = Modifier.weight(1f).padding(start = 6.dp))
                GlassCircle("close", 44.dp, tint = ink, label = "Zamknij") { onClose() }
            }
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                // A wavy ring that fills to the end of the task, around a slowly turning cookie with the icon.
                Box(Modifier.size(300.dp), contentAlignment = Alignment.Center) {
                    androidx.compose.material3.CircularWavyProgressIndicator(
                        progress = { shown }, modifier = Modifier.fillMaxSize(),
                        color = color, trackColor = ink.copy(alpha = 0.12f),
                        stroke = androidx.compose.ui.graphics.drawscope.Stroke(width = with(androidx.compose.ui.platform.LocalDensity.current) { 10.dp.toPx() }, cap = androidx.compose.ui.graphics.StrokeCap.Round),
                        trackStroke = androidx.compose.ui.graphics.drawscope.Stroke(width = with(androidx.compose.ui.platform.LocalDensity.current) { 10.dp.toPx() }, cap = androidx.compose.ui.graphics.StrokeCap.Round),
                        wavelength = 36.dp, amplitude = { 1f },
                    )
                    Box(
                        Modifier.size(150.dp).graphicsLayer { rotationZ = if (reducedMotionFlag) 0f else spin.value }
                            .clip(androidx.compose.material3.MaterialShapes.Cookie12Sided.toShape()).background(color),
                    )
                    TaskGlyph(t, look.glyph(t), 64.dp, color.onTone)
                }
            }
            Text(
                if (left >= 3600) "%d:%02d:%02d".format(left / 3600, left / 60 % 60, left % 60) else "%d:%02d".format(left / 60, left % 60),
                style = Ty.countdown, color = ink,
            )
            Text(if (left > 0) "do końca, o ${Dates.hhmm(end / 60)}" else "Czas minął. Bez pośpiechu.", style = Ty.meta, color = ink.copy(alpha = 0.75f))
            Spacer(Modifier.height(24.dp))
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(ink.copy(alpha = 0.08f)).padding(start = 20.dp, top = 16.dp, bottom = 16.dp, end = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    val len = t.durationMin ?: 0
                    Text("${t.plannedTime}–${Dates.hhmm(start / 60 + len)} · ${durationLabel(len)}", style = Ty.meta, color = ink.copy(alpha = 0.7f))
                    Text(
                        t.title, style = Ty.editorTitle.copy(fontSize = 22.sp), color = ink, maxLines = 2, overflow = TextOverflow.Ellipsis,
                        textDecoration = if (t.completedAt != null) TextDecoration.LineThrough else null,
                    )
                }
                CheckRing(color, t.completedAt != null, 26.dp) { d ->
                    ui.launch { ui.repo.setDone(current, d) }
                    if (d) haptics.complete()
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("check_box" to "Podzadania", "sticky_note_2" to "Notatki").forEach { (g, label) ->
                    Row(
                        Modifier.weight(1f).height(56.dp).clip(RoundedCornerShape(20.dp)).background(ink.copy(alpha = 0.08f)).clickable { panel = label },
                        horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Glyph(g, size = 20.dp, tint = ink)
                        Spacer(Modifier.width(8.dp))
                        Text(label, style = Ty.chip, color = ink)
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
        }
    }

    when (panel) {
        "Podzadania" -> FloatingSheet({ panel = null }) {
            SheetTitle("Podzadania") { panel = null }
            if (t.checklist.isEmpty()) Text("To zadanie nie ma podzadań.", style = Ty.meta, color = Tok.text3)
            t.checklist.forEach { c ->
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable {
                        haptics.tick()
                        ui.launch { ui.repo.saveTask(current.id, t.copy(checklist = t.checklist.map { if (it.id == c.id) it.copy(done = !it.done) else it })) }
                    }.padding(vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Glyph(if (c.done) "check_box" else "check_box_outline_blank", size = 24.dp, tint = color)
                    Spacer(Modifier.width(14.dp))
                    Text(c.title, style = Ty.row, color = if (c.done) Tok.text3 else Tok.text, textDecoration = if (c.done) TextDecoration.LineThrough else null)
                }
            }
        }
        "Notatki" -> FloatingSheet({ panel = null }) {
            SheetTitle("Notatki") { panel = null }
            Text(t.notes.ifBlank { "Brak notatek." }, style = Ty.row, color = if (t.notes.isBlank()) Tok.text3 else Tok.text)
        }
    }
}
