package io.github.eapzzz.tend.ui.school

import android.content.Intent
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withLink
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import io.github.eapzzz.tend.school.LibrusError
import io.github.eapzzz.tend.ui.Dates
import io.github.eapzzz.tend.ui.EmptyState
import io.github.eapzzz.tend.ui.Glyph
import io.github.eapzzz.tend.ui.LocalUi
import io.github.eapzzz.tend.ui.Motion
import io.github.eapzzz.tend.ui.PrimaryButton
import io.github.eapzzz.tend.ui.SectionLabel
import io.github.eapzzz.tend.ui.SoftField
import io.github.eapzzz.tend.ui.Tok
import io.github.eapzzz.tend.ui.Tones
import io.github.eapzzz.tend.ui.Ty
import io.github.eapzzz.tend.ui.bottomClearance
import io.github.eapzzz.tend.ui.draft
import io.github.eapzzz.tend.ui.mini.MiniNav
import io.github.eapzzz.tend.ui.reducedMotionFlag
import io.github.eapzzz.tend.ui.rememberHaptics
import io.github.eapzzz.tend.ui.rise
import io.github.eapzzz.tend.ui.segment
import java.time.LocalDate
import kotlinx.coroutines.launch
import tend.core.foldPl
import tend.core.school.Diary
import tend.core.school.FullLetter
import tend.core.school.HomeworkItem
import tend.core.school.Letter
import tend.core.school.Recipient
import io.github.eapzzz.tend.ui.mini.card
import io.github.eapzzz.tend.ui.mini.MiniHeader

@Composable
fun InboxPlace(nav: MiniNav, st: SchoolState, d: Diary) {
    var sent by remember { mutableStateOf(false) }
    val today = Dates.today()
    Column(Modifier.fillMaxSize()) {
        MiniHeader(nav, "Poczta", null)
        Choice(
            listOf("Listy", "Ogłoszenia", "Zadania", "Uwagi"), st.inbox, Modifier.padding(start = 16.dp, end = 16.dp, bottom = 6.dp),
            marks = setOfNotNull(0.takeIf { d.messages.any { it.readDate == null } }, 1.takeIf { d.schoolNotices.any { !it.wasRead } }),
        ) { st.inbox = it }
        AnimatedContent(
            st.inbox, Modifier.fillMaxSize(),
            transitionSpec = {
                val side = if (targetState > initialState) 1 else -1
                if (reducedMotionFlag) fadeIn(tween(120)) togetherWith fadeOut(tween(120))
                else (slideInHorizontally(Motion.spatial()) { side * it / 6 } + fadeIn(tween(200, 60))) togetherWith (slideOutHorizontally(Motion.spatial()) { -side * it / 6 } + fadeOut(tween(100)))
            }, label = "box",
        ) { box ->
            val opened = rememberSaveable { System.currentTimeMillis() }
            LazyColumn(Modifier.fillMaxSize()) {
                item(key = "top") { Spacer(Modifier.height(8.dp)) }
                when (box) {
                    0 -> {
                        val list = if (sent) d.sentMessages else d.messages
                        if (!d.messagesAvailable && list.isEmpty()) item(key = "off") { EmptyState("mail", "Bez wiadomości", "Ta szkoła nie ma w Librusie modułu Wiadomości albo nie odpowiedział.") }
                        else {
                            item(key = "sent") {
                                SectionLabel(if (sent) "Wysłane" else "Odebrane", Modifier.padding(horizontal = 18.dp)) { Text(if (sent) "Odebrane" else "Wysłane", style = Ty.chip, color = Tok.accent, modifier = Modifier.clip(CircleShape).clickable { sent = !sent }.padding(horizontal = 12.dp, vertical = 6.dp)) }
                            }
                            if (list.isEmpty()) item(key = "none") { EmptyState("mail", "Pusto", if (sent) "Nic jeszcze nie wysłano." else "Nowe wiadomości pojawią się tu same.") }
                            itemsIndexed(list, key = { _, l -> "${l.mailbox}/${l.id}" }) { i, l -> LetterRow(l, d, segment(i, list.size), Modifier.animateItem().rise(i, opened)) { st.open(Level.LetterAt(l.id, l.mailbox)) } }
                        }
                    }
                    1 -> {
                        val list = d.schoolNotices.sortedByDescending { it.creationDate ?: it.startDate ?: "" }
                        if (list.isEmpty()) item(key = "none") { EmptyState("campaign", "Cisza", "Szkoła nic teraz nie ogłasza.") }
                        itemsIndexed(list, key = { _, n -> n.id }) { i, n ->
                            InboxRow(n.subject, n.content.replace(Regex("\\s+"), " "), day(n.creationDate ?: n.startDate)?.let { near(it) }, !n.wasRead, segment(i, list.size), Modifier.animateItem().rise(i, opened), "notice/${n.id}", { Face("campaign", null, Tok.palette("night")) }) { st.open(Level.NoticeAt(n.id)) }
                        }
                    }
                    2 -> {
                        val list = d.homeworkAssignments.sortedBy { it.dueDate ?: "9" }
                        val (ahead, past) = list.partition { (day(it.dueDate) ?: today) >= today }
                        if (list.isEmpty()) item(key = "none") { EmptyState("assignment", "Nic do oddania", "Zadania domowe z Librusa pojawią się tu same.") }
                        itemsIndexed(ahead, key = { _, h -> "h/${h.id}" }) { i, h -> HomeworkRow(h, d, today, segment(i, ahead.size), Modifier.animateItem().rise(i, opened)) }
                        if (past.isNotEmpty()) {
                            item(key = "past") { SectionLabel("Po terminie", Modifier.padding(horizontal = 18.dp)) }
                            itemsIndexed(past.reversed().take(20), key = { _, h -> "h/${h.id}" }) { i, h -> HomeworkRow(h, d, today, segment(i, past.size.coerceAtMost(20)), Modifier.animateItem()) }
                        }
                    }
                    else -> {
                        val list = d.notes.sortedByDescending { it.date ?: "" }
                        if (list.isEmpty()) item(key = "none") { EmptyState("sentiment_satisfied", "Czysto", "Żadnych uwag ani pochwał.") }
                        itemsIndexed(list, key = { _, n -> "n/${n.id}" }) { i, n ->
                            val good = n.sentiment == "positive"; val c = Tok.palette(if (good) "leaf" else if (n.sentiment == "negative") "red" else "night")
                            Row(Modifier.animateItem().rise(i, opened).padding(start = 16.dp, end = 16.dp, bottom = 2.dp).fillMaxWidth().clip(segment(i, list.size)).background(Tok.card).padding(16.dp)) {
                                Face(if (good) "thumb_up" else if (n.sentiment == "negative") "thumb_down" else "sticky_note_2", null, c)
                                Column(Modifier.padding(start = 14.dp)) {
                                    Text(d.noteCategories[n.categoryId] ?: if (good) "Pochwała" else "Uwaga", style = Ty.rowStrong)
                                    Text(n.text.trim(), style = Ty.meta, color = Tok.text2, modifier = Modifier.padding(top = 2.dp))
                                    Text(listOfNotNull(day(n.date)?.let { near(it) }, d.teacher(n.teacherId)).joinToString(" · "), style = Ty.footnote, color = Tok.text3, modifier = Modifier.padding(top = 4.dp))
                                }
                            }
                        }
                    }
                }
                bottomClearance()
            }
        }
    }
}

@Composable
private fun Face(glyph: String?, letters: String?, c: androidx.compose.ui.graphics.Color, modifier: Modifier = Modifier) = Box(modifier.size(44.dp).clip(CircleShape).background(Tones.container(c)), contentAlignment = Alignment.Center) {
    if (letters != null) Text(letters, style = Ty.chip, color = Tones.onContainer(c)) else Glyph(glyph!!, size = 22.dp, tint = Tones.onContainer(c))
}

private fun faceColor(name: String) = Tok.palette(listOf("coral", "orange", "yellow", "leaf", "night", "forest", "red", "deepblue")[Math.floorMod(name.hashCode(), 8)])

@Composable
private fun LetterRow(l: Letter, d: Diary, shape: RoundedCornerShape, modifier: Modifier, onClick: () -> Unit) {
    val who = d.person(l.receiverName ?: l.senderName)
    val at = day(l.sendDate)?.let { if (it == Dates.today()) time(l.sendDate) ?: "dziś" else near(it) }
    InboxRow(who, l.topic, at, l.mailbox == "inbox" && l.readDate == null, shape, modifier, "letter/${l.id}", { Face(null, initials(who), faceColor(who), Modifier.samePart("letter/${l.id}/face")) }, l.hasAttachment, onClick)
}

@Composable
private fun InboxRow(title: String, line: String, at: String?, fresh: Boolean, shape: RoundedCornerShape, modifier: Modifier, key: String, face: @Composable () -> Unit, clip: Boolean = false, onClick: () -> Unit) = Row(
    modifier.padding(start = 16.dp, end = 16.dp, bottom = 2.dp).seedCard(key, shape, if (fresh) Tok.secondaryContainer else Tok.card).fillMaxWidth().clickable(onClick = onClick).onCard().heightIn(min = 76.dp).padding(horizontal = 16.dp, vertical = 12.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    face()
    Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
        Text(title, style = Ty.rowStrong, color = if (fresh) Tok.onSecondaryContainer else Tok.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(line, style = Ty.meta.let { if (fresh) it.copy(fontWeight = FontWeight(700)) else it }, color = if (fresh) Tok.onSecondaryContainer else Tok.text2, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
    Column(horizontalAlignment = Alignment.End) { if (at != null) Text(at, style = Ty.hour, color = if (fresh) Tok.accent else Tok.text3); if (clip) Glyph("attach_file", Modifier.padding(top = 4.dp), size = 16.dp, tint = Tok.text3, contentDescription = "z załącznikiem") }
}

@Composable
private fun HomeworkRow(h: HomeworkItem, d: Diary, today: LocalDate, shape: RoundedCornerShape, modifier: Modifier) {
    val ui = LocalUi.current
    var open by remember { mutableStateOf(false) }
    val due = day(h.dueDate)
    val subject = h.lessonId?.let { d.lessonSubjects[it] }?.let(d::subject) ?: d.teacher(h.teacherId)
    Column(modifier.padding(start = 16.dp, end = 16.dp, bottom = 2.dp).fillMaxWidth().clip(shape).background(Tok.card).clickable { open = !open }.padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Face("assignment", null, Tok.palette("coral"))
            Column(Modifier.weight(1f).padding(horizontal = 14.dp)) { Text(h.topic.ifBlank { "Zadanie domowe" }, style = Ty.rowStrong); if (subject != null) Text(subject, style = Ty.footnote, color = Tok.text2) }
            if (due != null) Tag(near(due), Tok.palette(if (due < today) "red" else if (due <= today.plusDays(1)) "orange" else "night"))
        }
        AnimatedVisibility(open, enter = expandVertically(Motion.spatial()) + fadeIn(), exit = shrinkVertically(Motion.spatial()) + fadeOut()) {
            Column(Modifier.padding(top = 12.dp)) {
                if (h.text.isNotBlank()) SelectionContainer { Text(linked(h.text.trim()), style = Ty.row, color = Tok.text2) }
                h.attachments.forEach { f -> Attachment(f.id, "", f.filename) }
                if (due != null && due >= today) PrimaryButton("Dodaj do zadań", Modifier.padding(top = 14.dp), glyph = "add_task") {
                    ui.add(draft(title = h.topic.ifBlank { "Zadanie domowe" }).copy(deadline = due.minusDays(1).coerceAtLeast(today).toString(), notes = listOfNotNull(subject, h.text.trim().ifBlank { null }).joinToString("\n")))
                }
            }
        }
    }
}

/** Addresses in school messages can be tapped. */
@Composable
private fun linked(text: String): AnnotatedString = buildAnnotatedString {
    var at = 0
    val style = TextLinkStyles(SpanStyle(color = Tok.accent, textDecoration = TextDecoration.Underline))
    Regex("https?://[^\\s<>\"]+[^\\s<>\".,;:)]").findAll(text).forEach { m -> append(text.substring(at, m.range.first)); withLink(LinkAnnotation.Url(m.value, style)) { append(m.value) }; at = m.range.last + 1 }
    append(text.substring(at))
}

@Composable
private fun Attachment(id: String, letterId: String, name: String?) {
    val ui = LocalUi.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    Row(
        Modifier.padding(top = 10.dp).fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Tok.control).clickable(enabled = !busy) {
            busy = true
            scope.launch {
                try {
                    val f = ui.data.school.file(id, letterId, name)
                    val uri = FileProvider.getUriForFile(context, context.packageName + ".files", f)
                    val type = android.webkit.MimeTypeMap.getSingleton().getMimeTypeFromExtension(f.extension.lowercase()) ?: "application/octet-stream"
                    context.startActivity(Intent.createChooser(Intent(Intent.ACTION_VIEW).setDataAndType(uri, type).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION), null))
                } catch (e: LibrusError) { ui.toast("Nie udało się pobrać załącznika") } finally { busy = false }
            }
        }.padding(14.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        if (busy) CircularProgressIndicator(Modifier.size(22.dp), color = Tok.accent, strokeWidth = 2.5.dp) else Glyph("attach_file", size = 22.dp, tint = Tok.accent)
        Text(name ?: "Załącznik", style = Ty.rowStrong, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(start = 12.dp))
    }
}

// ---------------------------------------------------------------- reading

@Composable
fun LetterScreen(at: Level.LetterAt, d: Diary, st: SchoolState) {
    val ui = LocalUi.current
    val source = ui.data.school
    val haptics = rememberHaptics()
    val l = remember(at) { (if (at.box == "outbox") d.sentMessages else d.messages).firstOrNull { it.id == at.id } } ?: return LaunchedEffect(at) { st.back() }
    var full by remember(at) { mutableStateOf<FullLetter?>(null) }
    var failed by remember(at) { mutableStateOf<String?>(null) }
    var answer by rememberSaveable(at.id) { mutableStateOf("") }
    var sending by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(at) { try { full = source.letter(l) } catch (e: LibrusError) { failed = e.kind } }
    LaunchedEffect(at) { source.news.value.filter { it.about == l.id && !it.seen }.map { it.id }.let { source.seen(it); clearNotes(ui, it) } }
    val who = d.person(l.receiverName ?: l.senderName)
    Column(Modifier.grownCard("letter/${l.id}", RoundedCornerShape(0.dp), Tok.bgTop).fillMaxSize().onCard().imePadding()) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            LevelHeader(l.topic.ifBlank { "Bez tematu" }, st)
            Row(Modifier.padding(horizontal = 20.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Face(null, initials(who), faceColor(who), Modifier.samePart("letter/${l.id}/face"))
                Column(Modifier.padding(start = 14.dp)) {
                    Text((if (at.box == "outbox") "Do: " else "") + who, style = Ty.rowStrong)
                    Text(listOfNotNull(day(l.sendDate)?.let { Dates.long(it) }, time(l.sendDate)).joinToString(", "), style = Ty.footnote, color = Tok.text2)
                }
            }
            AnimatedContent(full, transitionSpec = { fadeIn(tween(240)) togetherWith fadeOut(tween(120)) }, label = "body") { f ->
                Column(Modifier.padding(horizontal = 22.dp, vertical = 8.dp)) {
                    SelectionContainer { Text(linked((f?.content ?: l.content).trim()), style = Ty.row.copy(lineHeight = Ty.row.fontSize * 1.5f), color = if (f == null) Tok.text2 else Tok.text) }
                    if (f == null && failed == null) Row(Modifier.padding(top = 14.dp), verticalAlignment = Alignment.CenterVertically) { CircularProgressIndicator(Modifier.size(18.dp), color = Tok.accent, strokeWidth = 2.5.dp); Text("Pobieram całość", style = Ty.footnote, color = Tok.text3, modifier = Modifier.padding(start = 10.dp)) }
                    if (failed != null) Text("To tylko początek. ${trouble(failed!!)}", style = Ty.footnote, color = Tok.palette("orange"), modifier = Modifier.padding(top = 14.dp))
                    f?.attachments?.forEach { Attachment(it.id, l.id, it.filename) }
                }
            }
            Spacer(Modifier.height(24.dp))
        }
        AnimatedVisibility(full != null && at.box == "inbox" && !full!!.noReply, enter = expandVertically(Motion.spatial()) + fadeIn(), exit = shrinkVertically() + fadeOut()) {
            Row(Modifier.fillMaxWidth().background(Tok.sheet).navigationBarsPadding().padding(12.dp), verticalAlignment = Alignment.Bottom) {
                SoftField(answer, { answer = it }, "Odpowiedz", Modifier.weight(1f).heightIn(max = 180.dp), singleLine = false)
                Box(Modifier.padding(start = 10.dp).size(56.dp).card(if (answer.isBlank()) Tok.control else Tok.accent, RoundedCornerShape(20.dp)) {
                    if (answer.isNotBlank() && !sending) {
                        sending = true
                        scope.launch { try { source.reply(l, answer.trim()); haptics.complete(); answer = ""; ui.toast("Odpowiedź wysłana"); st.back() } catch (e: LibrusError) { ui.toast(trouble(e.kind)) } finally { sending = false } }
                    }
                }, contentAlignment = Alignment.Center) { if (sending) CircularProgressIndicator(Modifier.size(24.dp), color = Tok.onAccent, strokeWidth = 3.dp) else Glyph("send", size = 24.dp, tint = if (answer.isBlank()) Tok.text3 else Tok.onAccent, contentDescription = "Wyślij") }
            }
        }
    }
}

@Composable
fun NoticeScreen(id: String, d: Diary, st: SchoolState) {
    val ui = LocalUi.current
    val n = d.schoolNotices.firstOrNull { it.id == id } ?: return LaunchedEffect(id) { st.back() }
    LaunchedEffect(id) {
        ui.data.school.news.value.filter { it.about == id && !it.seen }.map { it.id }.let { ui.data.school.seen(it); clearNotes(ui, it) }
        if (!n.wasRead) runCatching { ui.data.school.readNotice(id) }
    }
    Column(Modifier.grownCard("notice/$id", RoundedCornerShape(0.dp), Tok.bgTop).fillMaxSize().onCard().verticalScroll(rememberScrollState()).navigationBarsPadding()) {
        LevelHeader(n.subject.ifBlank { "Ogłoszenie" }, st)
        Text(day(n.creationDate ?: n.startDate)?.let { Dates.long(it) }.orEmpty(), style = Ty.footnote, color = Tok.text2, modifier = Modifier.padding(horizontal = 22.dp, vertical = 6.dp))
        SelectionContainer(Modifier.padding(horizontal = 22.dp, vertical = 10.dp)) { Text(linked(n.content.trim()), style = Ty.row.copy(lineHeight = Ty.row.fontSize * 1.5f)) }
        Spacer(Modifier.height(32.dp))
    }
}

// ---------------------------------------------------------------- writing

@Composable
fun WriteScreen(at: Level.Write, d: Diary, st: SchoolState) {
    val ui = LocalUi.current
    val source = ui.data.school
    val haptics = rememberHaptics()
    val scope = rememberCoroutineScope()
    var people by remember { mutableStateOf<List<Recipient>?>(null) }
    var failed by remember { mutableStateOf<String?>(null) }
    var to by remember { mutableStateOf<Recipient?>(null) }
    var query by rememberSaveable { mutableStateOf("") }
    var topic by rememberSaveable { mutableStateOf("") }
    var text by rememberSaveable { mutableStateOf("") }
    var sending by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { try { people = source.recipients(); at.to?.let { id -> to = people?.firstOrNull { it.accountId == id } } } catch (e: LibrusError) { failed = e.kind } }
    Column(Modifier.fillMaxSize().imePadding()) {
        LevelHeader("Nowa wiadomość", st)
        AnimatedContent(to, Modifier.weight(1f), transitionSpec = { (fadeIn(tween(200, 60)) + slideInHorizontally(Motion.spatial()) { (if (targetState != null) 1 else -1) * it / 7 }) togetherWith fadeOut(tween(110)) }, label = "step") { chosen ->
            if (chosen == null) Column {
                SoftField(query, { query = it }, "Do kogo? Nazwisko albo przedmiot", Modifier.padding(16.dp))
                val q = query.foldPl().trim()
                val found = people.orEmpty().filter { q.isEmpty() || (it.name + " " + it.subjects.joinToString(" ") + " " + it.groupName).foldPl().contains(q) }.distinctBy { it.accountId }
                if (people == null) Box(Modifier.fillMaxWidth().padding(40.dp), contentAlignment = Alignment.Center) { if (failed == null) CircularProgressIndicator(color = Tok.accent) else Text(trouble(failed!!), style = Ty.meta, color = Tok.text2) }
                else LazyColumn(Modifier.fillMaxSize()) {
                    itemsIndexed(found, key = { _, r -> r.accountId }) { i, r ->
                        Row(Modifier.animateItem().padding(start = 16.dp, end = 16.dp, bottom = 2.dp).fillMaxWidth().clip(segment(i, found.size)).background(Tok.card).clickable { haptics.tick(); to = r }.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                            val who = d.person(r.name); Face(null, initials(who), faceColor(who))
                            Column(Modifier.padding(start = 14.dp)) { Text(who, style = Ty.rowStrong); Text(r.subjects.joinToString(", ").ifBlank { r.groupName }, style = Ty.footnote, color = Tok.text2, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                        }
                    }
                    bottomClearance()
                }
            } else Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp).navigationBarsPadding(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                val who = d.person(chosen.name)
                Row(Modifier.clip(CircleShape).background(Tok.secondaryContainer).clickable { to = null }.padding(start = 6.dp, end = 14.dp, top = 6.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) { Face(null, initials(who), faceColor(who)); Text(who, style = Ty.rowStrong, color = Tok.onSecondaryContainer, modifier = Modifier.padding(horizontal = 12.dp)); Glyph("close", size = 18.dp, tint = Tok.onSecondaryContainer, contentDescription = "Zmień odbiorcę") }
                SoftField(topic, { topic = it }, "Temat")
                SoftField(text, { text = it }, "Treść", Modifier.heightIn(min = 180.dp), singleLine = false)
                PrimaryButton(if (sending) "Wysyłam…" else "Wyślij", enabled = !sending && topic.isNotBlank() && text.isNotBlank(), glyph = "send") {
                    sending = true
                    scope.launch { try { source.send(chosen, topic.trim(), text.trim()); haptics.complete(); ui.toast("Wysłane do: $who"); st.back() } catch (e: LibrusError) { ui.toast(trouble(e.kind)) } finally { sending = false } }
                }
            }
        }
    }
}
