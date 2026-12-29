package io.github.eapzzz.tend.ui.cash

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.eapzzz.tend.cash.Mark
import io.github.eapzzz.tend.ui.CardGroup
import io.github.eapzzz.tend.ui.CardRow
import io.github.eapzzz.tend.ui.Dates
import io.github.eapzzz.tend.ui.LocalUi
import io.github.eapzzz.tend.ui.SectionLabel
import io.github.eapzzz.tend.ui.SoftField
import io.github.eapzzz.tend.ui.Tok
import io.github.eapzzz.tend.ui.Ty
import io.github.eapzzz.tend.ui.segment
import tend.core.Pl
import tend.core.cash.BRANCHES
import tend.core.cash.CashRules
import tend.core.cash.CashSource
import tend.core.cash.Offer
import tend.core.cash.Op
import tend.core.cash.Way
import tend.core.cash.accept
import tend.core.cash.fee
import tend.core.cash.sign

/** Everything known about one machine, and nothing that is only assumed. */
@Composable
internal fun Details(
    state: CashState, o: Offer, answer: Answer, rules: CashRules, sources: List<CashSource>, mark: Mark?, amount: Long?, placed: Boolean,
    peek: () -> Float, onGo: () -> Unit, onPick: (String) -> Unit, onAmount: () -> Unit, onBroken: () -> Unit, onPlan: () -> Unit, onPlace: () -> Unit,
    /** The mall around it, when there is a plan of one. */
    room: CashState.Room?, onInside: () -> Unit, /** Null: no street leads there yet. */ onFly: (() -> Unit)?,
) {
    val ui = LocalUi.current
    val context = LocalContext.current
    val cash = state.cash
    val p = o.point
    val bank = state.bank()
    val choice by cash.choice.collectAsStateWithLifecycle()
    val account = choice.now.account
    LaunchedEffect(p.id) { cash.seen(p) }
    // Lowered, the sheet has room for the first card only.
    val list = rememberLazyListState()
    LaunchedEffect(list) { snapshotFlow { peek() > 0.9f }.collect { if (it) list.scrollToItem(0) } }
    LazyColumn(
        Modifier.imePadding(), list,
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + 32.dp),
    ) {
        item("hero") {
            Hero(
                o, rules, answer.now.takeIf { it > 0 } ?: nowMinutes(), amount, answer.extra[o.spot.id], title = null, reason = null,
                fromHere = placed && answer.origin?.name == null, placed = placed, peek = peek, onOpen = null, onGo = onGo,
                actions = {
                    HeroAction("star", if (mark?.favourite == true) "Usuń z ulubionych" else "Zapisz w ulubionych", Look.of(o.fee), on = mark?.favourite == true) { cash.favourite(p, mark?.favourite != true) }
                    HeroAction("event_available", "Dodaj do planu", Look.of(o.fee), onClick = onPlan)
                },
            )
        }
        if (room != null) item("inside") { InsideCard(room, Look.of(o.fee).color, Modifier.animateItem().padding(top = 12.dp), onInside) }
        if (onFly != null) item("fly") { CardGroup(Modifier.animateItem().padding(top = 12.dp)) { CardRow("view_in_ar", "Obejrzyj drogę", sub = if (room?.tour != null) "Przelot ulicami do wejścia i dalej, do samej maszyny" else "Przelot ulicami do samej maszyny", onClick = onFly) } }
        item("broken") {
            Spacer(Modifier.height(12.dp))
            CardGroup {
                if (o.avoided) CardRow("refresh", "Znów działa", sub = "Przywróć do propozycji", chevron = false, onClick = { cash.mark(p.id) { it.copy(brokenUntil = null) } })
                else CardRow("report", "Nie działa, pokaż następny", sub = "Ten zniknie z propozycji na dobę, tylko u ciebie", glyphTint = Look.PAID.color, onClick = onBroken)
            }
        }
        val others = state.beside(p)
        if (others.isNotEmpty()) item("others") {
            SectionLabel("Tuż obok")
            CardGroup {
                others.forEach { (q, m) -> val op = state.op(q); val fee = bank?.fee(q, account, op); CardRow(null, rules.network(q), lead = { BrandMark(q.sign, Look.of(fee), op, 40.dp) }, sub = listOfNotNull((if (op == Op.WITHDRAW) "Wypłata, " else "") + feeWords(fee, amount).lowercase(), whereInside(q), if (m < 10) null else "${distanceWords(m)} stąd").joinToString(" · ").replaceFirstChar(Char::uppercase), onClick = { onPick(q.id) }) }
            }
        }
        item("fee") {
            SectionLabel("Prowizja")
            CardGroup {
                val name = bank?.accounts?.firstOrNull { it.id == account }?.name ?: bank?.name.orEmpty()
                val accept = bank?.accept(p)
                for (op in Op.entries) bank?.accept(p, op)?.let { a ->
                    val fee = bank.fee(p, account, op)
                    CardRow(Look.of(fee).glyph, feeRule(fee), sub = listOfNotNull(if (op == Op.DEPOSIT) "Wpłata" else "Wypłata", name, a.note).joinToString(" · "), glyphTint = Look.of(fee).color, chevron = false)
                }
                if (accept?.sure == false) CardRow("help", "Wpłaty bank nie potwierdza", sub = "Lista wymienia tę maszynę, ale żaden dokument nie mówi, że przyjmie wpłatę na to konto.", glyphTint = Look.PAID.color, chevron = false)
                if (p.deposit && bank != null && accept == null) CardRow("close", "Tu nie wpłacisz", sub = "${bank.name} nie przyjmuje wpłat w tej maszynie.", glyphTint = Tok.text3, chevron = false)
                val charge = o.charge
                CardRow("calculate", if (amount == null) "Policz dla swojej kwoty" else "Przy ${Pl.money(amount)}", value = if (amount != null && charge != null) (if (charge == 0L) "0 zł" else Pl.money(charge)) else null, onClick = onAmount)
            }
        }
        item("hours") {
            SectionLabel("Kiedy")
            CardGroup {
                val week = p.hours?.let(::weekWords).orEmpty()
                if (week.isEmpty()) CardRow("schedule", if (p.siteHours) "W godzinach otwarcia budynku" else "Godziny nieznane", sub = "Żadne źródło nie podaje dokładnych godzin.", chevron = false)
                week.forEachIndexed { i, (days, hours) -> CardRow(if (i == 0) "schedule" else null, days, value = hours, chevron = false) }
                if (week.isNotEmpty()) CardRow(null, when (p.hoursFrom) { "osm" -> "Godziny budynku z OpenStreetMap"; "operator" -> "Godziny od operatora"; else -> "Godziny z listy mBanku" }, titleColor = Tok.text2, chevron = false,
                    sub = if (p.hoursFrom == "osm") "Dopasowane po nazwie i miejscu, mogą być nieaktualne." else null)
            }
        }
        item("machine") {
            SectionLabel(p.kind)
            CardGroup {
                CardRow(null, rules.network(p), sub = "Operator", lead = { BrandTile(p.sign, 26.dp) }, chevron = false)
                CardRow("content_copy", p.where().ifBlank { "Adres nieznany" }, sub = whereInside(p)?.let { "W środku: $it" } ?: "Dotknij, aby skopiować adres", chevron = false, onClick = {
                    context.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("Adres", listOf(p.place, p.where()).filter { it.isNotBlank() }.joinToString(", ")))
                })
                if (mark?.lat != null) CardRow("push_pin", "Miejsce ustawione przez ciebie", sub = "Dotknij, aby wrócić do miejsca z listy", chevron = false, onClick = { cash.place(o.together, null) })
                CardRow("map", "Zobacz w Google Maps", sub = "Szuka po nazwie i adresie, więc możesz porównać miejsce", onClick = { context.lookUp(p, rules.network(p)) })
                CardRow("location_on", "Popraw miejsce na mapie", sub = "Gdy stoi gdzie indziej, niż pokazuję", onClick = onPlace)
                if (p.byAddress) CardRow("alt_route", "Pokazuję miejsce z adresu", sub = "Lista rysuje tę maszynę gdzie indziej niż pod jej własnym adresem. Położenie jest z rejestru adresów.", chevron = false)
                p.apart?.let { CardRow("alt_route", "Miejsce niepewne", sub = "Punkt na mapie i adres dzieli ${distanceWords(it)}. Sprawdź adres, zanim ruszysz.", chevron = false) }
                if (p.phone) CardRow("contactless", "Karta albo telefon", sub = "Przyjmuje też kartę w telefonie lub zegarku", chevron = false)
                else CardRow("credit_card", "Weź kartę", sub = "Nikt nie podaje, że przyjmuje kartę z telefonu. Włożysz ją i wpiszesz PIN.", chevron = false)
                if (p.blik && !p.deposit) CardRow("dialpad", "Wypłata BLIKIEM", sub = "Według listy operatora", chevron = false)
                else if (p.blik) if (bank?.accept(p)?.blik == false) CardRow("dialpad", "BLIKIEM nie wpłacisz", sub = "${bank.name} nie jest na liście banków, dla których ten operator to obsługuje.", glyphTint = Look.PAID.color, chevron = false)
                else CardRow("dialpad", "Wpłata BLIKIEM", sub = "Według listy operatora; swój bank sprawdź w jego aplikacji", chevron = false)
                CardRow("share", "Udostępnij", onClick = { context.share(p, rules.network(p)) })
            }
        }
        item("note") {
            SectionLabel("Twoja notatka")
            var note by remember(p.id) { mutableStateOf(mark?.note.orEmpty()) }
            SoftField(note, { note = it; cash.mark(p.id) { m -> m.copy(note = it) } }, "Np. wejście od parkingu", singleLine = false)
        }
        item("source") {
            SectionLabel("Skąd to wiadomo")
            Column(Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                p.sources.mapNotNull { id -> sources.firstOrNull { it.id == id } }.forEach { s ->
                    Row(verticalAlignment = Alignment.Top) { Text(s.name + sourceDate(s), style = Ty.footnote, color = Tok.text2) }
                }
                Text("Nikt nie publikuje, czy maszyna w tej chwili działa. Numer: ${p.id.substringAfter(':')}", style = Ty.footnote, color = Tok.text3)
            }
        }
    }
}

/** The machines a corrected place is about: all of a bank's branch, otherwise only this one. */
internal val Offer.together get() = if (BRANCHES[point.network] != null) spot.points else listOf(point)

internal fun sourceDate(s: CashSource): String {
    val dated = Dates.parse(s.asOf)?.let { ", stan na ${Dates.short(it)}" }
    val fetched = s.fetchedAt?.let { ", pobrane ${Dates.relativeTime(it)}" }
    return dated ?: fetched ?: ""
}
