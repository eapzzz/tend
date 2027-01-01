@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package io.github.eapzzz.tend.ui.cash

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.eapzzz.tend.cash.Own
import io.github.eapzzz.tend.ui.Choice
import io.github.eapzzz.tend.ui.Dates
import io.github.eapzzz.tend.ui.FloatingSheet
import io.github.eapzzz.tend.ui.Glyph
import io.github.eapzzz.tend.ui.Group
import io.github.eapzzz.tend.ui.GroupDivider
import io.github.eapzzz.tend.ui.GroupRow
import io.github.eapzzz.tend.ui.GroupSwitch
import io.github.eapzzz.tend.ui.LocalOnSheet
import io.github.eapzzz.tend.ui.LocalSheetClose
import io.github.eapzzz.tend.ui.LocalUi
import io.github.eapzzz.tend.ui.PrimaryButton
import io.github.eapzzz.tend.ui.SectionLabel
import io.github.eapzzz.tend.ui.SheetTitle
import io.github.eapzzz.tend.ui.SoftField
import io.github.eapzzz.tend.ui.Tok
import io.github.eapzzz.tend.ui.Ty
import tend.core.Pl
import tend.core.cash.Op
import tend.core.parsePriceMinor

/** Banks, account types, what to show, and an honest look at the data. */
@Composable
internal fun CashSettings(state: CashState, onDismiss: () -> Unit) {
    val ui = LocalUi.current
    val context = LocalContext.current
    val cash = state.cash
    val rules by cash.rules.collectAsStateWithLifecycle()
    val choice by cash.choice.collectAsStateWithLifecycle()
    val sources by cash.sources.collectAsStateWithLifecycle()
    val status by cash.status.collectAsStateWithLifecycle()
    val marks by state.marks.collectAsStateWithLifecycle()
    val server by ui.app.settings.server.collectAsStateWithLifecycle()
    FloatingSheet(onDismiss) {
        CompositionLocalProvider(LocalOnSheet provides true) {
            SheetTitle("Twoje wpłaty", onDismiss)
            SectionLabel("Bank", Modifier.padding(top = 0.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                rules.banks.forEach { b ->
                    val on = choice.mine.any { it.bank == b.id }
                    Choice(b.name, on, lead = { BrandTile(b.id, 22.dp) }) {
                        cash.choose { c ->
                            if (!on) c.copy(mine = c.mine + Own(b.id, b.accounts.firstOrNull()?.id.orEmpty()), active = c.mine.size)
                            else if (c.mine.size > 1) c.copy(mine = c.mine.filter { it.bank != b.id }, active = 0) else c
                        }
                    }
                }
            }
            Text(if (choice.mine.size > 1) "Przełączysz je jednym dotknięciem nad listą." else "Możesz zaznaczyć kilka.", style = Ty.footnote, color = Tok.text3, modifier = Modifier.padding(start = 8.dp, top = 10.dp))
            choice.mine.forEach { own ->
                val bank = rules.banks.firstOrNull { it.id == own.bank } ?: return@forEach
                if (bank.accounts.isEmpty()) {
                    SectionLabel("Konto: ${bank.name}")
                    Text(bank.note ?: "Tend zna sieci, w których działa ${bank.name}, ale nie jego opłaty.", style = Ty.footnote, color = Tok.text2, modifier = Modifier.padding(horizontal = 8.dp))
                    return@forEach
                }
                SectionLabel("Konto: ${bank.name}")
                Group {
                    bank.accounts.forEachIndexed { i, a ->
                        if (i > 0) GroupDivider()
                        GroupRow(a.name, chevron = false, trailing = { if (a.id == own.account) Glyph("check_circle", size = 24.dp, tint = Tok.accent) }) { cash.choose { c -> c.copy(mine = c.mine.map { if (it.bank == own.bank) it.copy(account = a.id) else it }) } }
                    }
                }
                val from = Dates.parse(bank.validFrom)?.let { "Opłaty z taryfy obowiązującej od ${Dates.short(it)}." } ?: ""
                Text((if (bank.outdated) "Bank wydał nowszą taryfę. Opłaty mogły się zmienić. " else "") + from, style = Ty.footnote, color = if (bank.outdated) Look.PAID.color else Tok.text3, modifier = Modifier.padding(start = 8.dp, top = 10.dp))
                bank.tariff?.let { url -> Spacer(Modifier.height(8.dp)); Group { GroupRow("Taryfa banku", glyph = "open_in_new", chevron = false) { context.browse(url) } } }
            }
            SectionLabel("Co pokazywać")
            Group {
                GroupSwitch("Niepotwierdzone wpłatomaty", choice.unsure, sub = "Są na listach, ale bank nie mówi, czy przyjmą wpłatę", glyph = "help") { on -> cash.choose { it.copy(unsure = on) } }
                val hidden = marks.values.filter { (it.brokenUntil ?: 0) > System.currentTimeMillis() }
                if (hidden.isNotEmpty()) { GroupDivider(); GroupRow("Przywróć ukryte", glyph = "refresh", value = "${hidden.size}", chevron = false) { hidden.forEach { m -> cash.mark(m.id) { it.copy(brokenUntil = null) } } } }
            }
            SectionLabel("Znaki na mapie")
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                @Composable fun sample(sign: String, look: Look, op: Op, words: String) = Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    BrandMark(sign, look, op, 46.dp)
                    Text(words, style = Ty.footnote, color = Tok.text2, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 6.dp))
                }
                sample("mbank", Look.FREE, Op.DEPOSIT, "Bez prowizji")
                sample("euronet", Look.PAID, Op.DEPOSIT, "Z prowizją")
                sample("ing", Look.UNKNOWN, Op.DEPOSIT, "Stawka nieznana")
                sample("pko", Look.FREE, Op.WITHDRAW, "Sam bankomat")
            }
            SectionLabel("Dane")
            Group {
                sources.forEachIndexed { i, s ->
                    if (i > 0) GroupDivider()
                    val trouble = when (s.status) { "stale" -> " Ostatnie pobranie się nie udało, pokazuję poprzednie."; "none" -> " Jeszcze nie pobrane."; else -> "" }
                    GroupRow(s.name, sub = "${String.format(java.util.Locale.forLanguageTag("pl"), "%,d", s.count)} ${Pl.plural(s.count.toLong(), "miejsce", "miejsca", "miejsc")}${sourceDate(s)}.$trouble", chevron = false) { context.browse(s.url) }
                }
                GroupDivider()
                GroupRow(
                    if (status.running) "Odświeżam…" else "Odśwież teraz", glyph = "sync", chevron = false,
                    sub = status.error ?: status.at?.let { "Telefon sprawdzał ${Dates.relativeTime(it)}. Robi to sam raz dziennie." },
                ) { if (!status.running) ui.launch { ui.toast(if (cash.sync(ask = true)) "Lista jest aktualna" else cash.status.value.error ?: "Nie udało się odświeżyć") } }
            }
            Text(
                "Pozycja zostaje w telefonie. " + (
                    if (server != null) "Twój serwer dostaje tylko numer kwadratu mapy (ok. 4 km), z którego wysyła ulice. Nazwy wpisane w szukaniu przekazuje wyszukiwarce Photon."
                    else "Listy Tend pobiera wprost ze stron banków. Ulice, sklepy i galerie bierze z OpenStreetMap, więc ten serwis wie, o jaką okolicę pytasz (ulice ok. 4 km, sklepy ok. 50 km). Adresy wpłatomatów w pobliżu sprawdza w państwowym rejestrze adresów. Nazwy wpisane w szukaniu dostaje wyszukiwarka Photon."
                ) + " Obraz mapy pochodzi z openfreemap.org, więc ten serwis widzi, które okolice oglądasz. Ulubione, notatki, poprawione miejsca i kwoty nie opuszczają telefonu.",
                style = Ty.footnote, color = Tok.text3, modifier = Modifier.padding(start = 8.dp, end = 8.dp, top = 14.dp),
            )
        }
    }
}

/** An amount only to count the fee; gone with the screen. */
@Composable
internal fun AmountSheet(state: CashState, onDismiss: () -> Unit) {
    val amount by state.amount.collectAsStateWithLifecycle()
    var text by remember { mutableStateOf(amount?.let { if (it % 100 == 0L) "${it / 100}" else "${it / 100},${(it % 100).toString().padStart(2, '0')}" }.orEmpty()) }
    fun set(s: String) { text = s; state.amount.value = parsePriceMinor(s)?.takeIf { it > 0 } }
    FloatingSheet(onDismiss) {
        val close = LocalSheetClose.current
        SheetTitle("Ile wpłacasz?", onDismiss)
        SoftField(text, ::set, "Kwota w złotych", keyboard = KeyboardOptions(keyboardType = KeyboardType.Decimal))
        Spacer(Modifier.height(12.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(200, 500, 1000, 2000, 5000).forEach { v -> Choice(Pl.money(v * 100L), amount == v * 100L) { set("$v") } }
            if (amount != null) Choice("Bez kwoty", false, "close") { set("") }
        }
        Text("Z kwotą policzę prowizję co do grosza i porównam, czy opłaca się iść dalej. Nigdzie jej nie zapisuję.", style = Ty.footnote, color = Tok.text2, modifier = Modifier.padding(start = 8.dp, top = 14.dp, bottom = 18.dp))
        PrimaryButton("Gotowe", onClick = close)
    }
}
