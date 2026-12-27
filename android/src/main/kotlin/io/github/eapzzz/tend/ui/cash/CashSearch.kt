package io.github.eapzzz.tend.ui.cash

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
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.eapzzz.tend.ui.Glyph
import io.github.eapzzz.tend.ui.SectionLabel
import io.github.eapzzz.tend.ui.Tok
import io.github.eapzzz.tend.ui.Ty
import io.github.eapzzz.tend.ui.fold
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import tend.core.Pl
import tend.core.cash.CashMall
import tend.core.cash.CashPlace
import tend.core.cash.CashPoint
import tend.core.cash.metres
import tend.core.cash.sign

/** Streets, towns and places from the server; machines, favourites and recent ones from the phone, also offline. */
@Composable
internal fun CashSearch(state: CashState, onClose: () -> Unit, onMachine: (String) -> Unit, onMall: (CashMall) -> Unit, onAround: (CashPlace) -> Unit, onTowards: (CashPlace) -> Unit) {
    val cash = state.cash
    val malls by cash.malls.collectAsStateWithLifecycle()
    val points by cash.points.collectAsStateWithLifecycle()
    val marks by state.marks.collectAsStateWithLifecycle()
    val rules by cash.rules.collectAsStateWithLifecycle()
    val choice by cash.choice.collectAsStateWithLifecycle()
    val atms = choice.atms
    var query by remember { mutableStateOf("") }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    BackHandler(onBack = onClose)

    val q = fold(query.trim())
    val folded by produceState(emptyList<Pair<CashPoint, String>>(), points, atms) { value = withContext(Dispatchers.Default) { points.orEmpty().filter { atms || it.deposit }.map { it to fold("${rules.network(it)} ${it.place} ${it.address} ${it.city}") } } }
    val here = remember { state.origin.value?.let { it.lat to it.lon } ?: cash.area }
    val plans = remember(q, malls, here) {
        val words = q.split(' ').filter { it.isNotEmpty() }
        malls.filter { m -> words.all { it in fold(m.name) } }
            .sortedBy { metres(here.first, here.second, it.lat, it.lon) }
            .take(if (q.isEmpty()) 3 else 6)
    }
    val machines by produceState(emptyList<CashPoint>(), q, folded) {
        val words = q.split(' ').filter { it.isNotEmpty() }
        value = if (q.length < 2) emptyList() else withContext(Dispatchers.Default) {
            folded.filter { (_, text) -> words.all { it in text } }.map { it.first }.sortedBy { metres(here.first, here.second, it.lat, it.lon) }.take(6)
        }
    }
    fun away(p: CashPlace) = metres(here.first, here.second, p.lat, p.lon).toInt()
    var places by remember { mutableStateOf(emptyList<CashPlace>()) }
    var failed by remember { mutableStateOf(false) }
    // A new letter cancels the question asked for the previous one.
    LaunchedEffect(q) {
        failed = false
        if (q.length < 3) { places = emptyList(); return@LaunchedEffect }
        delay(300)
        try { places = cash.places(query.trim(), here.first, here.second).sortedBy { if (away(it) < 25_000) 0 else 1 } } catch (e: CancellationException) { throw e } catch (_: Exception) { places = emptyList(); failed = true }
    }

    Column(Modifier.fillMaxSize().background(Tok.bgTop).clickable(interactionSource = null, indication = null) {}.statusBarsPadding().imePadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Row(Modifier.weight(1f).height(52.dp).clip(CircleShape).background(Tok.control).padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(40.dp).clip(CircleShape).clickable(onClick = onClose), contentAlignment = Alignment.Center) { Glyph("arrow_back", size = 24.dp, tint = Tok.text, contentDescription = "Zamknij szukanie") }
                BasicTextField(
                    query, { query = it }, singleLine = true, textStyle = Ty.row.copy(color = Tok.text), cursorBrush = SolidColor(Tok.accent),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search), modifier = Modifier.weight(1f).padding(start = 6.dp).focusRequester(focus),
                    decorationBox = { inner -> Box { if (query.isEmpty()) Text("Ulica, miasto, sklep…", style = Ty.row, color = Tok.text3); inner() } },
                )
                if (query.isNotEmpty()) Box(Modifier.size(40.dp).clip(CircleShape).clickable { query = "" }, contentAlignment = Alignment.Center) { Glyph("close", size = 20.dp, tint = Tok.text2, contentDescription = "Wyczyść") }
            }
        }
        LazyColumn(contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = 40.dp)) {
            if (plans.isNotEmpty()) {
                item { SectionLabel("Plany galerii") }
                items(plans, { "mall:" + it.id }) { m ->
                    val count = Pl.plural(m.floors.toLong(), "poziom", "poziomy", "poziomów")
                    val distance = distanceWords(metres(here.first, here.second, m.lat, m.lon).toInt())
                    Found("view_in_ar", m.name, "${m.floors} $count · $distance") { onMall(m) }
                }
            }
            if (q.isEmpty()) {
                val byId = points.orEmpty().associateBy { it.id }
                val stars = marks.values.filter { it.favourite }.mapNotNull { byId[it.id] }
                val recent = marks.values.filter { it.seenAt != null && !it.favourite }.sortedByDescending { it.seenAt }.mapNotNull { byId[it.id] }.take(8)
                if (stars.isNotEmpty()) { item { SectionLabel("Ulubione") }; items(stars, { "s" + it.id }) { p -> Found("star", rules.title(p), rules.under(p), p.sign) { onMachine(p.id) } } }
                if (recent.isNotEmpty()) { item { SectionLabel("Ostatnio oglądane") }; items(recent, { "r" + it.id }) { p -> Found("history", rules.title(p), rules.under(p), p.sign) { onMachine(p.id) } } }
                if (stars.isEmpty() && recent.isEmpty()) item { Text("Wpisz, gdzie szukać. Ulubione i ostatnio oglądane wpłatomaty też tu będą.", style = Ty.meta, color = Tok.text2, modifier = Modifier.padding(12.dp)) }
            } else {
                items(places) { p -> Found("location_on", p.name, listOf(p.detail, distanceWords(away(p))).filter { it.isNotBlank() }.joinToString(" · "), side = "alt_route" to { onTowards(p) }) { onAround(p) } }
                if (places.isNotEmpty()) item { Row(Modifier.padding(start = 12.dp, top = 6.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) { Glyph("alt_route", size = 18.dp, tint = Tok.text3); Spacer(Modifier.width(8.dp)); Text("znajdzie wpłatomat po drodze do tego miejsca", style = Ty.footnote, color = Tok.text3) } }
                if (failed) item { Text("Szukanie ulic potrzebuje internetu. Wpłatomaty z listy znajdziesz też bez niego.", style = Ty.meta, color = Tok.text2, modifier = Modifier.padding(12.dp)) }
                if (machines.isNotEmpty()) { item { SectionLabel(if (atms) "Wpłatomaty i bankomaty" else "Wpłatomaty") }; items(machines, { it.id }) { p -> Found("payments", rules.title(p), rules.under(p), p.sign) { onMachine(p.id) } } }
            }
        }
    }
}

@Composable
private fun Found(glyph: String, title: String, sub: String, sign: String? = null, side: Pair<String, () -> Unit>? = null, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clip(CircleShape).clickable(onClick = onClick).heightIn(min = 60.dp).padding(start = 12.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        if (sign != null) BrandTile(sign, 32.dp) else Glyph(glyph, Modifier.padding(horizontal = 4.dp), size = 24.dp, tint = Tok.accent)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = Ty.rowStrong, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (sub.isNotBlank()) Text(sub, style = Ty.footnote, color = Tok.text2, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (side != null) Box(Modifier.size(48.dp).clip(CircleShape).clickable(onClick = side.second), contentAlignment = Alignment.Center) { Glyph(side.first, size = 24.dp, tint = Tok.text2, contentDescription = "Po drodze do: $title") }
    }
}
