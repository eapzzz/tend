package io.github.eapzzz.tend.ui.cash

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.eapzzz.tend.ui.Pill
import io.github.eapzzz.tend.ui.CardRow
import io.github.eapzzz.tend.ui.FloatingSheet
import io.github.eapzzz.tend.ui.SoftField
import io.github.eapzzz.tend.ui.Tok
import io.github.eapzzz.tend.ui.Ty
import io.github.eapzzz.tend.ui.fold
import tend.core.cash.MallSpot
import tend.core.cash.RoomKind

/** Everything with a name on the plan, to walk to. */
@Composable
internal fun Shops(m: MallModel, onClose: () -> Unit, onPick: (Stop, Boolean) -> Unit) = FloatingSheet(onClose, scroll = false) {
    var start by remember { mutableStateOf(false) }
    var kind by remember { mutableStateOf<RoomKind?>(null) }
    var text by remember { mutableStateOf("") }
    val all = remember(m) {
        m.plan.floors.flatMap { f -> f.rooms.filter { it.kind != RoomKind.LIFT && (it.name.isNotEmpty() || it.kind == RoomKind.TOILET) }.map { r -> Stop(MallSpot(f.level, r.middle[0], r.middle[1], r), r.name.ifEmpty { "Toaleta" }) } }
            .sortedWith(compareBy(java.text.Collator.getInstance(java.util.Locale.forLanguageTag("pl"))) { it.name })
    }
    val kinds = remember(all) { categories.filterKeys { k -> all.any { it.spot.room?.kind == k } } }
    val found = remember(text, kind, all) {
        val q = fold(text.trim())
        all.filter { (kind == null || it.spot.room?.kind == kind) && q in fold(it.name) }
            .sortedBy { !fold(it.name).startsWith(q) }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Pill("Dokąd idę", selected = !start, glyph = "flag") { start = false }
        Pill("Stoję tutaj", selected = start, glyph = "location_on") { start = true }
    }
    Spacer(Modifier.height(12.dp))
    SoftField(text, { text = it }, "Nazwa miejsca")
    LazyRow(Modifier.padding(vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        item { Pill("Wszystko", selected = kind == null) { kind = null } }
        items(kinds.keys.toList()) { k ->
            Pill(kinds.getValue(k), selected = kind == k, glyph = kindGlyph(k)) { kind = if (kind == k) null else k }
        }
    }
    if (found.isEmpty()) Text("Na planie nie ma takiego miejsca.", style = Ty.meta, color = Tok.text2, modifier = Modifier.padding(8.dp))
    else LazyColumn(Modifier.weight(1f, fill = false), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        items(found) { s -> CardRow(kindGlyph(s.spot.room!!.kind), s.name, value = levelWords(s.spot.level), chevron = false, onClick = { onPick(s, start) }) }
    }
}

private val categories = mapOf(
    RoomKind.FOOD to "Jedzenie", RoomKind.TOILET to "Toalety", RoomKind.BANK to "Banki",
    RoomKind.SHOP to "Sklepy", RoomKind.CARE to "Zdrowie i uroda", RoomKind.OTHER to "Inne",
)
