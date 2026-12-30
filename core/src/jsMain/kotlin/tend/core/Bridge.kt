@file:OptIn(ExperimentalJsExport::class, ExperimentalSerializationApi::class)

package tend.core

import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.plus
import kotlinx.datetime.DateTimeUnit
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.decodeFromDynamic
import kotlinx.serialization.json.encodeToDynamic

/*
 * The door the browser companion comes in through: plain JS objects in the same shape as the
 * synced records go in and out. Typed for TypeScript in web/src/lib/core.ts.
 */

private inline fun <reified T> read(v: dynamic): T = TendJson.decodeFromDynamic(v)
private inline fun <reified T> write(v: T): dynamic = TendJson.encodeToDynamic(v)
private fun day(s: String) = LocalDate.parse(s)

@Serializable
private data class Item(val id: String, val task: Task? = null)

/** [task] null deletes the record. */
@Serializable
private data class Edit(val id: String, val task: Task? = null)

private fun items(v: Array<dynamic>): List<Pair<String, Task>> = v.map { read<Item>(it) }.mapNotNull { i -> i.task?.let { i.id to it } }
private fun stored(v: Array<dynamic>): List<Stored> = v.map { read<Item>(it).let { i -> Stored(i.id, i.task) } }
private fun edits(v: List<Change>): Array<dynamic> = v.map { c ->
    write(when (c) { is Change.Put -> Edit(c.id, c.task); is Change.Delete -> Edit(c.id) })
}.toTypedArray()

// Quick add

@JsExport fun parseQuick(text: String, today: String): dynamic = write(QuickAdd.parse(text, day(today)))

/** What the words say, over what the buttons chose in [base]. */
@JsExport fun applyQuick(text: String, base: dynamic, today: String): dynamic = write(QuickAdd.parse(text, day(today)).over(read(base), day(today)))

// Repeating tasks

/** Occurrences without a record of their own in [from]..[to], for every series. */
@JsExport
fun expandSeries(series: Array<dynamic>, stored: Array<dynamic>, from: String, to: String): Array<dynamic> {
    val bySeries = stored(stored).groupBy { it.id.substringBeforeLast('@') }
    return items(series).flatMap { (id, t) -> Recurrence.virtual(id, t, bySeries[id].orEmpty(), day(from), day(to)) }.map { (id, t) -> write(Item(id, t)) }.toTypedArray()
}

@JsExport
fun completeOccurrence(seriesId: String, series: dynamic, date: String, shown: dynamic, at: Double, today: String): Array<dynamic> =
    edits(Recurrence.complete(seriesId, read(series), day(date), read(shown), at.toLong(), day(today)))

/** [scope] is "THIS", "FUTURE" or "ALL". */
@JsExport
fun editSeries(scope: String, seriesId: String, series: dynamic, date: String, before: dynamic, after: dynamic, stored: Array<dynamic>, newId: String): Array<dynamic> =
    edits(Recurrence.edit(Scope.valueOf(scope), seriesId, read(series), day(date), read(before), read(after), stored(stored), newId))

@JsExport
fun deleteSeries(scope: String, seriesId: String, series: dynamic, date: String, stored: Array<dynamic>): Array<dynamic> =
    edits(Recurrence.delete(Scope.valueOf(scope), seriesId, read(series), day(date), stored(stored)))

// Order and choosing

@JsExport
fun taskRank(priority: Int, deadline: String?, today: String): Int = TaskOrder.rank(Task(title = "", createdAt = 0, priority = priority, deadline = deadline), day(today))

/** Ids of what could be done now, best first; [freeMin] null means the rest of the day. */
@JsExport
fun nextUp(tasks: Array<dynamic>, today: String, freeMin: Int?): Array<String> = NextUp.candidates(items(tasks), day(today), freeMin).map { it.first }.toTypedArray()

/** [missed] and [busy] are start and length pairs; answers with the new start of each missed one, null when today is full. */
@JsExport
fun replanPlace(ids: Array<String>, starts: Array<Int>, lengths: Array<Int>, busyStarts: Array<Int>, busyLengths: Array<Int>, now: Int): Array<Int?> {
    val placed = Replan.place(ids.indices.map { Triple(ids[it], starts[it], lengths[it]) }, busyStarts.indices.map { busyStarts[it] to busyLengths[it] }, now).toMap()
    return ids.map { placed[it] }.toTypedArray()
}

// Preferences

private val everything = Json(TendJson) { encodeDefaults = true }

/** With every field, because a record leaves out those at their default. */
@JsExport fun fullPrefs(prefs: dynamic): dynamic = everything.encodeToDynamic(read<AppPrefs>(prefs))

// The day

@Serializable
private data class BoundsOut(val wakeMin: Int, val bedMin: Int, val wakeFrom: String, val bedMoved: Boolean, val nextWake: Int)

/** [wakes] maps dates to "HH:mm" as in [DayFeed]. */
@JsExport
fun dayBounds(bounds: dynamic, date: String, wakes: dynamic): dynamic {
    val b: DayBounds = read(bounds)
    val known = read<Map<String, String>>(wakes).entries.associate { day(it.key) to LocalTime.parse(it.value) }
    val d = Day.bounds(b, day(date), known)
    // write() leaves defaults out, and these have none.
    return write(BoundsOut(d.wakeMin, d.bedMin, d.wakeFrom.name, d.bedMoved, Day.wake(b, day(date).plus(1, DateTimeUnit.DAY), known).first))
}

@JsExport fun firstStart(wakeMin: Int?, nowMin: Int?): Int = Day.firstStart(wakeMin, nowMin)

/** A "Szkoła" made by hand, which must never wait to be moved. */
@JsExport fun manualSchool(title: String): Boolean = School.isManual(Task(title = title, createdAt = 0))

/** The school day as one read-only task, or null when there is nothing to go to. */
@JsExport fun schoolBlock(schoolDay: dynamic): dynamic = School.block(read(schoolDay))?.let { (id, t) -> write(Item(id, t)) }

@JsExport fun lessonLabel(lesson: dynamic): String = School.label(read(lesson))

@Serializable
private data class NoteOut(val title: String, val text: String)

@JsExport
fun morningNote(date: String, tasks: Array<dynamic>, feed: dynamic): dynamic =
    DayNotes.morning(day(date), items(tasks).map { it.second }, if (feed == null) null else read(feed))?.let { write(NoteOut(it.title, it.text)) }

@Serializable
private data class FireOut(val at: Double, val id: String, val title: String, val text: String)

@JsExport
fun upcomingAlerts(tasks: Array<dynamic>, defaults: Array<dynamic>, after: Double, until: Double): Array<dynamic> =
    Alerts.upcoming(items(tasks), defaults.map { read<Alert>(it) }, TimeZone.currentSystemDefault(), after.toLong(), until.toLong())
        .filter { !it.boundary }.map { write(FireOut(it.at.toDouble(), it.taskId, it.title, it.text)) }.toTypedArray()

@JsExport fun alertLabel(alert: dynamic): String = Alerts.text(read(alert), Task(title = "", createdAt = 0))

// Rhythms and money

@Serializable
private data class RhythmOut(val count: Int, val last: Double? = null, val lo: Int? = null, val hi: Int? = null, val typical: String? = null)

@JsExport
fun rhythmSummary(times: Array<Double>): dynamic = Rhythms.summarize(times.map { it.toLong() }).let { s ->
    write(RhythmOut(s.count, s.last?.toDouble(), s.typicalDays?.first, s.typicalDays?.last, s.typicalDays?.let(Pl::typical)))
}

@JsExport fun agoLabel(days: Int): String = Pl.ago(days.toLong())
@JsExport fun pluralPl(n: Int, one: String, few: String, many: String): String = Pl.plural(n.toLong(), one, few, many)
@JsExport fun moneyLabel(minor: Double, currency: String): String = Pl.money(minor.toLong(), currency)
@JsExport fun priceMinor(text: String): Double? = parsePriceMinor(text)?.toDouble()

@Serializable
private data class CoverageOut(val percent: Int, val shortfall: Double, val remaining: Double)

@JsExport
fun priceCoverage(price: Double?, balance: Double?): dynamic =
    coverage(price?.toLong(), balance?.toLong())?.let { write(CoverageOut(it.percent, it.shortfallMinor.toDouble(), it.remainingMinor.toDouble())) }

// Icons and colours

@Serializable
private data class IconOut(val name: String, val cp: Int, val category: String)

@JsExport fun iconList(): Array<dynamic> = IconCatalog.all.map { write(IconOut(it.name, it.codepoint, it.category.label)) }.toTypedArray()
@JsExport fun iconCode(name: String): Int? = IconCatalog.codepoint(name)
@JsExport fun iconGuess(title: String): String? = IconCatalog.guess(title)
@JsExport fun iconSearch(query: String): Array<String> = IconCatalog.search(query).map { it.name }.toTypedArray()

@Serializable
private data class ColorOut(val key: String, val label: String, val argb: Double)

@JsExport fun paletteList(): Array<dynamic> = Palette.keys.map { write(ColorOut(it, Palette.labels.getValue(it), Palette.argb.getValue(it).toDouble())) }.toTypedArray()

/** Reads colour names of older versions too; null when there is none. */
@JsExport fun paletteKey(name: String?): String? = Palette.key(name)
@JsExport fun foldText(text: String): String = text.foldPl()

// Demo

/** Made-up records, balance and school for showing Tend to others. */
@JsExport fun demoData(now: Double): dynamic = write(Demo.data(now.toLong(), TimeZone.currentSystemDefault()))
