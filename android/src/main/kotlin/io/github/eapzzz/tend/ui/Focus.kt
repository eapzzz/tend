package io.github.eapzzz.tend.ui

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
import java.time.LocalTime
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
    val t = (tasks + done).firstOrNull { it.id == entry.id }?.value ?: entry.value
    val color = taskColor(look, t)
    val start = Dates.minutesOf(t.plannedTime ?: "00:00") * 60
    val end = start + (t.durationMin ?: 0) * 60
    val nowSec by produceState(LocalTime.now().toSecondOfDay()) { while (true) { delay(1000); value = LocalTime.now().toSecondOfDay() } }
    val left = (end - nowSec).coerceAtLeast(0)
    val progress = if (end > start) ((nowSec - start).toFloat() / (end - start)).coerceIn(0f, 1f) else 1f
    var panel by remember { mutableStateOf<String?>(null) }
    androidx.activity.compose.BackHandler(onBack = onClose)

    Box(
        Modifier.fillMaxSize().background(Brush.radialGradient(listOf(color, color.headerShade(), color.headerShade().headerShade()), radius = 2200f))
            .clickable(enabled = false) {},
    ) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = 16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.fillMaxWidth().padding(top = 8.dp)) {
                Box(Modifier.align(Alignment.TopCenter).size(40.dp, 5.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.35f)))
                GlassCircle("close", 40.dp, Modifier.align(Alignment.TopEnd)) { onClose() }
            }
            Text(
                "%d:%02d:%02d".format(left / 3600, left / 60 % 60, left % 60),
                style = Ty.countdown, color = Color.White, modifier = Modifier.padding(top = 4.dp),
            )
            Text("POZOSTAŁO", style = Ty.footnote.copy(letterSpacing = 1.2.sp), color = Color.White.copy(alpha = 0.65f))
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Box(Modifier.width(3.dp).fillMaxHeight(0.92f).background(Color.Black.copy(alpha = 0.25f)))
                Box(
                    Modifier.width(150.dp).fillMaxHeight(0.78f).clip(CircleShape).background(Color(0xFF3A393C)).border(7.dp, Color.White, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(Modifier.align(Alignment.TopCenter).fillMaxWidth().fillMaxHeight(progress).background(Brush.verticalGradient(0.7f to color.copy(alpha = 0.9f), 1f to color.copy(alpha = 0.2f))))
                    Glyph(look.glyph(t) ?: "circle", size = 60.dp, tint = if (progress > 0.5f) Color.White else color)
                }
            }
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(Color.Black.copy(alpha = 0.22f))
                    .border(0.7.dp, Color.White.copy(alpha = 0.18f), RoundedCornerShape(28.dp)).padding(start = 20.dp, top = 16.dp, bottom = 16.dp, end = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    val len = t.durationMin ?: 0
                    Text("${t.plannedTime}–${Dates.hhmm(start / 60 + len)} (${durationLabel(len)})", style = Ty.meta, color = Color.White.copy(alpha = 0.7f))
                    Text(
                        t.title, style = Ty.editorTitle.copy(fontSize = 22.sp), color = Color.White, maxLines = 2, overflow = TextOverflow.Ellipsis,
                        textDecoration = if (t.completedAt != null) TextDecoration.LineThrough else null,
                    )
                }
                CheckRing(Color.White, t.completedAt != null, 25.dp) { d ->
                    val e = (tasks + done).firstOrNull { it.id == entry.id } ?: entry
                    ui.launch { ui.repo.setDone(e, d) }
                    if (d) haptics.complete()
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(
                Modifier.fillMaxWidth().height(52.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.22f)).border(0.7.dp, Color.White.copy(alpha = 0.18f), CircleShape),
                horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically,
            ) {
                listOf("check_box_outline_blank" to "Podzadania", "sticky_note_2" to "Notatki").forEach { (g, label) ->
                    Row(Modifier.clip(CircleShape).clickable { panel = label }.padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Glyph(g, size = 19.dp, tint = Color.White.copy(alpha = 0.85f))
                        Spacer(Modifier.width(6.dp))
                        Text(label, style = Ty.chip, color = Color.White.copy(alpha = 0.85f))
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
                        val e = (tasks + done).firstOrNull { it.id == entry.id } ?: entry
                        ui.launch { ui.repo.saveTask(e.id, e.value.copy(checklist = e.value.checklist.map { if (it.id == c.id) it.copy(done = !it.done) else it })) }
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
