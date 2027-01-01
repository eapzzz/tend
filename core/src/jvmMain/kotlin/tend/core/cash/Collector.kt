package tend.core.cash

import java.io.File
import java.io.InputStream
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.decodeFromStream
import kotlinx.serialization.json.double
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import tend.core.TendJson

/** Everything asked of the outside world; tests answer instead. */
interface Web {
    suspend fun page(url: String): String
    suspend fun <T> overpass(query: String, read: (InputStream) -> T): T

    companion object { const val AGENT = "cash-machine-finder/1 (personal use, one load a day)" }
}

/** The last good content of every list, notes about them and the addresses asked about: a database on the server, files on a phone. */
interface CashStore {
    fun get(key: String): String?
    fun set(key: String, value: String)
    /** What the register said, for good: houses do not move. Empty when it does not know one. */
    fun addresses(): Map<String, List<List<Double>>>
    fun setAddress(key: String, at: List<List<Double>>)
}

/**
 * Cash machines from the operators' public lists, checked and merged. Runs on the owner's server,
 * or on the phone itself when there is none. [put] takes each finished list.
 */
class Collector(
    private val store: CashStore, private val web: Web, private val ownRules: File? = null, private val zone: ZoneId = ZoneId.of("Europe/Warsaw"),
    private val log: (String) -> Unit = {}, private val put: suspend (List<CashPoint>, Long) -> Unit,
) {
    private val refreshing = Mutex()
    private val checking = Mutex()
    /** One large question to OpenStreetMap at a time. */
    val asking = Mutex()

    private class Source(val id: String, val name: String, val url: String, val floor: Int, val read: (String) -> Listing)

    private val lists = listOf(
        Source("mbank", "mBank", "https://www.mbank.pl/placowki-bankomaty/?tab=wplatomaty", 2_500, Lists::mbank),
        Source("euronet", "Euronet", "https://euronet.pl/wyszukiwarka/", 2_500, Lists::euronet),
        Source("cashline", "Cashline", "https://www.cashline.pl/znajdz-wplatomat/", 40, Lists::cashline),
    )

    /** What is remembered about a source between loads. */
    @Serializable
    data class Memory(val fetchedAt: Long? = null, val asOf: String? = null, val count: Int = 0, val failed: Boolean = false, /** Counts refused so far, by day. */ val refused: Map<String, Int> = emptyMap())

    private fun memory(id: String): Memory = store.get("source:$id")?.let { TendJson.decodeFromString(it) } ?: Memory()
    private fun remember(id: String, m: Memory) = store.set("source:$id", TendJson.encodeToString(m))
    private fun day(now: Long) = LocalDate.ofInstant(Instant.ofEpochMilli(now), zone)

    // --- loading

    val busy get() = refreshing.isLocked
    /** When the lists were last asked for, whatever came of it. */
    val tried get() = store.get("tried")?.toLongOrNull() ?: 0

    /** For a server: loads every list and publishes what changed. A list that fails or looks incomplete keeps its last good content. */
    suspend fun refresh(now: Long = System.currentTimeMillis()) = refreshing.withLock {
        store.set("tried", now.toString())
        for (s in lists) load(s, now)
        map(now, null)
        tariff(now)
        publish(now)
    }

    /** A list that is a day old, or whose last load failed. */
    private fun old(s: Source, now: Long) = memory(s.id).let { it.failed || now - (it.fetchedAt ?: 0) > 23 * HOUR }
    /** The last time a list came whole. */
    val latest: Long? get() = lists.mapNotNull { memory(it.id).fetchedAt }.maxOrNull()

    /** Whether [gather] has anything to do. */
    fun due(near: Pair<Double, Double>?, now: Long = System.currentTimeMillis()) = lists.any { old(it, now) } || near != null && !knows(near, now)

    /**
     * For a phone without a server: the lists first, so there is something to show, then what
     * OpenStreetMap and the register know around [near]. [again] also takes lists from today, at most
     * every half hour. False when nothing could be loaded.
     */
    suspend fun gather(near: Pair<Double, Double>?, again: Boolean = false, now: Long = System.currentTimeMillis(), pause: Long = 250): Boolean {
        var news = false
        refreshing.withLock {
            val ask = if (again && now - tried > 30 * MINUTE) lists else lists.filter { old(it, now) }
            if (ask.isNotEmpty()) {
                if (coroutineScope { ask.map { async { load(it, now) } }.awaitAll() }.none { it }) return false
                store.set("tried", now.toString())
                publish(now)
                news = true
                tariff(now)
            }
            if (near != null && !knows(near, now)) {
                val middle = listOf(near.first, near.second).map(::tenth)
                if (store.get("around") != middle.joinToString(",")) MAPPED.forEach { remember(it, Memory()) }
                store.set("around", middle.joinToString(","))
                if (map(now, middle)) { publish(now); news = true }
            }
        }
        if (news && near != null) check(now, pause, near)
        return true
    }

    /** The map was asked about a surrounding that reaches well past [near], and not long ago. */
    private fun knows(near: Pair<Double, Double>, now: Long): Boolean {
        val (lat, lon) = store.get("around")?.split(",")?.map { it.toDouble() } ?: return false
        return abs(near.first - lat) < 0.15 && abs(near.second - lon) < 0.25 && MAPPED.none { stale(it, now) }
    }

    private suspend fun load(s: Source, now: Long) = take(s.id, s.floor, now) {
        val l = s.read(web.page(s.url))
        Taken(l.points.size, l.asOf) { store.set("set:${s.id}", TendJson.encodeToString(l)) }
    }

    private fun stale(id: String, now: Long) = now - (memory(id).fetchedAt ?: 0) > 7 * DAY

    /** What people mapped, once a week: in the whole country, or only around [middle]. True when any of it came. */
    private suspend fun map(now: Long, middle: List<Double>?): Boolean {
        var came = false
        suspend fun ask(question: String) = asking.withLock { web.overpass(if (middle == null) question else Overpass.around(question, middle[0], middle[1]), ::answer) }
        fun floor(country: Int) = if (middle == null) country else 0
        if (stale("osm", now)) came = take("osm", floor(5_000), now) {
            val found = Lists.hosts(ask(Overpass.SHOP_HOURS))
            Taken(found.size, null) { store.set("set:osm", TendJson.encodeToString(found)) }
        } || came
        // The second question: a server from before the ATMs has the branches without them.
        if (stale("branches", now) || store.get("set:mapped") == null) came = take("branches", floor(2_000), now) {
            val (found, machines) = ask(Overpass.BRANCHES).let { Branches.read(it) to Branches.machines(it) }
            Taken(found.size, null) { store.set("set:branches", TendJson.encodeToString(found)); store.set("set:mapped", TendJson.encodeToString(machines)) }
        } || came
        if (stale("malls", now)) came = take("malls", floor(50), now) {
            val found = Malls.read(ask(Malls.INDEX))
            Taken(found.size, null) { store.set("set:malls", TendJson.encodeToString(found)) }
        } || came
        return came
    }

    private suspend fun tariff(now: Long) {
        if (now - (store.get("tariff-checked")?.toLongOrNull() ?: 0) > 7 * DAY) runCatching {
            newestTariff(web.page(TARIFFS), day(now))?.let { store.set("tariff:mbank", it) }
            store.set("tariff-checked", now.toString())
        }.onFailure { log("tariff: ${it::class.simpleName}") }
    }

    /** Joins the last good content of every list. */
    private fun join(): List<CashPoint> {
        val sets = lists.associate { it.id to store.get("set:${it.id}")?.let { t -> TendJson.decodeFromString<Listing>(t).points } }
        if (sets.values.all { it == null }) return emptyList()
        val osm = store.get("set:osm")?.let { TendJson.decodeFromString<List<Lists.Host>>(it) }.orEmpty()
        val branches = store.get("set:branches")?.let { TendJson.decodeFromString<List<Branches.Branch>>(it) }.orEmpty()
        val mapped = store.get("set:mapped")?.let { TendJson.decodeFromString<List<CashPoint>>(it) }.orEmpty()
        val listed = merge(sets["mbank"].orEmpty(), sets["euronet"], sets["cashline"], osm, store.addresses(), branches)
        return listed + Branches.missing(mapped, listed)
    }

    private suspend fun publish(now: Long): List<CashPoint> = join().also { all ->
        if (all.isEmpty()) return all
        store.get("set:malls")?.let { t -> store.set("malls", TendJson.encodeToString(Malls.named(TendJson.decodeFromString<List<CashMall>>(t), all))) }
        put(all, now)
    }

    /**
     * Asks the register about addresses it was not asked about before, eight at a time, and publishes
     * the machines that move. The first time takes some ten minutes for the whole country, later days
     * seconds. [near] asks only about the closest ones.
     */
    suspend fun check(now: Long = System.currentTimeMillis(), pause: Long = 250, near: Pair<Double, Double>? = null) {
        if (!checking.tryLock()) return
        try {
            val known = store.addresses().keys
            val all = refreshing.withLock { if (near == null) publish(now) else join() }.distinctBy(Register::key).filter { Register.key(it) !in known && it.address.isNotEmpty() }
            val new = if (near == null) all else all.map { it to metres(near.first, near.second, it.lat, it.lon) }.filter { it.second < 10_000 }.sortedBy { it.second }.take(200).map { it.first }
            var failed = 0
            for (some in new.chunked(8)) {
                val answers = coroutineScope { some.map { p -> async { runCatching { where(p) }.onSuccess { store.setAddress(Register.key(p), it) } } }.awaitAll() }
                failed = if (answers.any { it.isSuccess }) 0 else failed + 1
                if (failed == 5) { log("register of addresses does not answer"); break }
                delay(pause * (1 + 20 * failed))
            }
            remember("prg", Memory(now, count = store.addresses().count { it.value.isNotEmpty() }, failed = failed == 5))
            if (new.isNotEmpty()) refreshing.withLock { publish(now) }
        } finally { checking.unlock() }
    }

    /** Every place this address has; also the drawn one, when the register finds the same address there. */
    private suspend fun where(p: CashPoint): List<List<Double>> {
        val at = Register.read(web.page(Register.url(p)), p)
        if (at.isEmpty() || Register.near(p, at)) return at
        return if (Register.confirms(web.page(Register.whatIsAt(p)), p)) at + listOf(listOf(p.lat, p.lon)) else at
    }

    private class Taken(val count: Int, val asOf: String?, val store: () -> Unit)

    private suspend fun take(id: String, floor: Int, now: Long, load: suspend () -> Taken): Boolean {
        val m = memory(id)
        val got = runCatching { load() }.getOrElse { if (it is CancellationException) throw it; log("$id: ${it::class.simpleName} ${it.message?.take(80).orEmpty()}"); remember(id, m.copy(failed = true)); return false }
        val good = believable(got.count, m.count, floor, m.refused.filterKeys { it != day(now).toString() }.values.toList())
        if (good) {
            got.store()
            remember(id, Memory(now, got.asOf ?: m.asOf, got.count))
        } else {
            log("$id: refused ${got.count} entries, the last good load had ${m.count}")
            remember(id, m.copy(failed = true, refused = (m.refused + (day(now).toString() to got.count)).entries.sortedBy { it.key }.takeLast(3).associate { it.toPair() }))
        }
        return good
    }

    fun answer(from: InputStream): Overpass.Answer {
        @OptIn(ExperimentalSerializationApi::class) val a = TendJson.decodeFromStream<Overpass.Answer>(from)
        // Overpass answers 200 with a remark when it ran out of time half way.
        require(a.remark == null) { "incomplete: ${a.remark?.take(60)}" }
        return a
    }

    // --- answers

    fun sources(): List<CashSource> = (lists.map { Triple(it.id, it.name, it.url) } + Triple("osm", "OpenStreetMap (położenie i godziny)", "https://www.openstreetmap.org/copyright")).map { (id, name, url) ->
        val m = memory(id)
        CashSource(id, name, url, m.fetchedAt, m.asOf, m.count, if (m.fetchedAt == null) "none" else if (m.failed) "stale" else "ok")
    } + listOfNotNull(memory("prg").takeIf { it.fetchedAt != null }?.let { CashSource("prg", "Państwowy rejestr adresów (położenie)", "https://www.geoportal.gov.pl", it.fetchedAt, null, it.count, if (it.failed) "stale" else "ok") })

    /** The newer of the bundled rules and the ones placed next to the database. */
    fun rules(): CashRules {
        val own = ownRules?.takeIf { it.isFile }?.let { f -> runCatching { TendJson.decodeFromString<CashRules>(f.readText()) }.onFailure { log("rules file unreadable: ${it::class.simpleName}") }.getOrNull() }
        val best = listOfNotNull(bundled, own).maxBy { it.version }
        val newest = store.get("tariff:mbank") ?: return best
        return best.copy(banks = best.banks.map { b -> if (b.id == "mbank" && newest > b.validFrom.orEmpty()) b.copy(outdated = true) else b })
    }

    private val bundled: CashRules by lazy { TendJson.decodeFromString(Collector::class.java.getResource("/cash-rules.json")!!.readText()) }

    /** Mapped malls with a machine in them. */
    fun malls(): List<CashMall> = store.get("malls")?.let { TendJson.decodeFromString(it) } ?: emptyList()

    /** The footpaths of one tile, fresh from OpenStreetMap. */
    suspend fun walk(x: Int, y: Int): WalkTile = web.overpass(Overpass.paths(x, y)) { Overpass.tile(x, y, answer(it)) }

    /** The inside of a mall, fresh from OpenStreetMap. */
    suspend fun plan(mall: CashMall): MallPlan = web.overpass(Malls.query(mall)) { Malls.cut(mall, answer(it)) }.also { check(it.usable()) { "Incomplete or oversized indoor map" } }

    /** Streets and places by name. Only a rounded area goes along, enough to prefer the right town. */
    suspend fun places(q: String, lat: Double?, lon: Double?): List<CashPlace> {
        val near = if (lat != null && lon != null) "&lat=${tenth(lat)}&lon=${tenth(lon)}" else ""
        val found = TendJson.parseToJsonElement(web.page("https://photon.komoot.io/api/?limit=8&bbox=14.0,48.9,24.3,55.0&zoom=12&location_bias_scale=0.1$near&q=${q.trim().take(100).forUrl()}"))
        return found.jsonObject["features"]!!.jsonArray.mapNotNull { f ->
            val p = f.jsonObject["properties"]!!.jsonObject
            val at = f.jsonObject["geometry"]!!.jsonObject["coordinates"]!!.jsonArray
            val street = p.text("street")?.let { s -> listOfNotNull(s, p.text("housenumber")).joinToString(" ") }
            val name = p.text("name") ?: street ?: return@mapNotNull null
            CashPlace(name, listOfNotNull(street, p.text("district"), p.text("city") ?: p.text("county")).filter { it != name }.distinct().joinToString(", "), at[1].jsonPrimitive.double, at[0].jsonPrimitive.double)
        }.distinctBy { it.name to it.detail }
    }

    private fun tenth(v: Double) = (v * 10).roundToInt() / 10.0
    private fun JsonObject.text(key: String) = this[key]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }

    companion object {
        private const val MINUTE = 60_000L
        private const val HOUR = 60 * MINUTE
        private const val DAY = 24 * HOUR
        private val MAPPED = listOf("osm", "branches", "malls")
        const val TARIFFS = "https://www.mbank.pl/pomoc/oplaty/interaktywna/ind/"

        /** Fewer than 70 % of the last good count is a broken page, unless the earlier days say the same. */
        fun believable(count: Int, last: Int, floor: Int, refusedBefore: List<Int>): Boolean =
            count >= floor && (count >= last * 0.7 || refusedBefore.takeLast(2).let { r -> r.size == 2 && r.all { abs(it - count) <= count * 0.05 } })

        /** The first day of the newest tariff already in force, from the links on the bank's page. */
        fun newestTariff(html: String, today: LocalDate): String? = Regex("taryfa-osobyfiz-(\\d{2})-(\\d{2})-(\\d{4})\\.pdf").findAll(html)
            .mapNotNull { m -> m.destructured.let { (d, mo, y) -> "$y-$mo-$d" }.takeIf { it <= today.toString() } }.maxOrNull()

        /** One machine on several lists becomes one; its operator knows it better than the bank. */
        fun merge(mbank: List<CashPoint>, euronet: List<CashPoint>?, cashline: List<CashPoint>?, hosts: List<Lists.Host>, addresses: Map<String, List<List<Double>>> = emptyMap(), branches: List<Branches.Branch> = emptyList()): List<CashPoint> {
            val all = LinkedHashMap<String, CashPoint>()
            for (p in mbank) all[p.id] = p
            for ((own, list) in listOf("euronet:" to euronet, "cashline:" to cashline)) {
                list ?: continue
                val here = list.mapTo(HashSet()) { it.id }
                // The bank's copy of an operator's list is older than the list itself.
                all.keys.removeAll { it.startsWith(own) && it !in here }
                for (p in list) all.merge(p.id, p) { bank, op ->
                    // Two lists, two places: the one at the address they both give.
                    val at = if (Register.off(bank, addresses) < Register.off(op, addresses) - 100) bank else op
                    op.copy(lat = at.lat, lon = at.lon, place = op.place.takeIf { Lists.words(it).isNotEmpty() } ?: bank.place, hours = op.hours ?: bank.hours, hoursFrom = op.hoursFrom ?: bank.hoursFrom, phone = op.phone || bank.phone, withdraw = op.withdraw || bank.withdraw, sources = (bank.sources + op.sources).distinct())
                }
            }
            val grid = hosts.groupBy { (it.lat * 200).toInt() to (it.lon * 130).toInt() }
            fun host(p: CashPoint): Lists.Host? {
                val words = Lists.words(p.place).ifEmpty { return null }
                val y = (p.lat * 200).toInt(); val x = (p.lon * 130).toInt()
                return (-1..1).flatMap { dy -> (-1..1).flatMap { dx -> grid[y + dy to x + dx].orEmpty() } }
                    .filter { h -> h.words.any { it in words } }.map { it to metres(p.lat, p.lon, it.lat, it.lon) }
                    .filter { it.second <= 250 }.minByOrNull { it.second }?.first
            }
            return all.values.map { drawn ->
                val there = host(drawn)
                val put = Register.place(drawn, addresses, seen = there != null)
                val p = Branches.find(put, branches, addresses[Register.key(put)].orEmpty())?.let {
                    put.copy(lat = it.lat, lon = it.lon, inside = put.inside ?: Branches.floor(it.level), byAddress = false, apart = null, sources = put.sources + "osm")
                } ?: put
                val host = if (p.hours != null) null else there ?: host(p)
                if (host == null) p else p.copy(hours = host.hours, hoursFrom = "osm", siteHours = true, sources = (p.sources + "osm").distinct())
            }
        }
    }
}
