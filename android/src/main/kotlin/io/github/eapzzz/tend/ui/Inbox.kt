package io.github.eapzzz.tend.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.eapzzz.tend.data.Entry
import tend.core.Task

/** Structured's Inbox: a big title over one card per unscheduled task, + to schedule it. */
@Composable
fun InboxScreen(onOpen: (Entry<Task>) -> Unit, onSearch: () -> Unit) {
    val ui = LocalUi.current
    val haptics = rememberHaptics()
    val tasks by ui.repo.tasks.collectAsStateWithLifecycle()
    val done by ui.repo.doneTasks.collectAsStateWithLifecycle()
    val projects by ui.repo.projects.collectAsStateWithLifecycle()
    val look = remember(tasks, done, projects) { TaskLookup(tasks, done, projects) }
    val inbox = tasks.filter { it.value.parentId == null && it.value.projectId == null && it.value.plannedDate == null && it.value.repeat == null }
        .sortedByDescending { it.value.createdAt }
    val finished = done.filter { it.value.parentId == null && it.value.projectId == null && it.value.plannedDate == null }.take(10)
    var scheduling by remember { mutableStateOf<Entry<Task>?>(null) }

    LazyColumn(Modifier.fillMaxSize().background(Tok.bgTop), contentPadding = PaddingValues(bottom = 150.dp)) {
        item(key = "title") {
            TabHeader(
                "Inbox",
                if (inbox.isEmpty()) null else tend.core.Pl.plural(inbox.size.toLong(), "rzecz czeka", "rzeczy czekają", "rzeczy czeka").let { "${inbox.size} $it na swój dzień" },
            ) { RoundButton("search", size = 44.dp, onClick = onSearch) }
        }
        if (inbox.isEmpty()) item(key = "empty") {
            EmptyState("inbox", "Pusto w Inboxie", "To, co dodasz bez daty, poczeka tu, aż znajdziesz na to czas.", Modifier.animateItem())
        }
        itemsIndexed(inbox, key = { _, e -> e.id }) { i, e ->
            SwipeRow(
                onRight = {
                    haptics.complete()
                    ui.launch { ui.repo.setDone(e, true) }
                    ui.undoable("Zrobione: ${e.value.title}") { ui.repo.setDone(e.copy(value = e.value.copy(completedAt = 1)), false) }
                },
                onLeft = {
                    ui.launch { ui.repo.deleteTask(e) }
                    ui.undoable("Usunięte: ${e.value.title}") { ui.repo.restoreTask(e) }
                },
                modifier = Modifier.animateItem().padding(horizontal = 16.dp).padding(bottom = 2.dp),
            ) {
                InboxCard(e, look, segment(i, inbox.size), onOpen = { onOpen(e) }) { scheduling = e }
            }
        }
        if (finished.isNotEmpty()) {
            item(key = "done-title") { SectionLabel("Zrobione", Modifier.padding(horizontal = 16.dp)) }
            items(finished, key = { "d" + it.id }) { e ->
                Row(Modifier.animateItem().fillMaxWidth().clickable { onOpen(e) }.padding(horizontal = 26.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Glyph("check_circle", size = 22.dp, tint = taskColor(look, e.value).copy(alpha = 0.7f))
                    Spacer(Modifier.width(14.dp))
                    Text(e.value.title, style = Ty.row, color = Tok.text3, textDecoration = TextDecoration.LineThrough, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }

    scheduling?.let { e ->
        DatePickSheet("Kiedy?", null, allowNone = false, onDismiss = { scheduling = null }) { d ->
            if (d != null) {
                ui.launch { ui.repo.saveTask(e.id, e.value.copy(plannedDate = d.toString())) }
                ui.toast("Zaplanowane na ${Dates.short(d)}")
                haptics.tick()
            }
            scheduling = null
        }
    }
}

@Composable
private fun InboxCard(e: Entry<Task>, look: TaskLookup, shape: androidx.compose.ui.graphics.Shape, onOpen: () -> Unit, onSchedule: () -> Unit) {
    val t = e.value
    val c = taskColor(look, t)
    Row(
        Modifier.fillMaxWidth().onGloballyPositioned { Origins.rects[e.id] = it.boundsInRoot() }
            .clip(shape).background(Tok.card).clickable(onClick = onOpen).padding(start = 14.dp, top = 12.dp, bottom = 12.dp, end = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(44.dp).clip(CircleShape).background(Tones.container(c)), contentAlignment = Alignment.Center) {
            TaskGlyph(t, look.glyph(t), 24.dp, Tones.onContainer(c))
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            val meta = listOfNotNull(t.durationMin?.takeIf { it > 0 }?.let { durationLabel(it) }, t.checklist.takeIf { it.isNotEmpty() }?.let { "${it.count { c -> c.done }}/${it.size}" })
            if (meta.isNotEmpty()) Text(meta.joinToString("  ·  "), style = Ty.footnote, color = Tok.text3)
            Text(t.title, style = Ty.rowStrong, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        Box(Modifier.size(44.dp).clip(RoundedCornerShape(14.dp)).background(Tok.secondaryContainer).clickable(onClick = onSchedule), contentAlignment = Alignment.Center) {
            Glyph("event_available", size = 22.dp, tint = Tok.onSecondaryContainer, contentDescription = "Zaplanuj")
        }
    }
}
