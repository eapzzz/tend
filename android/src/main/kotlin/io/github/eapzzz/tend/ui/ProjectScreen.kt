package io.github.eapzzz.tend.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.eapzzz.tend.data.Entry
import tend.core.Pl
import kotlinx.datetime.toKotlinLocalDate
import tend.core.QuickAdd
import tend.core.Task

@Composable
fun ProjectScreen(id: String) {
    val ui = LocalUi.current
    val haptics = rememberHaptics()
    val tasks by ui.repo.tasks.collectAsStateWithLifecycle()
    val done by ui.repo.doneTasks.collectAsStateWithLifecycle()
    val projects by ui.repo.projects.collectAsStateWithLifecycle()
    val project = projects.firstOrNull { it.id == id } ?: run { ui.back(); return }
    val look = remember(tasks, done, projects) { TaskLookup(tasks, done, projects) }
    val hue = hueOf(project)
    val today = Dates.today()
    var editing by remember { mutableStateOf(false) }
    var open by remember { mutableStateOf<String?>(null) }
    var reschedule by remember { mutableStateOf<Entry<Task>?>(null) }
    var showDone by rememberSaveable { mutableStateOf(false) }
    var draft by remember { mutableStateOf("") }
    val busy = remember(tasks) { tasks.mapNotNull { Dates.parse(it.value.plannedDate) }.groupingBy { it }.eachCount() }

    val mine = tasks.filter { it.value.projectId == id && it.value.parentId == null }
    val finished = done.filter { it.value.projectId == id && it.value.parentId == null }
    val dated = mine.filter { it.value.plannedDate != null }.groupBy { Dates.parse(it.value.plannedDate)!! }.toSortedMap()
    val undated = mine.filter { it.value.plannedDate == null }.sortedWith(taskOrder)
    val nextDeadline = mine.mapNotNull { Dates.parse(it.value.deadline) }.minOrNull()

    Box(Modifier.fillMaxSize().background(Ink.night)) {
        Box(Modifier.fillMaxWidth().height(320.dp).background(Brush.verticalGradient(listOf(hue.color.copy(alpha = 0.32f), Ink.night))))
        LazyColumn(Modifier.fillMaxSize()) {
            item(key = "header") {
                DetailHeader { RoundIcon(Icons.Rounded.Edit, "Edytuj projekt", bg = Ink.surface2.copy(alpha = 0.7f)) { editing = true } }
                Column(Modifier.padding(horizontal = 22.dp, vertical = 8.dp)) {
                    EmojiTile(project.value.emoji, hue, 72.dp)
                    Spacer(Modifier.height(14.dp))
                    Text(project.value.name, style = MaterialTheme.typography.displayMedium)
                    Text(
                        listOfNotNull(
                            "${mine.size} ${Pl.plural(mine.size.toLong(), "otwarte", "otwarte", "otwartych")}",
                            if (finished.isNotEmpty()) "${finished.size} ${Pl.plural(finished.size.toLong(), "zrobione", "zrobione", "zrobionych")}" else null,
                            nextDeadline?.let { "najbliższy termin ${Dates.short(it, today)}" },
                        ).joinToString(", "),
                        style = MaterialTheme.typography.bodyLarge, color = Ink.muted,
                    )
                }
                Row(
                    Modifier.padding(horizontal = 16.dp, vertical = 12.dp).fillMaxWidth().clip(CircleShape).background(Ink.surface1).padding(horizontal = 18.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Rounded.Add, null, tint = hue.color)
                    Spacer(Modifier.width(12.dp))
                    Box(Modifier.weight(1f)) {
                        if (draft.isEmpty()) Text("Dodaj do „${project.value.name}”", style = MaterialTheme.typography.bodyLarge, color = Ink.faint)
                        BasicTextField(
                            draft, { draft = it }, singleLine = true,
                            textStyle = MaterialTheme.typography.bodyLarge.copy(color = Ink.text), cursorBrush = SolidColor(hue.color),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done, capitalization = KeyboardCapitalization.Sentences),
                            keyboardActions = KeyboardActions(onDone = {
                                if (draft.isNotBlank()) {
                                    val parsed = QuickAdd.parse(draft, today.toKotlinLocalDate())
                                    haptics.confirm()
                                    ui.launch { ui.repo.capture(parsed, null, projectOverride = id) }
                                }
                                draft = ""
                            }),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
            dated.forEach { (date, list) ->
                item(key = "d-$date") {
                    SectionTitle(
                        Dates.short(date, today).replaceFirstChar { it.uppercase() } + if (date.isBefore(today)) " (zaległe)" else "",
                        Modifier.padding(horizontal = 22.dp).animateItem(),
                    )
                }
                items(list.sortedWith(taskOrder), key = { it.id }) { e -> TaskRow(e, look, Modifier.animateItem(), showDate = false, showProject = false, onReschedule = { reschedule = it }) { open = e.id } }
            }
            if (undated.isNotEmpty()) {
                item(key = "undated") { SectionTitle(if (dated.isEmpty()) "Do zrobienia" else "Bez daty", Modifier.padding(horizontal = 22.dp).animateItem()) }
                items(undated, key = { it.id }) { e -> TaskRow(e, look, Modifier.animateItem(), showProject = false, onReschedule = { reschedule = it }) { open = e.id } }
            }
            if (mine.isEmpty()) item(key = "empty") {
                EmptyState(project.value.emoji ?: "✨", if (finished.isEmpty()) "Jeszcze pusto" else "Wszystko zrobione", if (finished.isEmpty()) "Dodaj pierwsze zadanie polem powyżej." else "Projekt czeka na kolejne rzeczy.", Modifier.animateItem())
            }
            if (finished.isNotEmpty()) {
                item(key = "done-toggle") {
                    Row(
                        Modifier.animateItem().padding(horizontal = 14.dp, vertical = 8.dp).clip(CircleShape).clickable { showDone = !showDone }.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Zrobione · ${finished.size}", style = MaterialTheme.typography.labelLarge, color = Ink.muted)
                        Icon(if (showDone) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore, null, tint = Ink.muted)
                    }
                }
                if (showDone) items(finished, key = { "f-" + it.id }) { e -> TaskRow(e, look, Modifier.animateItem(), showProject = false) { open = e.id } }
            }
            bottomClearance()
        }
    }

    if (editing) ProjectEditSheet(project, onDismiss = { editing = false })
    open?.let { tid -> look.byId[tid]?.let { TaskSheet(it, look, busy) { open = null } } ?: run { open = null } }
    reschedule?.let { e ->
        DateSheet("Przełóż: ${e.value.title}", Dates.parse(e.value.plannedDate), busy, onDismiss = { reschedule = null }) { d ->
            ui.launch { ui.repo.saveTask(e.id, e.value.copy(plannedDate = d?.toString())) }
        }
    }
}
