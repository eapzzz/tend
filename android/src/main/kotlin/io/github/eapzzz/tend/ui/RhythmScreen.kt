package io.github.eapzzz.tend.ui

import kotlinx.datetime.toKotlinTimeZone
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EventAvailable
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import tend.core.Pl
import tend.core.RhythmEvent
import tend.core.Rhythms

@Composable
fun RhythmScreen(id: String) {
    val ui = LocalUi.current
    val haptics = rememberHaptics()
    val rhythms by ui.repo.rhythms.collectAsStateWithLifecycle()
    val allEvents by ui.repo.events.collectAsStateWithLifecycle()
    val r = rhythms.firstOrNull { it.id == id } ?: return Gone(Route.Rhythm(id))
    val events = allEvents.filter { it.value.rhythmId == id }.sortedByDescending { it.value.at }
    val zone = ZoneId.systemDefault()
    val s = remember(events) { Rhythms.summarize(events.map { it.value.at }) }
    val hue = rhythmHue(r)
    val now = System.currentTimeMillis()
    val since = s.last?.let { Rhythms.daysSince(it, now, zone.toKotlinTimeZone()) }
    val days = events.map { Instant.ofEpochMilli(it.value.at).atZone(zone).toLocalDate() }
    val gaps = days.sorted().zipWithNext { a, b -> java.time.temporal.ChronoUnit.DAYS.between(a, b).toInt() }
    var editing by remember { mutableStateOf(false) }
    var picking by remember { mutableStateOf(false) }
    var burst by remember { mutableIntStateOf(0) }

    fun log(date: LocalDate, label: String) {
        haptics.confirm(); burst++
        val at = if (date == LocalDate.now()) System.currentTimeMillis() else date.atTime(12, 0).atZone(zone).toInstant().toEpochMilli()
        ui.launch {
            val eid = ui.repo.log(id, at)
            ui.undoable("$label: ${r.value.name}") { ui.repo.deleteEvent(io.github.eapzzz.tend.data.Entry(eid, 0, RhythmEvent(id, at))) }
        }
    }

    Box(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxWidth().height(360.dp).background(Brush.verticalGradient(listOf(hue.color.copy(alpha = 0.30f), Ink.night))))
        LazyColumn(Modifier.fillMaxSize()) {
            item(key = "head") {
                DetailHeader { RoundIcon(Icons.Rounded.Edit, "Edytuj", bg = Ink.surface2.copy(alpha = 0.7f)) { editing = true } }
                Column(Modifier.padding(horizontal = 22.dp)) {
                    EmojiTile(r.value.emoji, hue, 72.dp, name = r.value.name)
                    Spacer(Modifier.height(14.dp))
                    Text(r.value.name, style = MaterialTheme.typography.headlineLarge)
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(when (since) { null -> "jeszcze nie"; 0L -> "dziś"; 1L -> "wczoraj"; else -> "$since" }, style = MaterialTheme.typography.displayLarge, color = hue.color)
                        if (since != null && since > 1) Text(" ${Pl.plural(since, "dzień", "dni", "dni")} temu", style = MaterialTheme.typography.titleMedium, color = Ink.muted, modifier = Modifier.padding(bottom = 8.dp))
                    }
                    Spacer(Modifier.height(16.dp))
                    Box(contentAlignment = Alignment.Center) {
                        Burst(burst, hue.color, Modifier.fillMaxWidth().height(80.dp))
                        BigButton("Zrobione dziś", Modifier.fillMaxWidth(), color = hue.color, onColor = hue.color.onTone) { log(LocalDate.now(), "Zapisano") }
                    }
                    Spacer(Modifier.height(8.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Pill("Wczoraj") { log(LocalDate.now().minusDays(1), "Wczoraj") }
                        Pill("Inny dzień") { picking = true }
                        Pill("Na dziś", icon = Icons.Rounded.EventAvailable) {
                            ui.launch { ui.repo.planRhythm(r, LocalDate.now()) }
                            ui.toast("Dodano do planu na dziś. Odhaczenie zapisze rytm.")
                        }
                    }
                }
            }
            item(key = "stats") {
                Row(Modifier.padding(horizontal = 16.dp, vertical = 18.dp).height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Stat("Razem", "${s.count}", Pl.plural(s.count.toLong(), "raz", "razy", "razy"), hue, Modifier.weight(1f))
                    Stat("Zwykle", s.typicalDays?.let { if (it.first == it.last) "${it.first}" else "${it.first}–${it.last}" } ?: "—", if (s.typicalDays?.last == 1) "dzień przerwy" else "dni przerwy", hue, Modifier.weight(1f))
                    Stat("Najdłużej", gaps.maxOrNull()?.toString() ?: "—", if (gaps.maxOrNull() == 1) "dzień przerwy" else "dni przerwy", hue, Modifier.weight(1f))
                }
            }
            item(key = "heat") {
                Column(Modifier.padding(horizontal = 18.dp)) {
                    SectionTitle("Ostatnie pół roku")
                    Heatmap(days.groupingBy { it }.eachCount(), hue)
                }
            }
            if (gaps.size >= 2) item(key = "gaps") {
                Column(Modifier.padding(horizontal = 18.dp)) {
                    SectionTitle("Przerwy między razami") { Text("ostatnie ${minOf(gaps.size, 14)}", style = MaterialTheme.typography.labelMedium, color = Ink.faint) }
                    GapBars(gaps.takeLast(14), s.typicalDays, hue)
                }
            }
            item(key = "hist-title") { SectionTitle("Historia", Modifier.padding(horizontal = 22.dp)) }
            items(events, key = { it.id }) { e ->
                val d = Instant.ofEpochMilli(e.value.at).atZone(zone).toLocalDate()
                Row(Modifier.animateItem().fillMaxWidth().padding(start = 22.dp, end = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(8.dp).clip(androidx.compose.foundation.shape.CircleShape).background(hue.color))
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f).padding(vertical = 10.dp)) {
                        Text(Dates.short(d).replaceFirstChar { it.uppercase() } + if (d.year == LocalDate.now().year) ", ${Dates.weekday(d)}" else "", style = MaterialTheme.typography.bodyLarge)
                        if (e.value.sourceTaskId != null) Text("z zadania", style = MaterialTheme.typography.bodySmall, color = Ink.muted)
                    }
                    IconButton(onClick = {
                        ui.launch { ui.repo.deleteEvent(e) }
                        ui.undoable("Usunięto wpis") { ui.repo.restoreEvent(e) }
                    }) { Icon(Icons.Rounded.Close, "Usuń wpis", tint = Ink.faint) }
                }
            }
            if (events.isEmpty()) item(key = "nohist") { Text("Zapisz pierwszy raz, a tu pojawi się historia.", style = MaterialTheme.typography.bodyMedium, color = Ink.muted, modifier = Modifier.padding(horizontal = 22.dp)) }
            item(key = "actions") {
                Row(Modifier.padding(horizontal = 22.dp, vertical = 24.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Pill(if (r.value.archived) "Przywróć" else "Archiwizuj", icon = Icons.Rounded.Archive) {
                        ui.launch { ui.repo.saveRhythm(r.copy(value = r.value.copy(archived = !r.value.archived))) }
                        if (!r.value.archived) ui.back()
                    }
                    Pill("Usuń", icon = Icons.Rounded.DeleteOutline, hue = Hue.of("coral")) {
                        ui.launch { ui.repo.deleteRhythm(r) }
                        ui.undoable("Usunięto: ${r.value.name}") { ui.repo.saveRhythm(r) }
                        ui.back()
                    }
                }
            }
            item(key = "space") { Spacer(Modifier.height(48.dp)) }
        }
    }
    if (editing) RhythmEditSheet(r, onDismiss = { editing = false })
    if (picking) PastDaySheet("Kiedy to było?", days.groupingBy { it }.eachCount(), hue.color, onDismiss = { picking = false }) { d ->
        log(d, Dates.short(d).replaceFirstChar { c -> c.uppercase() })
    }
}

@Composable
fun Stat(label: String, value: String, unit: String, hue: Hue, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxHeight().clip(MaterialTheme.shapes.large).background(Ink.surface1).padding(14.dp)) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = Ink.muted)
        Text(value, style = MaterialTheme.typography.displaySmall, color = hue.color, maxLines = 1, autoSize = TextAutoSize.StepBased(16.sp, MaterialTheme.typography.displaySmall.fontSize))
        Text(unit, style = MaterialTheme.typography.bodySmall, color = Ink.faint)
    }
}

/** 26 weeks × 7 days; deeper colour on days with entries, today outlined. */
@Composable
fun Heatmap(counts: Map<LocalDate, Int>, hue: Hue, weeks: Int = 26) {
    val today = LocalDate.now()
    val start = today.minusDays((today.dayOfWeek.value - 1).toLong()).minusWeeks((weeks - 1).toLong())
    Column {
        Row(Modifier.fillMaxWidth()) {
            var lastMonth = -1
            for (w in 0 until weeks) {
                val d = start.plusWeeks(w.toLong())
                Box(Modifier.weight(1f)) {
                    if (d.monthValue != lastMonth && d.dayOfMonth <= 7) {
                        Text(Dates.monthShort(d.monthValue), style = MaterialTheme.typography.labelSmall, color = Ink.faint, maxLines = 1, softWrap = false, modifier = Modifier.wrapContentWidth(Alignment.Start, unbounded = true))
                    }
                }
                if (d.dayOfMonth <= 7) lastMonth = d.monthValue
            }
        }
        Spacer(Modifier.height(4.dp))
        Canvas(Modifier.fillMaxWidth().aspectRatio(weeks / 7f)) {
            val cell = size.width / weeks
            val gap = cell * 0.18f
            for (w in 0 until weeks) for (dow in 0 until 7) {
                val d = start.plusWeeks(w.toLong()).plusDays(dow.toLong())
                if (d.isAfter(today)) continue
                val n = counts[d] ?: 0
                val color = if (n > 0) hue.color.copy(alpha = if (n > 1) 1f else 0.8f) else Ink.surface2
                val tl = Offset(w * cell + gap / 2, dow * cell + gap / 2)
                val sz = Size(cell - gap, cell - gap)
                drawRoundRect(color, tl, sz, CornerRadius(cell * 0.28f))
                if (d == today) drawRoundRect(Ink.marigold, tl, sz, CornerRadius(cell * 0.28f), style = Stroke(cell * 0.1f))
            }
        }
    }
}

/** Bars for the days between entries, with the usual range as a soft band. */
@Composable
private fun GapBars(gaps: List<Int>, typical: IntRange?, hue: Hue) {
    val max = (gaps.maxOrNull() ?: 1).coerceAtLeast(typical?.last ?: 1).toFloat()
    Box(Modifier.fillMaxWidth().clip(MaterialTheme.shapes.large).background(Ink.surface1).padding(16.dp)) {
        Column {
            Canvas(Modifier.fillMaxWidth().height(110.dp)) {
                if (typical != null) {
                    val top = size.height * (1 - typical.last / max)
                    val bottom = size.height * (1 - typical.first / max)
                    drawRect(hue.color.copy(alpha = 0.12f), Offset(0f, top), Size(size.width, (bottom - top).coerceAtLeast(2f)))
                }
                val slot = size.width / gaps.size
                val wide = minOf(slot * 0.6f, 32.dp.toPx())
                gaps.forEachIndexed { i, g ->
                    val h = size.height * (g / max).coerceAtLeast(0.03f)
                    drawRoundRect(hue.color.copy(alpha = if (i == gaps.lastIndex) 1f else 0.6f), Offset(i * slot + (slot - wide) / 2, size.height - h), Size(wide, h), CornerRadius(wide / 2))
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(
                listOfNotNull("najkrócej ${Pl.days(gaps.min().toLong())}", "najdłużej ${Pl.days(gaps.max().toLong())}", typical?.let { "pas = zwykle" }).joinToString(", "),
                style = MaterialTheme.typography.bodySmall, color = Ink.muted,
            )
        }
    }
}
