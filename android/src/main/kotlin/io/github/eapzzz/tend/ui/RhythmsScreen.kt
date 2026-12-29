@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package io.github.eapzzz.tend.ui

import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.material3.toShape
import androidx.compose.animation.core.animateFloat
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
import androidx.compose.foundation.shape.RoundedCornerShape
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
                RoundButton("add", label = "Nowy rytm", size = 44.dp, bg = Tok.accentContainer, tint = Tok.onAccentContainer) { adding = true }
            }
            Spacer(Modifier.height(8.dp))
        }
        itemsIndexed(sorted, key = { _, r -> r.id }) { i, r ->
            RhythmTile(r, summaries.getValue(r.id), now, zone, segment(i, sorted.size), Modifier.animateItem().padding(horizontal = 16.dp).padding(bottom = 2.dp))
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
private fun RhythmTile(r: Entry<Rhythm>, s: RhythmSummary, now: Long, zone: ZoneId, shape: androidx.compose.ui.graphics.Shape, modifier: Modifier) {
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
    // A wavy ring fills as the usual interval passes; it is a gauge, never a warning.
    val gauge by androidx.compose.animation.core.animateFloatAsState(if (since == 0L) 1f else (f ?: 0f).coerceIn(0f, 1f), Motion.slowSpatial(), label = "gauge")
    Row(
        modifier.fillMaxWidth().clip(shape).background(Tok.card)
            .pressable(onLongClick = ::log) { ui.open(Route.Rhythm(r.id)) }
            .padding(start = 12.dp, top = 12.dp, bottom = 12.dp, end = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(54.dp), contentAlignment = Alignment.Center) {
            androidx.compose.material3.CircularWavyProgressIndicator(
                progress = { gauge }, modifier = Modifier.fillMaxSize(),
                color = hue.color, trackColor = Tones.container(hue.color),
            )
            Box(Modifier.size(40.dp).clip(CircleShape).background(if (since == 0L) hue.color else Tones.container(hue.color)), contentAlignment = Alignment.Center) {
                if (r.value.emoji != null) Text(r.value.emoji!!, fontSize = 19.sp)
                else Glyph("autorenew", size = 22.dp, tint = if (since == 0L) hue.color.onTone else Tones.onContainer(hue.color))
            }
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            val meta = listOfNotNull(
                when (since) { null -> "jeszcze nie zapisane"; 0L -> "dziś"; 1L -> "wczoraj"; else -> "$since ${Pl.plural(since, "dzień", "dni", "dni")} temu" },
                s.typicalDays?.let { Pl.typical(it) },
            )
            Text(meta.joinToString(", "), style = Ty.footnote, color = if (f != null && f > 1f) hue.color else Tok.text3, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(r.value.name, style = Ty.rowStrong, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Box(contentAlignment = Alignment.Center) {
            Burst(burst, hue.color, Modifier.size(56.dp))
            Box(Modifier.size(44.dp), contentAlignment = Alignment.Center) {
                CheckRing(hue.color, since == 0L, 25.dp) { if (it) log() }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RhythmSuggestions(onAdd: (String, String) -> Unit) {
    val haptics = rememberHaptics()
    Column(Modifier.padding(horizontal = 22.dp, vertical = 12.dp)) {
        Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(32.dp)).background(Tok.secondaryContainer).padding(22.dp)) {
            Column {
                Box(Modifier.size(64.dp), contentAlignment = Alignment.Center) {
                    val turn = androidx.compose.animation.core.rememberInfiniteTransition(label = "intro").animateFloat(0f, 360f, androidx.compose.animation.core.infiniteRepeatable(androidx.compose.animation.core.tween(24_000, easing = androidx.compose.animation.core.LinearEasing)), label = "turn")
                    Box(Modifier.fillMaxSize().graphicsLayer { rotationZ = if (reducedMotionFlag) 0f else turn.value }.clip(androidx.compose.material3.MaterialShapes.Cookie9Sided.toShape()).background(Tok.accent))
                    Glyph("autorenew", size = 32.dp, tint = Tok.onAccent)
                }
                Spacer(Modifier.height(14.dp))
                Text("Kiedy ostatnio…?", style = Ty.navTitle, color = Tok.onSecondaryContainer)
                Spacer(Modifier.height(6.dp))
                Text(
                    "Rzeczy, które robisz co jakiś czas, ale nie według kalendarza. Zapisujesz, kiedy zrobione, a Tend sam pokaże, co ile to zwykle robisz. Bez serii, bez czerwonych liczników.",
                    style = Ty.meta, color = Tok.onSecondaryContainer.copy(alpha = 0.8f),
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
            EmojiTile(emoji, hue, 64.dp, name = name)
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
            "Bez powiadomień. Rytm pojawi się po prostu w planie dnia.",
            style = MaterialTheme.typography.bodySmall, color = Ink.faint, modifier = Modifier.padding(top = 6.dp),
        )
        Spacer(Modifier.height(20.dp))
        BigButton(if (existing == null) "Dodaj rytm" else "Zapisz", Modifier.fillMaxWidth(), enabled = name.isNotBlank(), color = hue.color, onColor = hue.color.onTone) {
            haptics.confirm()
            ui.launch {
                if (existing == null) ui.repo.saveRhythmNew(Rhythm(name = name.trim(), createdAt = System.currentTimeMillis(), emoji = emoji, hue = hueName, reminderDays = radar))
                else ui.repo.saveRhythm(existing.copy(value = existing.value.copy(name = name.trim(), emoji = emoji, hue = hueName, reminderDays = radar)))
            }
            onDismiss()
        }
    }
}
