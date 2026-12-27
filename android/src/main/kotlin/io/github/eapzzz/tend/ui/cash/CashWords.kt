package io.github.eapzzz.tend.ui.cash

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import io.github.eapzzz.tend.ui.Dates
import java.time.LocalDate
import java.util.Locale
import tend.core.Pl
import tend.core.cash.BRANCHES
import tend.core.cash.CashPoint
import tend.core.cash.CashRules
import tend.core.cash.Doubt
import tend.core.cash.Fee
import tend.core.cash.Offer
import tend.core.cash.Op
import tend.core.cash.MallStep
import tend.core.cash.Open
import tend.core.cash.OpenState
import tend.core.cash.Reason
import tend.core.cash.RoomKind
import tend.core.cash.Turn
import tend.core.cash.WeekHours
import tend.core.cash.Why

// How the mini-app says things. One place, so a card, the details and a shared text never disagree.

/** "4", "1 h 12"; the unit follows separately because it is drawn smaller. */
internal fun walkNumber(min: Int) = if (min < 60) "$min" else "${min / 60} h ${min % 60}"
internal fun walkWords(o: Offer) = (if (o.way.exact) "" else "ok. ") + "${walkNumber(o.minutes)} min"
internal fun distanceWords(m: Int) = if (m < 1_000) "${(m + 5) / 10 * 10} m" else if (m >= 20_000) "${m / 1_000} km" else String.format(Locale.forLanguageTag("pl"), "%.1f km", m / 1000.0)

internal fun clockWords(localMinutes: Long) = Dates.hhmm(Math.floorMod(localMinutes, 1440L).toInt())

/** "o 6:00", "jutro o 6:00", "w pon. o 6:00". */
private fun whenWords(at: Long, now: Long): String {
    val day = Math.floorDiv(at, 1440L); val today = Math.floorDiv(now, 1440L)
    val clock = "o " + clockWords(at).removePrefix("0")
    return when (day - today) { 0L -> clock; 1L -> "jutro $clock"; else -> listOf("w pon.", "we wt.", "w śr.", "w czw.", "w pt.", "w sob.", "w niedz.")[LocalDate.ofEpochDay(day).dayOfWeek.value - 1] + " $clock" }
}

internal fun percentWords(p: Double) = String.format(Locale.forLanguageTag("pl"), if (p * 10 % 1 == 0.0) "%.1f%%" else "%.2f%%", p)

/** Short: fits a chip. */
internal fun feeWords(fee: Fee?, amount: Long?): String = when {
    fee == null -> "Prowizja nieznana"
    fee.freeFrom != null -> "Bez prowizji od ${Pl.money(fee.freeFrom!!)}"
    fee.free -> "Bez prowizji"
    fee.freePerMonth > 0 -> "${fee.freePerMonth} ${Pl.plural(fee.freePerMonth.toLong(), "darmowa", "darmowe", "darmowych")} w miesiącu"
    amount != null -> "Prowizja ${Pl.money(fee.of(amount))}"
    else -> (if (fee.percent == 0.0) "Prowizja " else "Prowizja od ") + Pl.money(fee.min)
}

/** The rule itself, as the tariff has it. */
internal fun feeRule(fee: Fee?): String = when {
    fee == null -> "Stawka nieznana, sprawdź taryfę banku"
    fee.freeFrom != null -> "0 zł od ${Pl.money(fee.freeFrom!!)}, poniżej ${price(fee)}"
    fee.free -> "0 zł niezależnie od kwoty"
    else -> (if (fee.freePerMonth > 0) "Pierwsze ${fee.freePerMonth} w miesiącu za darmo, potem " else "") + price(fee)
}
private fun price(fee: Fee) = if (fee.percent == 0.0) Pl.money(fee.min) else "${percentWords(fee.percent)} kwoty, co najmniej ${Pl.money(fee.min)}"

/** Is it open when the owner gets there. */
internal fun openWords(o: Offer, now: Long): String {
    val s = o.state; val until = s.until; val opens = s.opens
    return when (s.open) {
        Open.YES -> if (until == null) "Całą dobę" else "Otwarte do ${clockWords(until)}"
        Open.MAYBE, Open.UNKNOWN -> when (s.doubt) {
            Doubt.HOLIDAY -> "Święto, sprawdź"
            Doubt.SUNDAY -> "Niedziela, sprawdź"
            Doubt.NIGHT -> "Noc, sprawdź"
            null -> if (o.point.siteHours) "W godzinach budynku" else "Godziny nieznane"
        }
        Open.NO -> {
            val here = o.point.hours?.let { WeekHours.parse(it) }?.at(now)
            if (here != null && here.open != Open.NO) "Zamkną, zanim dojdziesz" else if (opens == null) "Zamknięte" else "Otwiera ${whenWords(opens, now)}"
        }
    }
}

/** Something worth a warning colour: closed, about to close, or a day when signs lie. */
internal fun openWorry(o: Offer, now: Long) = o.state.open == Open.NO || o.state.doubt != null || (o.margin(now) ?: 99) < 15

internal fun reasonWords(r: Reason): String {
    if (r.why == Why.WORKS) return "Najbliższy nie działa, ten jest " + if (r.extraMinutes == 0) "tak samo blisko" else "${r.extraMinutes} min dalej"
    val gain = when (r.why) {
        Why.FREE -> if (r.saved > 0) "oszczędzasz ${Pl.money(r.saved)} prowizji" else "bez prowizji"
        Why.CHEAPER -> "taniej o ${Pl.money(r.saved)}"
        Why.OPEN -> "będzie otwarty, gdy dojdziesz"
        Why.SURER -> "wiadomo, że będzie otwarty"
        Why.FAVOURITE, Why.WORKS -> "to twój ulubiony"
    }
    return if (r.extraMinutes == 0) "Tak samo blisko, a $gain" else "${r.extraMinutes} min dalej niż najbliższy, ale $gain"
}

/** What is different about a favourite since the owner last looked; null when nothing that matters. */
internal fun changeWords(was: CashPoint, now: CashPoint?): String? = when {
    now == null -> "Zniknął z list. Mógł zostać zdjęty."
    now.out && !was.out -> "Operator zgłasza awarię."
    now.network != was.network -> "Zmienił operatora, sprawdź prowizję."
    now.hours != was.hours -> "Zmieniły się godziny."
    now.address != was.address || now.place != was.place -> "Zmienił się opis miejsca."
    else -> null
}

internal fun CashRules.network(p: CashPoint) = networks[p.network]?.name ?: p.network
/** The place; for a bank's own machine with the bank, which a list may leave out: "mBank, CH Zmyślone". */
internal fun CashRules.title(p: CashPoint): String {
    val name = network(p)
    val own = p.network in BRANCHES && !p.place.contains(name.substringBefore(' '), ignoreCase = true) && !p.place.contains("mKiosk", ignoreCase = true)
    return if (p.place.isBlank()) name else if (own) "$name, ${p.place}" else p.place
}

/** Whose machines stand here and where. A mall has several, and its name alone does not tell them apart. */
internal fun CashRules.stands(o: Offer): String {
    val whose = (listOf(o.point) + o.spot.points).map { network(it) }.distinct().filter { it !in title(o.point) }.joinToString(" i ")
    return listOf((if (o.op == Op.WITHDRAW) "Bankomat $whose" else whose).trim(), o.point.address.ifBlank { o.point.city }, whereInside(o.point).orEmpty()).filter { it.isNotBlank() }.joinToString(" · ")
        .ifEmpty { o.point.kind } // OpenStreetMap often knows only the bank and the position.
}

/** The same for one machine on its own, under [title]. */
internal fun CashRules.under(p: CashPoint) = listOf(p.where(), network(p).takeIf { it !in title(p) }.orEmpty(), if (p.deposit) "" else "bankomat").filter { it.isNotBlank() }.joinToString(" · ")

/** What stands there. */
internal val CashPoint.kind get() = if (deposit && withdraw) "Wpłatomat i bankomat" else if (deposit) "Wpłatomat" else "Bankomat"

internal fun CashPoint.where() = listOf(address, city).filter { it.isNotBlank() }.joinToString(", ")

/** "Pon–Pt" and hours, equal days folded together. */
internal fun weekWords(hours: String): List<Pair<String, String>> {
    val week = WeekHours.parse(hours) ?: return emptyList()
    if (week.always) return listOf("Codziennie" to "całą dobę")
    val names = listOf("Pon", "Wt", "Śr", "Czw", "Pt", "Sob", "Nd")
    fun span(d: List<IntRange>) = if (d.isEmpty()) "zamknięte" else d.joinToString(", ") { if (it == 0..1440) "całą dobę" else clockWords(it.first.toLong()) + "–" + clockWords(it.last.toLong()) }
    val out = ArrayList<Pair<String, String>>()
    var i = 0
    while (i < 7) {
        var j = i
        while (j < 6 && week.days[j + 1] == week.days[i]) j++
        out += (if (i == 0 && j == 6) "Codziennie" else if (i == j) names[i] else names[i] + "–" + names[j]) to span(week.days[i])
        i = j + 1
    }
    week.holiday?.let { out += "Święta" to span(it) }
    return out
}

// --- inside a mall

internal fun levelWords(level: Int) = if (level == 0) "Parter" else if (level > 0) "Piętro $level" else "Poziom \u2212${-level}"
/** On a button of a lift. */
internal fun levelShort(level: Int) = if (level < 0) "\u2212${-level}" else "$level"
private val LEVEL = Regex("Poziom ([+-]?\\d+)")
/** The operator's directions; a bare number of a floor in the words the plan uses. */
internal fun whereInside(p: CashPoint) = p.inside?.let { t -> LEVEL.matchEntire(t)?.let { levelWords(it.groupValues[1].toInt()) } ?: t }
private fun toLevel(level: Int) = "na " + levelWords(level).lowercase()

internal fun insideWords(seconds: Int) = if (seconds < 50) "pół minuty" else "${(seconds + 30) / 60} min"
internal fun stepsWords(m: Int) = if (m < 10) "kilka kroków" else "${(m + 2) / 5 * 5} m"

internal fun turnGlyph(t: Turn) = when (t) {
    Turn.START -> "door_open"; Turn.LEFT -> "turn_left"; Turn.RIGHT -> "turn_right"; Turn.STAIRS -> "stairs"
    Turn.ESCALATOR -> "escalator"; Turn.LIFT -> "elevator"; Turn.END -> "location_on"
}

internal fun turnWords(s: MallStep, tour: Tour) = when (s.turn) {
    Turn.START -> if (tour.from.door) when (tour.from.name) { "Wejście" -> "Wejdź do środka"; "Wejście główne" -> "Wejdź głównym wejściem"; else -> "Wejdź: ${tour.from.name}" } else "Start: ${tour.from.name}"
    Turn.LEFT -> "Skręć w lewo"
    Turn.RIGHT -> "Skręć w prawo"
    Turn.STAIRS -> "Schodami ${toLevel(s.to)}"
    Turn.ESCALATOR -> "Ruchomymi schodami ${toLevel(s.to)}"
    Turn.LIFT -> "Windą ${toLevel(s.to)}"
    Turn.END -> "Cel trasy"
}

internal fun kindGlyph(k: RoomKind) = when (k) { RoomKind.FOOD -> "restaurant"; RoomKind.BANK -> "account_balance"; RoomKind.TOILET -> "wc"; RoomKind.LIFT -> "elevator"; RoomKind.CARE -> "spa"; else -> "storefront" }

// --- leaving Tend

private fun Context.go(vararg tries: Intent): Boolean {
    for (i in tries) try { startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); return true } catch (_: ActivityNotFoundException) { }
    return false
}

/** Walking directions to the machine itself, not to its address. Google Maps, else whatever shows a point. */
internal fun Context.navigate(p: CashPoint): Boolean = go(
    Intent(Intent.ACTION_VIEW, Uri.parse("google.navigation:q=${p.lat},${p.lon}&mode=w")).setPackage("com.google.android.apps.maps"),
    Intent(Intent.ACTION_VIEW, Uri.parse("geo:${p.lat},${p.lon}?q=${p.lat},${p.lon}(${Uri.encode(p.place.ifBlank { p.kind })})")),
    Intent(Intent.ACTION_VIEW, Uri.parse("https://www.openstreetmap.org/?mlat=${p.lat}&mlon=${p.lon}#map=18/${p.lat}/${p.lon}")),
)

internal fun Context.share(p: CashPoint, network: String) = go(
    Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, listOf("${p.kind} $network", p.place).filter { it.isNotBlank() }.joinToString(", ") + "\n${p.where()}\nhttps://www.google.com/maps/search/?api=1&query=${p.lat},${p.lon}"), null),
)

/** Looks the place up by name, for comparing with where the lists draw it. */
internal fun Context.lookUp(p: CashPoint, network: String) = browse("https://www.google.com/maps/search/?api=1&query=" + Uri.encode((if (BRANCHES[p.network] == "mbank") "mBank" else p.place.ifBlank { "$network bankomat" }) + ", " + p.where().ifBlank { "${p.lat},${p.lon}" }))

internal fun Context.browse(url: String) = go(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
