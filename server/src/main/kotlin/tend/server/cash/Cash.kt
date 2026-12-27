package tend.server.cash

import io.ktor.client.HttpClient
import io.ktor.client.engine.cio.CIO
import io.ktor.client.request.forms.submitForm
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsChannel
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.encodeURLParameter
import io.ktor.http.isSuccess
import io.ktor.http.parameters
import io.ktor.server.application.ApplicationCall
import io.ktor.server.response.header
import io.ktor.server.response.respond
import io.ktor.server.response.respondBytes
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.utils.io.jvm.javaio.toInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.decodeFromStream
import kotlinx.serialization.json.double
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.slf4j.LoggerFactory
import tend.core.TendJson
import tend.core.cash.CashFeed
import tend.core.cash.CashMall
import tend.core.cash.CashPlace
import tend.core.cash.CashPoint
import tend.core.cash.CashRules
import tend.core.cash.CashSource
import tend.core.cash.metres

/** Everything the server asks the outside world for; tests answer instead. */
interface Web {
    suspend fun page(url: String): String
    suspend fun <T> overpass(query: String, read: (InputStream) -> T): T
}

class HttpWeb : Web {
    private val http = HttpClient(CIO) { engine { requestTimeout = 200_000 } }
    private val agent = "cash-machine-finder/1 (personal use, one load a day)"

    private fun check(r: HttpResponse) { if (!r.status.isSuccess()) error("HTTP ${r.status.value}") }
    override suspend fun page(url: String): String = http.get(url) { header(HttpHeaders.UserAgent, agent) }.also(::check).bodyAsText()
    override suspend fun <T> overpass(query: String, read: (InputStream) -> T): T {
        val res = http.submitForm(Overpass.URL, parameters { append("data", query) }) { header(HttpHeaders.UserAgent, agent) }.also(::check)
        return withContext(Dispatchers.IO) { res.bodyAsChannel().toInputStream().use(read) }
    }
}

/**
 * Cash machines from the operators' public lists, checked, merged and served as
 * numbered changes; footpaths and place search for the same screen.
 */
class Cash(private val db: CashDb, private val web: Web = HttpWeb(), private val rulesFile: File? = null, private val zone: ZoneId = ZoneId.of("Europe/Warsaw")) {
    private val log = LoggerFactory.getLogger("cash")
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val refreshing = Mutex()
    private val overpass = Mutex()
    private val checking = Mutex()

    private class Source(val id: String, val name: String, val url: String, val floor: Int, val read: (String) -> Listing)

    private val lists = listOf(
        Source("mbank", "mBank", "https://www.mbank.pl/placowki-bankomaty/?tab=wplatomaty", 2_500, Lists::mbank),
        Source("euronet", "Euronet", "https://euronet.pl/wyszukiwarka/", 2_500, Lists::euronet),
        Source("cashline", "Cashline", "https://www.cashline.pl/znajdz-wplatomat/", 40, Lists::cashline),
    )

    /** What is remembered about a source between loads. */
    @Serializable
    data class Memory(val fetchedAt: Long? = null, val asOf: String? = null, val count: Int = 0, val failed: Boolean = false, /** Counts refused so far, by day. */ val refused: Map<String, Int> = emptyMap())

    private fun memory(id: String): Memory = db.get("source:$id")?.let { TendJson.decodeFromString(it) } ?: Memory()
    private fun remember(id: String, m: Memory) = db.set("source:$id", TendJson.encodeToString(m))
    private fun day(now: Long) = LocalDate.ofInstant(Instant.ofEpochMilli(now), zone)

    // --- loading

    /** Loads every list and publishes what changed. A list that fails or looks incomplete keeps its last good content. */
    suspend fun refresh(now: Long = System.currentTimeMillis()) = refreshing.withLock {
        db.set("tried", now.toString())
        for (s in lists) take(s.id, s.floor, now) {
            val l = s.read(web.page(s.url))
            Taken(l.points.size, l.asOf) { db.set("set:${s.id}", TendJson.encodeToString(l)) }
        }
        val hosts = memory("osm")
        if (now - (hosts.fetchedAt ?: 0) > 7 * DAY) take("osm", 5_000, now) {
            val found = overpass.withLock { web.overpass(Overpass.SHOP_HOURS) { Lists.hosts(answer(it)) } }
            Taken(found.size, null) { db.set("set:osm", TendJson.encodeToString(found)) }
        }
        // The second question: a server from before the ATMs has the branches without them.
        if (now - (memory("branches").fetchedAt ?: 0) > 7 * DAY || db.get("set:mapped") == null) take("branches", 2_000, now) {
            val (found, machines) = overpass.withLock { web.overpass(Overpass.BRANCHES) { from -> answer(from).let { Branches.read(it) to Branches.machines(it) } } }
            Taken(found.size, null) { db.set("set:branches", TendJson.encodeToString(found)); db.set("set:mapped", TendJson.encodeToString(machines)) }
        }
        if (now - (memory("malls").fetchedAt ?: 0) > 7 * DAY) take("malls", 50, now) {
            val found = overpass.withLock { web.overpass(Malls.INDEX) { Malls.read(answer(it)) } }
            Taken(found.size, null) { db.set("set:malls", TendJson.encodeToString(found)) }
        }
        if (now - (db.get("tariff-checked")?.toLongOrNull() ?: 0) > 7 * DAY) runCatching {
            newestTariff(web.page(TARIFFS), day(now))?.let { db.set("tariff:mbank", it) }
            db.set("tariff-checked", now.toString())
        }.onFailure { log.warn("tariff: ${it::class.simpleName}") }

        publish(now)
    }

    /** Joins the last good content of every list and numbers what changed. */
    private fun publish(now: Long): List<CashPoint> {
        val sets = lists.associate { it.id to db.get("set:${it.id}")?.let { t -> TendJson.decodeFromString<Listing>(t).points } }
        if (sets.values.all { it == null }) return emptyList()
        val osm = db.get("set:osm")?.let { TendJson.decodeFromString<List<Lists.Host>>(it) }.orEmpty()
        val branches = db.get("set:branches")?.let { TendJson.decodeFromString<List<Branches.Branch>>(it) }.orEmpty()
        val mapped = db.get("set:mapped")?.let { TendJson.decodeFromString<List<CashPoint>>(it) }.orEmpty()
        val listed = merge(sets["mbank"].orEmpty(), sets["euronet"], sets["cashline"], osm, db.addresses(), branches)
        val all = listed + Branches.missing(mapped, listed)
        val done = db.apply(all, now)
        db.get("set:malls")?.let { t -> db.set("malls", TendJson.encodeToString(Malls.named(TendJson.decodeFromString<List<CashMall>>(t), all))) }
        log.info("machines: ${done.added} new, ${done.changed} changed, ${done.gone} gone, ${all.count { it.byAddress }} placed by address, ${all.count { it.apart != null }} in doubt")
        return all
    }

    /**
     * Asks the register about addresses it was not asked about before, eight at a time, and publishes
     * the machines that move. The first time takes some ten minutes, later days seconds.
     */
    suspend fun check(now: Long = System.currentTimeMillis(), pause: Long = 250) {
        if (!checking.tryLock()) return
        try {
            val known = db.addresses().keys
            val new = refreshing.withLock { publish(now) }.distinctBy(Register::key).filter { Register.key(it) !in known && it.address.isNotEmpty() }
            var failed = 0
            for (some in new.chunked(8)) {
                val answers = coroutineScope { some.map { p -> async { runCatching { where(p) }.onSuccess { db.setAddress(Register.key(p), it) } } }.awaitAll() }
                failed = if (answers.any { it.isSuccess }) 0 else failed + 1
                if (failed == 5) { log.warn("register of addresses does not answer"); break }
                delay(pause * (1 + 20 * failed))
            }
            remember("prg", Memory(now, count = db.addresses().count { it.value.isNotEmpty() }, failed = failed == 5))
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

    private suspend fun take(id: String, floor: Int, now: Long, load: suspend () -> Taken) {
        val m = memory(id)
        val got = runCatching { load() }.getOrElse { log.warn("$id: ${it::class.simpleName} ${it.message?.take(80).orEmpty()}"); remember(id, m.copy(failed = true)); return }
        if (believable(got.count, m.count, floor, m.refused.filterKeys { it != day(now).toString() }.values.toList())) {
            got.store()
            remember(id, Memory(now, got.asOf ?: m.asOf, got.count))
        } else {
            log.warn("$id: refused ${got.count} entries, the last good load had ${m.count}")
            remember(id, m.copy(failed = true, refused = (m.refused + (day(now).toString() to got.count)).entries.sortedBy { it.key }.takeLast(3).associate { it.toPair() }))
        }
    }

    private fun answer(from: InputStream): Overpass.Answer {
        @OptIn(ExperimentalSerializationApi::class) val a = TendJson.decodeFromStream<Overpass.Answer>(from)
        // Overpass answers 200 with a remark when it ran out of time half way.
        require(a.remark == null) { "incomplete: ${a.remark?.take(60)}" }
        return a
    }

    /** Asked in the last two weeks? A server nobody uses for this leaves the sources alone. */
    private fun wanted(now: Long) = now - (db.get("asked")?.toLongOrNull() ?: 0) < 14 * DAY

    /** A day has passed, or a server from before the malls has never looked for them. */
    internal fun due(now: Long) = wanted(now) && (now - (db.get("tried")?.toLongOrNull() ?: 0) > 23 * HOUR || db.get("source:malls") == null)

    /** Every hour a look at whether it is time; the exact minute drifts, which spreads the load. */
    fun startDaily() = scope.launch {
        while (true) {
            val now = System.currentTimeMillis()
            if (due(now)) runCatching { refresh(now); check() }.onFailure { log.error("refresh: ${it::class.simpleName}") }
            delay(HOUR)
        }
    }

    // --- answers

    /** [atms]: false for a phone from before the machines that only give cash; it would offer them for a deposit. */
    fun feed(since: Long, limit: Int, atms: Boolean = true, now: Long = System.currentTimeMillis()): CashFeed {
        db.set("asked", now.toString())
        if (db.seq() == db.start) {
            if (!refreshing.isLocked && now - (db.get("tried")?.toLongOrNull() ?: 0) > 10 * MINUTE) scope.launch { runCatching { refresh(); check() } }
            return CashFeed(status = "loading", sources = sources(), rules = rules())
        }
        // A number this file never gave out comes from an earlier one: start over.
        val from = if (since in db.start..db.seq()) since else 0
        val page = db.page(from, limit)
        val (shown, hidden) = page.points.partition { atms || it.deposit }
        return CashFeed(points = shown, gone = page.gone + if (from == 0L) emptyList() else hidden.map { it.id }, seq = page.seq, hasMore = page.hasMore, full = from == 0L, sources = sources(), rules = rules(), malls = if (page.hasMore) emptyList() else malls())
    }

    private fun sources(): List<CashSource> = (lists.map { Triple(it.id, it.name, it.url) } + Triple("osm", "OpenStreetMap (położenie i godziny)", "https://www.openstreetmap.org/copyright")).map { (id, name, url) ->
        val m = memory(id)
        CashSource(id, name, url, m.fetchedAt, m.asOf, m.count, if (m.fetchedAt == null) "none" else if (m.failed) "stale" else "ok")
    } + listOfNotNull(memory("prg").takeIf { it.fetchedAt != null }?.let { CashSource("prg", "Państwowy rejestr adresów (położenie)", "https://www.geoportal.gov.pl", it.fetchedAt, null, it.count, if (it.failed) "stale" else "ok") })

    /** The newer of the bundled rules and the ones placed next to the database. */
    fun rules(): CashRules {
        val own = rulesFile?.takeIf { it.isFile }?.let { f -> runCatching { TendJson.decodeFromString<CashRules>(f.readText()) }.onFailure { log.warn("rules file unreadable: ${it::class.simpleName}") }.getOrNull() }
        val best = listOfNotNull(bundled, own).maxBy { it.version }
        val newest = db.get("tariff:mbank") ?: return best
        return best.copy(banks = best.banks.map { b -> if (b.id == "mbank" && newest > b.validFrom.orEmpty()) b.copy(outdated = true) else b })
    }

    private val bundled: CashRules by lazy { TendJson.decodeFromString(Cash::class.java.getResource("/cash-rules.json")!!.readText()) }

    /** Gzipped JSON of a footpath tile; null when OpenStreetMap does not answer and nothing is saved. */
    suspend fun tile(x: Int, y: Int, now: Long = System.currentTimeMillis()): ByteArray? {
        val saved = db.tile(x, y)
        if (saved != null) {
            if (now - saved.first > 45 * DAY) scope.launch { runCatching { cut(x, y) } }
            return saved.second
        }
        return runCatching { cut(x, y) }.recoverCatching { delay(3_000); cut(x, y) }.onFailure { log.warn("paths: ${it::class.simpleName} ${it.message?.take(80).orEmpty()}") }.getOrNull()
    }

    private suspend fun cut(x: Int, y: Int): ByteArray = overpass.withLock {
        db.tile(x, y)?.takeIf { System.currentTimeMillis() - it.first < DAY }?.let { return it.second }
        val tile = web.overpass(Overpass.paths(x, y)) { Overpass.tile(x, y, answer(it)) }
        gzip(TendJson.encodeToString(tile)).also { db.setTile(x, y, System.currentTimeMillis(), it) }
    }

    private fun gzip(text: String) = ByteArrayOutputStream().also { out -> GZIPOutputStream(out).use { it.write(text.encodeToByteArray()) } }.toByteArray()

    /** Mapped malls with a machine in them. */
    private fun malls(): List<CashMall> = db.get("malls")?.let { TendJson.decodeFromString(it) } ?: emptyList()

    /** Gzipped plan of a mall's inside; null when OpenStreetMap does not answer and nothing is saved. */
    suspend fun plan(mall: CashMall, now: Long = System.currentTimeMillis()): ByteArray? {
        val saved = db.plan(mall.id)
        if (saved != null) {
            if (now - saved.first > 14 * DAY) scope.launch { runCatching { draw(mall) } }
            return saved.second
        }
        return runCatching { draw(mall) }.recoverCatching { delay(3_000); draw(mall) }.onFailure { log.warn("plan: ${it::class.simpleName} ${it.message?.take(80).orEmpty()}") }.getOrNull()
    }

    private suspend fun draw(mall: CashMall): ByteArray = overpass.withLock {
        db.plan(mall.id)?.takeIf { System.currentTimeMillis() - it.first < DAY }?.let { return it.second }
        val plan = web.overpass(Malls.query(mall)) { Malls.cut(mall, answer(it)) }
        check(plan.usable()) { "Incomplete or oversized indoor map" }
        gzip(TendJson.encodeToString(plan)).also { db.setPlan(mall.id, System.currentTimeMillis(), it) }
    }

    /** Streets and places by name. Only a rounded area goes along, enough to prefer the right town. */
    suspend fun places(q: String, lat: Double?, lon: Double?): List<CashPlace> {
        val near = if (lat != null && lon != null) "&lat=${tenth(lat)}&lon=${tenth(lon)}" else ""
        val found = TendJson.parseToJsonElement(web.page("https://photon.komoot.io/api/?limit=8&bbox=14.0,48.9,24.3,55.0&zoom=12&location_bias_scale=0.1$near&q=${q.trim().take(100).encodeURLParameter()}"))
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

    fun routes(route: Route) = with(route) {
        get("/cash") {
            val p = call.request.queryParameters
            call.respond(feed(p["since"]?.toLongOrNull() ?: 0, (p["limit"]?.toIntOrNull() ?: 2_000).coerceIn(1, 3_000), atms = p["atms"] == "1"))
        }
        // The owner's button. The sources are strangers' servers, so not more than every half hour.
        post("/cash/refresh") {
            val now = System.currentTimeMillis()
            if (!refreshing.isLocked && now - (db.get("tried")?.toLongOrNull() ?: 0) > 30 * MINUTE) refresh(now)
            scope.launch { runCatching { check() }.onFailure { log.error("check: ${it::class.simpleName}") } }
            call.respond(sources())
        }
        get("/cash/paths/{x}/{y}") {
            val x = call.parameters["x"]?.toIntOrNull(); val y = call.parameters["y"]?.toIntOrNull()
            // The grid over Poland; anything else is not a question from the app.
            if (x == null || y == null || x !in 233..405 || y !in 1222..1375) return@get call.respond(HttpStatusCode.NotFound)
            call.respondGzip(tile(x, y))
        }
        get("/cash/malls/{id}") {
            val mall = call.parameters["id"]?.toLongOrNull()?.let { id -> malls().firstOrNull { it.id == id } } ?: return@get call.respond(HttpStatusCode.NotFound)
            call.respondGzip(plan(mall))
        }
        get("/cash/places") {
            val p = call.request.queryParameters
            val q = p["q"].orEmpty()
            if (q.trim().length < 2) return@get call.respond(emptyList<CashPlace>())
            runCatching { places(q, p["lat"]?.toDoubleOrNull(), p["lon"]?.toDoubleOrNull()) }
                .onSuccess { call.respond(it) }.onFailure { call.respond(HttpStatusCode.ServiceUnavailable) }
        }
    }

    /** Saved compressed, so most phones get it as it lies. */
    private suspend fun ApplicationCall.respondGzip(gz: ByteArray?) {
        if (gz == null) return respond(HttpStatusCode.ServiceUnavailable)
        if ("gzip" in request.headers[HttpHeaders.AcceptEncoding].orEmpty()) {
            response.header(HttpHeaders.ContentEncoding, "gzip")
            respondBytes(gz, ContentType.Application.Json)
        } else respondBytes(GZIPInputStream(gz.inputStream()).readBytes(), ContentType.Application.Json)
    }

    companion object {
        private const val MINUTE = 60_000L
        private const val HOUR = 60 * MINUTE
        private const val DAY = 24 * HOUR
        const val TARIFFS = "https://www.mbank.pl/pomoc/oplaty/interaktywna/ind/"

        fun open(tendDb: String): Cash = File(tendDb).absoluteFile.parentFile.let { Cash(CashDb(File(it, "cash.db").path), rulesFile = File(it, "cash-rules.json")) }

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
