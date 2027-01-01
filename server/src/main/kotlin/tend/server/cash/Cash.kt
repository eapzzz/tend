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
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.slf4j.LoggerFactory
import tend.core.TendJson
import tend.core.cash.CashFeed
import tend.core.cash.CashMall
import tend.core.cash.CashPlace
import tend.core.cash.CashRules
import tend.core.cash.Collector
import tend.core.cash.Overpass
import tend.core.cash.Web

class HttpWeb : Web {
    private val http = HttpClient(CIO) { engine { requestTimeout = 200_000 } }

    private fun check(r: HttpResponse) { if (!r.status.isSuccess()) error("HTTP ${r.status.value}") }
    override suspend fun page(url: String): String = http.get(url) { header(HttpHeaders.UserAgent, Web.AGENT) }.also(::check).bodyAsText()
    override suspend fun <T> overpass(query: String, read: (InputStream) -> T): T {
        val res = http.submitForm(Overpass.URL, parameters { append("data", query) }) { header(HttpHeaders.UserAgent, Web.AGENT) }.also(::check)
        return withContext(Dispatchers.IO) { res.bodyAsChannel().toInputStream().use(read) }
    }
}

/** The [Collector]'s lists served as numbered changes, with footpaths, plans of malls and place search for the same screen. */
class Cash(private val db: CashDb, web: Web = HttpWeb(), rulesFile: File? = null) {
    private val log = LoggerFactory.getLogger("cash")
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val lists = Collector(db, web, rulesFile, log = log::warn) { all, now ->
        val done = db.apply(all, now)
        log.info("machines: ${done.added} new, ${done.changed} changed, ${done.gone} gone, ${all.count { it.byAddress }} placed by address, ${all.count { it.apart != null }} in doubt")
    }

    suspend fun refresh(now: Long = System.currentTimeMillis()) = lists.refresh(now)
    suspend fun check(now: Long = System.currentTimeMillis(), pause: Long = 250) = lists.check(now, pause)
    fun rules(): CashRules = lists.rules()

    /** Asked in the last two weeks? A server nobody uses for this leaves the sources alone. */
    private fun wanted(now: Long) = now - (db.get("asked")?.toLongOrNull() ?: 0) < 14 * DAY

    /** A day has passed, or a server from before the malls has never looked for them. */
    internal fun due(now: Long) = wanted(now) && (now - lists.tried > 23 * HOUR || db.get("source:malls") == null)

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
            if (!lists.busy && now - lists.tried > 10 * MINUTE) scope.launch { runCatching { refresh(); check() } }
            return CashFeed(status = "loading", sources = lists.sources(), rules = rules())
        }
        // A number this file never gave out comes from an earlier one: start over.
        val from = if (since in db.start..db.seq()) since else 0
        val page = db.page(from, limit)
        val (shown, hidden) = page.points.partition { atms || it.deposit }
        return CashFeed(points = shown, gone = page.gone + if (from == 0L) emptyList() else hidden.map { it.id }, seq = page.seq, hasMore = page.hasMore, full = from == 0L, sources = lists.sources(), rules = rules(), malls = if (page.hasMore) emptyList() else lists.malls())
    }

    /** Gzipped JSON of a footpath tile; null when OpenStreetMap does not answer and nothing is saved. */
    suspend fun tile(x: Int, y: Int, now: Long = System.currentTimeMillis()): ByteArray? {
        val saved = db.tile(x, y)
        if (saved != null) {
            if (now - saved.first > 45 * DAY) scope.launch { runCatching { cut(x, y) } }
            return saved.second
        }
        return runCatching { cut(x, y) }.recoverCatching { delay(3_000); cut(x, y) }.onFailure { log.warn("paths: ${it::class.simpleName} ${it.message?.take(80).orEmpty()}") }.getOrNull()
    }

    private suspend fun cut(x: Int, y: Int): ByteArray = lists.asking.withLock {
        db.tile(x, y)?.takeIf { System.currentTimeMillis() - it.first < DAY }?.let { return it.second }
        gzip(TendJson.encodeToString(lists.walk(x, y))).also { db.setTile(x, y, System.currentTimeMillis(), it) }
    }

    private fun gzip(text: String) = ByteArrayOutputStream().also { out -> GZIPOutputStream(out).use { it.write(text.encodeToByteArray()) } }.toByteArray()

    /** Gzipped plan of a mall's inside; null when OpenStreetMap does not answer and nothing is saved. */
    suspend fun plan(mall: CashMall, now: Long = System.currentTimeMillis()): ByteArray? {
        val saved = db.plan(mall.id)
        if (saved != null) {
            if (now - saved.first > 14 * DAY) scope.launch { runCatching { draw(mall) } }
            return saved.second
        }
        return runCatching { draw(mall) }.recoverCatching { delay(3_000); draw(mall) }.onFailure { log.warn("plan: ${it::class.simpleName} ${it.message?.take(80).orEmpty()}") }.getOrNull()
    }

    private suspend fun draw(mall: CashMall): ByteArray = lists.asking.withLock {
        db.plan(mall.id)?.takeIf { System.currentTimeMillis() - it.first < DAY }?.let { return it.second }
        gzip(TendJson.encodeToString(lists.plan(mall))).also { db.setPlan(mall.id, System.currentTimeMillis(), it) }
    }

    fun routes(route: Route) = with(route) {
        get("/cash") {
            val p = call.request.queryParameters
            call.respond(feed(p["since"]?.toLongOrNull() ?: 0, (p["limit"]?.toIntOrNull() ?: 2_000).coerceIn(1, 3_000), atms = p["atms"] == "1"))
        }
        // The owner's button. The sources are strangers' servers, so not more than every half hour.
        post("/cash/refresh") {
            val now = System.currentTimeMillis()
            if (!lists.busy && now - lists.tried > 30 * MINUTE) refresh(now)
            scope.launch { runCatching { check() }.onFailure { log.error("check: ${it::class.simpleName}") } }
            call.respond(lists.sources())
        }
        get("/cash/paths/{x}/{y}") {
            val x = call.parameters["x"]?.toIntOrNull(); val y = call.parameters["y"]?.toIntOrNull()
            // The grid over Poland; anything else is not a question from the app.
            if (x == null || y == null || x !in 233..405 || y !in 1222..1375) return@get call.respond(HttpStatusCode.NotFound)
            call.respondGzip(tile(x, y))
        }
        get("/cash/malls/{id}") {
            val mall = call.parameters["id"]?.toLongOrNull()?.let { id -> lists.malls().firstOrNull { it.id == id } } ?: return@get call.respond(HttpStatusCode.NotFound)
            call.respondGzip(plan(mall))
        }
        get("/cash/places") {
            val p = call.request.queryParameters
            val q = p["q"].orEmpty()
            if (q.trim().length < 2) return@get call.respond(emptyList<CashPlace>())
            runCatching { lists.places(q, p["lat"]?.toDoubleOrNull(), p["lon"]?.toDoubleOrNull()) }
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

        fun open(tendDb: String): Cash = File(tendDb).absoluteFile.parentFile.let { Cash(CashDb(File(it, "cash.db").path), rulesFile = File(it, "cash-rules.json")) }
    }
}
