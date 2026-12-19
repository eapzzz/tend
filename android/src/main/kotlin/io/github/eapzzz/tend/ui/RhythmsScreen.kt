package io.github.eapzzz.tend.ui

import kotlinx.datetime.toKotlinTimeZone
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.eapzzz.tend.data.Entry
import java.time.ZoneId
import kotlinx.coroutines.delay
import tend.core.Pl
import tend.core.Rhythm
import tend.core.RhythmEvent
import tend.core.RhythmSummary
import tend.core.Rhythms

fun rhythmHue(r: Entry<Rhythm>): Hue = r.value.hue?.let(Hue::of) ?: Hue.auto(r.id)

/** How far into its usual interval a rhythm is: 0 = just done, 1 = at the usual time. */
fun freshness(s: RhythmSummary, since: Long?, reminderDays: Int?): Float? {
    val limit = reminderDays ?: s.typicalDays?.last ?: return null
    return since?.let { (it.toFloat() / limit.coerceAtLeast(1)) }
}

private val Suggestions = listOf(
    "🪒" to "Golenie", "✂️" to "Paznokcie", "🛏️" to "Pranie pościeli", "🧹" to "Ścieranie kurzu",
    "💻" to "Czyszczenie komputera", "🪴" to "Podlewanie kwiatów", "💈" to "Fryzjer", "📞" to "Telefon do babci",
)

@Composable
fun RhythmsScreen() {
    val ui = LocalUi.current
    val rhythms by ui.repo.rhythms.collectAsStateWithLifecycle()
    val events by ui.repo.events.collectAsStateWithLifecycle()
    val byRhythm = remember(events) { events.groupBy { it.value.rhythmId } }
    var adding by remember { mutableStateOf(false) }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) { while (true) { delay(60_000); now = System.currentTimeMillis() } }
    val zone = ZoneId.systemDefault()

    val active = rhythms.filter { !it.value.archived }
    val summaries = remember(active, byRhythm) { active.associate { it.id to Rhythms.summarize(byRhythm[it.id].orEmpty().map { e -> e.value.at }) } }
    val sorted = active.sortedByDescending { r ->
        val s = summaries.getValue(r.id)
        val since = s.last?.let { Rhythms.daysSince(it, now, zone.toKotlinTimeZone()) }
        freshness(s, since, r.value.reminderDays) ?: if (since == null) 100f else since / 30f
    }
    val due = sorted.count { r -> val s = summaries.getValue(r.id); (freshness(s, s.last?.let { Rhythms.daysSince(it, now, zone.toKotlinTimeZone()) }, r.value.reminderDays) ?: 0f) > 1f }

    LazyColumn(Modifier.fillMaxSize()) {
        item(key = "header") {
            TabHeader("Rytmy", when {
                active.isEmpty() -> "Kiedy ostatnio coś zrobiłeś?"
                due > 0 -> "$due ${Pl.plural(due.toLong(), "rzecz", "rzeczy", "rzeczy")} po zwykłym czasie"
                else -> "Wszystko w swoim rytmie"
            }) {
                RoundIcon(Icons.Rounded.Add, "Nowy rytm") { adding = true }
                RoundIcon(Icons.Rounded.Settings, "Ustawienia") { ui.open(Route.Settings) }
            }
            Spacer(Modifier.height(8.dp))
        }
        items(sorted.chunked(2), key = { row -> row.joinToString { it.id } }) { row ->
            Row(Modifier.animateItem().padding(horizontal = 16.dp, vertical = 5.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { r -> RhythmTile(r, summaries.getValue(r.id), now, zone, Modifier.weight(1f)) }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
        if (active.isEmpty()) item(key = "empty") { RhythmSuggestions { e, n -> ui.launch { ui.repo.saveRhythmNew(Rhythm(name = n, createdAt = System.currentTimeMillis(), emoji = e, hue = Hue.all.random().name)) } } }
        else item(key = "hint") {
            Text(
                "Dotknij, by zobaczyć historię. ✓ zapisuje „zrobione dziś”. Bez serii i bez presji: liczy się tylko, kiedy ostatnio.",
                style = MaterialTheme.typography.bodySmall, color = Ink.faint, modifier = Modifier.padding(horizontal = 22.dp, vertical = 14.dp).animateItem(),
            )
        }
        bottomClearance()
    }
    if (adding) RhythmEditSheet(null, onDismiss = { adding = false })
}

@Composable
private fun RhythmTile(r: Entry<Rhythm>, s: RhythmSummary, now: Long, zone: ZoneId, modifier: Modifier) {
    val ui = LocalUi.current
    val haptics = rememberHaptics()
    val hue = rhythmHue(r)
    val since = s.last?.let { Rhythms.daysSince(it, now, zone.toKotlinTimeZone()) }
    val f = freshness(s, since, r.value.reminderDays)
    var burst by remember { mutableIntStateOf(0) }
    fun log() {
        haptics.confirm(); burst++
        ui.launch {
            val at = System.currentTimeMillis()
            val id = ui.repo.log(r.id, at)
            ui.undoable("Zapisano: ${r.value.name}") { ui.repo.deleteEvent(Entry(id, 0, RhythmEvent(r.id, at))) }
        }
    }
    Column(
        modifier.clip(MaterialTheme.shapes.large)
            .background(Brush.linearGradient(listOf(hue.color.copy(alpha = 0.22f), Ink.surface1)))
            .pressable(onLongClick = ::log) { ui.open(Route.Rhythm(r.id)) }
            .padding(16.dp),
    ) {
        Row(verticalAlignment = Alignment.Top) {
            EmojiTile(r.value.emoji, hue, 42.dp)
            Spacer(Modifier.weight(1f))
            Box(contentAlignment = Alignment.Center) {
                Burst(burst, hue.color, Modifier.size(64.dp))
                Box(
                    Modifier.size(38.dp).clip(CircleShape).background(if (since == 0L) hue.color else Ink.surface3).pressable(onClick = ::log),
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Rounded.Check, "Zrobione dziś", Modifier.size(20.dp), tint = if (since == 0L) Ink.night else hue.color) }
            }
        }
        Spacer(Modifier.height(12.dp))
        Text(r.value.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        AnimatedContent(since, transitionSpec = { (slideInVertically { it / 2 } + fadeIn()) togetherWith fadeOut() }, label = "since") { d ->
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    when (d) { null -> "—"; 0L -> "dziś"; 1L -> "wczoraj"; else -> "$d" },
                    style = MaterialTheme.typography.displaySmall, color = hue.color,
                )
                if (d != null && d > 1) Text(" ${Pl.plural(d, "dzień", "dni", "dni")} temu", style = MaterialTheme.typography.bodyMedium, color = Ink.muted, modifier = Modifier.padding(bottom = 4.dp))
            }
        }
        Text(
            when {
                s.count == 0 -> "jeszcze nie zapisane"
                s.typicalDays != null -> Pl.typical(s.typicalDays!!)
                else -> "${s.count} ${Pl.plural(s.count.toLong(), "wpis", "wpisy", "wpisów")}, rytm wkrótce"
            },
            style = MaterialTheme.typography.bodySmall, color = Ink.muted, maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
        if (f != null) {
            Spacer(Modifier.height(10.dp))
            Box(Modifier.fillMaxWidth().height(5.dp).clip(CircleShape).background(Ink.surface3)) {
                Box(Modifier.fillMaxWidth(f.coerceIn(0.04f, 1f)).height(5.dp).clip(CircleShape).background(hue.color.copy(alpha = if (f > 1f) 1f else 0.7f)))
            }
            if (f > 1f) Text("pora?", style = MaterialTheme.typography.labelSmall, color = hue.color, modifier = Modifier.padding(top = 4.dp))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RhythmSuggestions(onAdd: (String, String) -> Unit) {
    val haptics = rememberHaptics()
    Column(Modifier.padding(horizontal = 22.dp, vertical = 12.dp)) {
        Box(Modifier.fillMaxWidth().clip(MaterialTheme.shapes.extraLarge).background(Ink.surface1).padding(22.dp)) {
            Column {
                Text("🔁", fontSize = 36.sp)
                Spacer(Modifier.height(10.dp))
                Text("Kiedy ostatnio…?", style = MaterialTheme.typography.headlineMedium)
                Spacer(Modifier.height(6.dp))
                Text(
                    "Rzeczy, które robisz co jakiś czas, ale nie według kalendarza. Zapisujesz, kiedy zrobione, a Tend sam pokaże, co ile to zwykle robisz. Bez serii, bez czerwonych liczników.",
                    style = MaterialTheme.typography.bodyMedium, color = Ink.muted,
                )
            }
        }
        SectionTitle("Na dobry początek")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Suggestions.forEach { (e, n) -> Pill(n, emoji = e) { haptics.confirm(); onAdd(e, n) } }
        }
    }
}

/** Create or edit a rhythm. Reminders stay off unless you choose a day count. */
@Composable
fun RhythmEditSheet(existing: Entry<Rhythm>?, onDismiss: () -> Unit) {
    val ui = LocalUi.current
    val haptics = rememberHaptics()
    var name by remember { mutableStateOf(existing?.value?.name.orEmpty()) }
    var emoji by remember { mutableStateOf(existing?.value?.emoji) }
    var hueName by remember { mutableStateOf(existing?.let { rhythmHue(it).name } ?: Hue.all.random().name) }
    var radar by remember { mutableStateOf(existing?.value?.reminderDays) }
    val hue = Hue.of(hueName)
    TendSheet(onDismiss) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            EmojiTile(emoji, hue, 64.dp)
            Spacer(Modifier.width(16.dp))
            Box(Modifier.weight(1f)) {
                if (name.isEmpty()) Text("Np. Pranie ręczników", style = MaterialTheme.typography.headlineMedium, color = Ink.faint)
                BasicTextField(
                    name, { name = it }, singleLine = true,
                    textStyle = MaterialTheme.typography.headlineMedium.copy(color = Ink.text), cursorBrush = SolidColor(hue.color),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
        SectionTitle("Kolor")
        HuePicker(hueName) { hueName = it }
        SectionTitle("Symbol")
        EmojiPicker(emoji, hue) { emoji = it }
        SectionTitle("Pokaż na „Dziś”, gdy minie")
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(listOf(null to "zwykły odstęp", 3 to "3 dni", 7 to "tydzień", 14 to "2 tygodnie", 30 to "miesiąc", 90 to "3 miesiące", 180 to "pół roku")) { (v, l) ->
                Pill(l, selected = radar == v, hue = hue) { haptics.tick(); radar = v }
            }
        }
        Text(
            "Bez powiadomień. Rytm pojawi się po prostu w sekcji „Na radarze”.",
            style = MaterialTheme.typography.bodySmall, color = Ink.faint, modifier = Modifier.padding(top = 6.dp),
        )
        Spacer(Modifier.height(20.dp))
        BigButton(if (existing == null) "Dodaj rytm" else "Zapisz", Modifier.fillMaxWidth(), enabled = name.isNotBlank(), color = hue.color, onColor = Tok.onAccent) {
            haptics.confirm()
            ui.launch {
                if (existing == null) ui.repo.saveRhythmNew(Rhythm(name = name.trim(), createdAt = System.currentTimeMillis(), emoji = emoji, hue = hueName, reminderDays = radar))
                else ui.repo.saveRhythm(existing.copy(value = existing.value.copy(name = name.trim(), emoji = emoji, hue = hueName, reminderDays = radar)))
            }
            onDismiss()
        }
    }
}
