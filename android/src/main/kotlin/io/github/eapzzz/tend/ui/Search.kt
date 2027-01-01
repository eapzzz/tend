package io.github.eapzzz.tend.ui

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.eapzzz.tend.data.Entry
import io.github.eapzzz.tend.ui.mini.MiniApps
import java.text.Normalizer
import tend.core.Task

/** Lowercase without Polish marks, so "zolw" finds "żółw". */
fun fold(s: String): String =
    Normalizer.normalize(s.lowercase().replace('ł', 'l'), Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "")

private sealed interface Hit {
    data class TaskHit(val e: Entry<Task>) : Hit
    data class Other(val glyph: String?, val emoji: String?, val title: String, val meta: String, val route: Route) : Hit
}

/** One field over tasks (done ones too), rhythms, wishes and projects. */
@Composable
fun SearchScreen(onClose: () -> Unit, onTask: (Entry<Task>) -> Unit, onRoute: (Route) -> Unit) {
    val ui = LocalUi.current
    val tasks by ui.repo.tasks.collectAsStateWithLifecycle()
    val done by ui.repo.doneTasks.collectAsStateWithLifecycle()
    val projects by ui.repo.projects.collectAsStateWithLifecycle()
    val rhythms by ui.repo.rhythms.collectAsStateWithLifecycle()
    val wishes by ui.repo.wishes.collectAsStateWithLifecycle()
    val prefs by ui.app.settings.ui.collectAsStateWithLifecycle()
    val look = remember(tasks, done, projects) { TaskLookup(tasks, done, projects) }
    var query by remember { mutableStateOf("") }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    BackHandler(onBack = onClose)

    val q = fold(query.trim())
    val hits = remember(q, tasks, done, rhythms, wishes, projects) {
        if (q.isEmpty()) emptyList() else buildList<Hit> {
            MiniApps.all.filter { m -> fold(m.title).contains(q) || q.length > 2 && m.words.any { it.startsWith(q) } }.forEach {
                if (prefs.shows(it.id)) add(Hit.Other(it.glyph, null, it.title, "Moduł", Route.Mini(it.id))) else add(Hit.Other(it.glyph, null, it.title, "Moduł do dodania", Route.Modules))
            }
            (tasks + done).filter { it.value.parentId == null && (fold(it.value.title).contains(q) || fold(it.value.notes).contains(q)) }
                .sortedWith(compareBy<Entry<Task>> { it.value.completedAt != null }.thenByDescending { it.value.plannedDate ?: "9" })
                .take(40).forEach { add(Hit.TaskHit(it)) }
            rhythms.filter { fold(it.value.name).contains(q) }.forEach { add(Hit.Other(null, it.value.emoji ?: "🔁", it.value.name, "Rytm", Route.Rhythm(it.id))) }
            if (prefs.shows("wishes")) wishes.filter { fold(it.value.title).contains(q) }.forEach { add(Hit.Other("shopping_cart", null, it.value.title, "Zakupy", Route.Wishes)) }
            projects.filter { !it.value.archived && fold(it.value.name).contains(q) }.forEach { add(Hit.Other("folder", null, it.value.name, "Projekt", Route.Project(it.id))) }
        }
    }

    Column(Modifier.fillMaxSize().background(Tok.bgTop).statusBarsPadding().imePadding()) {
        Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Row(
                Modifier.weight(1f).height(46.dp).clip(CircleShape).background(Tok.sheet).padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Glyph("search", size = 21.dp, tint = Tok.text3)
                Spacer(Modifier.width(10.dp))
                BasicTextField(
                    query, { query = it }, singleLine = true,
                    textStyle = Ty.row.copy(color = Tok.text), cursorBrush = SolidColor(Tok.accent),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    modifier = Modifier.weight(1f).focusRequester(focus),
                    decorationBox = { inner -> Box { if (query.isEmpty()) Text("Zadania, rytmy, zakupy…", style = Ty.row, color = Tok.text3); inner() } },
                )
                if (query.isNotEmpty()) Box(Modifier.size(28.dp).clip(CircleShape).clickable(onClickLabel = "Wyczyść") { query = "" }, contentAlignment = Alignment.Center) {
                    Glyph("close", size = 18.dp, tint = Tok.text3)
                }
            }
            Text("Anuluj", style = Ty.row, color = Tok.accent, modifier = Modifier.clip(CircleShape).clickable(onClick = onClose).padding(horizontal = 12.dp, vertical = 10.dp))
        }
        if (q.isNotEmpty() && hits.isEmpty()) Text("Nic nie pasuje do „${query.trim()}”.", style = Ty.meta, color = Tok.text3, modifier = Modifier.padding(horizontal = 26.dp, vertical = 24.dp))
        LazyColumn(contentPadding = PaddingValues(bottom = 40.dp)) {
            items(hits) { h ->
                when (h) {
                    is Hit.TaskHit -> {
                        val t = h.e.value
                        // A series shows the day it opens at, not the day it began.
                        val day = remember(h.e, tasks, done) { ui.repo.occurrence(h.e).value.plannedDate }
                        val when_ = listOfNotNull(
                            day?.let { Dates.parse(it) }?.let { Dates.short(it) } ?: "Inbox",
                            t.plannedTime, t.repeat?.let { repeatLabel(it) },
                        ).joinToString(" · ")
                        Row2(t.icon ?: look.glyph(t) ?: "circle", null, taskColor(look, t), when_, t.title, t.completedAt != null) { onTask(h.e) }
                    }
                    is Hit.Other -> Row2(h.glyph, h.emoji, Tok.accent, h.meta, h.title, false) { onRoute(h.route) }
                }
            }
        }
    }
}

@Composable
private fun Row2(glyph: String?, emoji: String?, tint: Color, meta: String, title: String, done: Boolean, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 22.dp, vertical = 11.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(30.dp), contentAlignment = Alignment.Center) {
            if (emoji != null) Text(emoji, fontSize = 20.sp) else Glyph(glyph ?: "circle", size = 26.dp, tint = tint)
        }
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(meta, style = Ty.footnote, color = Tok.text3, maxLines = 1)
            Text(
                title, style = Ty.rowStrong, maxLines = 1, overflow = TextOverflow.Ellipsis,
                color = if (done) Tok.text3 else Tok.text, textDecoration = if (done) TextDecoration.LineThrough else null,
            )
        }
    }
}
