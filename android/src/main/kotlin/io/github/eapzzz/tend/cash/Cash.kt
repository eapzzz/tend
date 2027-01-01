package io.github.eapzzz.tend.cash

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import io.github.eapzzz.tend.Tend
import java.io.IOException
import java.io.File
import java.net.URLEncoder
import java.util.concurrent.TimeUnit
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.JsonElement
import tend.core.TendJson
import tend.core.cash.CashBank
import tend.core.cash.CashFeed
import tend.core.cash.CashMall
import tend.core.cash.CashPlace
import tend.core.cash.CashPoint
import tend.core.cash.CashRules
import tend.core.cash.CashSource
import tend.core.cash.Collector
import tend.core.cash.MallPlan
import tend.core.cash.MallWalk
import tend.core.cash.WalkTile
import tend.core.cash.metres

/** One account the owner pays into. */
@Serializable
data class Own(val bank: String = "mbank", val account: String = "mozliwosci")

@Serializable
data class CashChoice(
    val mine: List<Own> = listOf(Own()),
    val active: Int = 0,
    /** Also machines the bank's documents say nothing about. */
    val unsure: Boolean = false,
    /** Also machines that give cash. */
    val atms: Boolean = false,
    /** The map leans and its buildings stand up. */
    val tilted: Boolean = false,
    /** Inside a mall only by lift. */
    val lifts: Boolean = false,
) {
    val now get() = mine.getOrNull(active) ?: mine.firstOrNull() ?: Own()
}

@Serializable
private data class CashKept(val choice: CashChoice, val marks: List<Mark> = emptyList())

/** The last answer, only for the line on the tile in Więcej. */
@Serializable
data class CashGlance(val minutes: Int, val exact: Boolean, val free: Boolean, val at: Long)

data class CashStatus(val running: Boolean = false, val error: String? = null, val at: Long? = null)

/** Everything the Wpłatomaty mini-app keeps: machines, rules, the owner's marks, footpaths. Created on first use. */
class Cash(private val app: Tend) {
    private val prefs = app.getSharedPreferences("cash", Context.MODE_PRIVATE)
    private val dao by lazy { CashDatabase.open(app).dao() }
    private val syncing = Mutex()
    private val marking = Mutex()

    val marks: Flow<Map<String, Mark>> by lazy { dao.marks().map { list -> list.associateBy { it.id } } }

    /** Without a server the phone asks the banks, the map and the register itself. */
    private val alone get() = app.settings.server.value == null
    private val collector by lazy { Collector(Notes(File(app.noBackupFilesDir, "cash")), PhoneWeb()) { all, _ -> arrived(all) } }
    /** The place the owner looks at, for what the phone asks about on its own. */
    @Volatile private var looking: Pair<Double, Double>? = null
    private val where get() = looking ?: savedArea()

    /** As the lists have them. */
    private val _points = MutableStateFlow<List<CashPoint>?>(null)
    /** The same with the owner's corrections of places; null until the first read of the database. */
    val points: StateFlow<List<CashPoint>?> by lazy {
        combine(_points, marks.map { m -> m.filterValues { it.lat != null } }.distinctUntilChanged()) { points, moved -> if (moved.isEmpty()) points else points?.map { it.put(moved[it.id]) } }
            .stateIn(app.scope, SharingStarted.Eagerly, null)
    }
    private val _rules = MutableStateFlow(CashRules())
    val rules: StateFlow<CashRules> = _rules
    private val _sources = MutableStateFlow<List<CashSource>>(emptyList())
    val sources: StateFlow<List<CashSource>> = _sources
    private val _malls = MutableStateFlow<List<CashMall>>(emptyList())
    /** Malls whose inside somebody mapped. */
    val malls: StateFlow<List<CashMall>> = _malls
    private val _choice = MutableStateFlow(read<CashChoice>("choice") ?: CashChoice())
    val choice: StateFlow<CashChoice> = _choice
    val status = MutableStateFlow(CashStatus(at = prefs.getLong("synced", 0).takeIf { it > 0 }))

    private inline fun <reified T> read(key: String): T? = prefs.getString(key, null)?.let { runCatching { TendJson.decodeFromString<T>(it) }.getOrNull() }
    private inline fun <reified T> write(key: String, value: T) = prefs.edit().putString(key, TendJson.encodeToString(value)).apply()

    /** What the phone already has, then what is new. Safe to call each time the screen opens. */
    fun open() {
        prefs.edit().putLong("opened", System.currentTimeMillis()).apply()
        app.scope.launch {
            load()
            if (alone) gatherIfDue()
            else if (System.currentTimeMillis() - (status.value.at ?: 0) > 6 * HOUR || _points.value.isNullOrEmpty() || _malls.value.isEmpty() || !prefs.contains(SEQ)) sync()
        }
        WorkManager.getInstance(app).enqueueUniquePeriodicWork(
            WORK, ExistingPeriodicWorkPolicy.UPDATE,
            PeriodicWorkRequestBuilder<CashWorker>(24, TimeUnit.HOURS)
                // A server sends what changed; without one it is a megabyte of whole lists.
                .setConstraints(Constraints.Builder().setRequiredNetworkType(if (alone) NetworkType.UNMETERED else NetworkType.CONNECTED).setRequiresBatteryNotLow(true).build()).build(),
        )
    }

    private suspend fun gatherIfDue() { if (_points.value.isNullOrEmpty() || withContext(Dispatchers.IO) { collector.due(where) }) sync() }

    /** The owner looks at another place; the phone may not know its shops and malls yet. */
    fun look(lat: Double, lon: Double) {
        looking = lat to lon
        if (alone) app.scope.launch { load(); gatherIfDue() }
    }

    private suspend fun load() {
        if (_points.value != null) return
        withContext(Dispatchers.IO) {
            read<CashRules>("rules")?.let { _rules.value = it }
            read<List<CashSource>>("sources")?.let { _sources.value = it }
            read<List<CashMall>>("malls")?.let { _malls.value = it }
            _points.value = dao.points().map { it.point() }
        }
    }

    /** Opened in the last two weeks; otherwise the daily job is not worth a megabyte. */
    fun inUse() = System.currentTimeMillis() - prefs.getLong("opened", 0) < 14 * 24 * HOUR

    /** Brings the newest lists: from the server, else from where the server would take them. [ask]: the owner wants it now. */
    suspend fun sync(ask: Boolean = false): Boolean = syncing.withLock {
        load()
        status.value = status.value.copy(running = true, error = null)
        val own = alone
        val result = runCatching { if (own) gather(ask) else fetch(ask) }
        val at = if (own) withContext(Dispatchers.IO) { collector.latest } else if (result.isSuccess) System.currentTimeMillis() else status.value.at
        prefs.edit().putLong("synced", at ?: 0).apply()
        status.value = CashStatus(at = at, error = result.exceptionOrNull()?.let { if (it is CancellationException) null else reason(it) })
        result.isSuccess
    }

    private suspend fun gather(ask: Boolean) = withContext(Dispatchers.Default) {
        // A server connected later starts with its whole list.
        prefs.edit().remove(SEQ).apply()
        val came = collector.gather(where, ask)
        facts()
        if (!came) throw IOException("Listy banków się nie pobrały. Sprawdź internet.")
    }

    /** A list the phone has put together; at first it comes twice, the second time with what the map knows. */
    private suspend fun arrived(all: List<CashPoint>) {
        // Rules go first: without them no machine has a price.
        facts()
        withContext(Dispatchers.IO) { dao.apply(true, all.map { it.row() }, emptyList()) }
        _points.value = all
    }

    private fun facts() {
        _rules.value = collector.rules().also { write("rules", it) }
        _sources.value = collector.sources().also { write("sources", it) }
        _malls.value = collector.malls().also { write("malls", it) }
    }

    /** Asks the server for changes since the last time. [ask] first makes it look at the sources again. */
    private suspend fun fetch(ask: Boolean) {
        if (ask) request("/api/cash/refresh", "{}")
        var since = prefs.getLong(SEQ, 0)
        var full = false
        val rows = ArrayList<PointRow>(); val gone = ArrayList<String>()
        var last: CashFeed
        do {
            last = page(since)
            full = full || last.full
            last.points.mapTo(rows) { it.row() }; gone += last.gone
            since = last.seq
        } while (last.hasMore)
        // A server that lost a source must not take machines this phone still knows.
        val shrunk = full && rows.size < _points.value.orEmpty().size * 0.7 && last.sources.any { it.status == "none" }
        if (!shrunk) {
            withContext(Dispatchers.IO) { dao.apply(full, rows, gone) }
            prefs.edit().putLong(SEQ, since).apply()
            if (full || rows.isNotEmpty() || gone.isNotEmpty()) _points.value = withContext(Dispatchers.IO) { dao.points().map { it.point() } }
        }
        _rules.value = last.rules; write("rules", last.rules)
        _sources.value = last.sources; write("sources", last.sources)
        // None: a server that has not loaded them yet, or an older one.
        if (last.malls.isNotEmpty()) { _malls.value = last.malls; write("malls", last.malls) }
    }

    /** The very first question makes the server collect the lists, which takes it some ten seconds. */
    private suspend fun page(since: Long): CashFeed {
        repeat(12) {
            val feed = TendJson.decodeFromString(CashFeed.serializer(), request("/api/cash?since=$since&atms=1"))
            if (feed.status != "loading") return feed
            delay(5_000)
        }
        throw IllegalStateException("Serwer dopiero zbiera listę wpłatomatów. Spróbuj za parę minut.")
    }

    private fun reason(e: Throwable) = when {
        "404" in e.message.orEmpty() -> "Twój serwer Tend nie zna jeszcze wpłatomatów. Trzeba go zaktualizować."
        // SyncClient throws plain ones with a text for the owner; the network throws its own kinds, in English.
        e is IOException && e.javaClass != IOException::class.java -> "Brak połączenia z serwerem"
        e is IOException || e is IllegalStateException -> e.message ?: "Nie udało się odświeżyć listy"
        else -> "Nie udało się odświeżyć listy"
    }

    private suspend fun request(path: String, json: String? = null): String = runInterruptible(Dispatchers.IO) { app.sync.ask(path, json) }

    fun choose(change: (CashChoice) -> CashChoice) { _choice.value = change(_choice.value); write("choice", _choice.value) }

    // --- the owner's marks

    fun mark(id: String, change: (Mark) -> Mark) {
        // One at a time: a note saves on every letter.
        app.scope.launch {
            marking.withLock {
                val next = change(dao.mark(id) ?: Mark(id))
                if (next.empty) dao.forget(id) else dao.save(next)
            }
        }
    }

    fun favourite(point: CashPoint, on: Boolean) = mark(point.id) { it.copy(favourite = on, known = if (on) TendJson.encodeToString(point) else null) }

    /** Machines standing together move together; null puts them back where the lists say. [level] is the floor of a mall. */
    fun place(points: List<CashPoint>, at: Pair<Double, Double>?, level: Int? = null) = points.forEach { p -> mark(p.id) { it.copy(lat = at?.first, lon = at?.second, level = level) } }

    /** Opened its details: goes to the recent ones, and a favourite's changes count as noticed. */
    fun seen(point: CashPoint) = mark(point.id) { it.copy(seenAt = System.currentTimeMillis(), known = if (it.favourite) TendJson.encodeToString(point) else null) }

    /** What a copy takes from here: the accounts and the owner's marks. */
    suspend fun keep(): JsonElement = TendJson.encodeToJsonElement(CashKept.serializer(), CashKept(_choice.value, dao.marks().first()))
    suspend fun take(kept: JsonElement) {
        val k = runCatching { TendJson.decodeFromJsonElement(CashKept.serializer(), kept) }.getOrNull() ?: return
        choose { k.choice }
        marking.withLock { k.marks.forEach { dao.save(it) } }
    }

    // --- footpaths and places

    /** The last few of something large, by key. */
    private class Recent<K, V>(private val room: Int) : LinkedHashMap<K, V>(8, 0.75f, true) { override fun removeEldestEntry(eldest: MutableMap.MutableEntry<K, V>?) = size > room }
    private val tiles = Recent<Pair<Int, Int>, WalkTile>(9)
    private val plans = Recent<Long, MallWalk>(2)

    /** A tile of a city centre takes some memory to read, so without a server one after another. */
    private val cutting = Mutex()

    /** Footpaths of one map tile from memory, the phone's storage, the server or OpenStreetMap; null when none has them. */
    suspend fun tile(x: Int, y: Int): WalkTile? = kept(
        tiles, x to y, "cash-paths/$x-$y.gz", 60, { if (alone) cutting.withLock { TendJson.encodeToString(WalkTile.serializer(), collector.walk(x, y)) } else request("/api/cash/paths/$x/$y") },
    ) { TendJson.decodeFromString(WalkTile.serializer(), it) }

    /** The inside of a mall, ready to walk in; the same way. */
    suspend fun inside(mall: CashMall): MallWalk? = kept(
        plans, mall.id, "cash-malls/${mall.id}.gz", 14, { if (alone) TendJson.encodeToString(MallPlan.serializer(), collector.plan(mall)) else request("/api/cash/malls/${mall.id}") },
    ) {
        val plan = TendJson.decodeFromString(MallPlan.serializer(), it)
        require(plan.id == mall.id && plan.usable())
        MallWalk(plan)
    }

    private suspend fun <K, V : Any> kept(memory: MutableMap<K, V>, key: K, name: String, days: Int, load: suspend () -> String, read: (String) -> V): V? {
        synchronized(memory) { memory[key] }?.let { return it }
        val file = File(app.cacheDir, name)
        val saved = withContext(Dispatchers.IO) { if (file.exists()) runCatching { GZIPInputStream(file.inputStream()).use { it.readBytes().decodeToString() } }.getOrNull() else null }
        val fresh = saved != null && System.currentTimeMillis() - file.lastModified() < days * 24 * HOUR
        suspend fun decode(text: String): V? = withContext(Dispatchers.Default) {
            try { read(text) } catch (e: CancellationException) { throw e } catch (_: Exception) { null }
        }
        fun keep(value: V): V = value.also { synchronized(memory) { memory[key] = it } }
        if (fresh && saved != null) decode(saved)?.let { return keep(it) }
        val text = try { load() } catch (e: CancellationException) { throw e } catch (_: Exception) { null }
        val result = text?.let { decode(it) }
        if (result == null || text == null) return if (!fresh && saved != null) decode(saved)?.let { keep(it) } else null
        // Do not lose a working plan to a partial download or a full disk.
        withContext(Dispatchers.IO) {
            try {
                file.parentFile?.mkdirs()
                val tmp = File.createTempFile("map", ".gz", file.parentFile)
                try {
                    GZIPOutputStream(tmp.outputStream()).use { it.write(text.encodeToByteArray()) }
                    tmp.renameTo(file)
                } finally { tmp.delete() }
            } catch (_: IOException) { /* The decoded map can still be used. */ }
        }
        return keep(result)
    }

    /** Streets and places. The area is rounded here already, so the exact position never leaves the phone. */
    suspend fun places(q: String, lat: Double?, lon: Double?): List<CashPlace> {
        if (alone) return collector.places(q, lat, lon)
        fun tenth(v: Double) = Math.round(v * 10) / 10.0
        val near = if (lat != null && lon != null) "&lat=${tenth(lat)}&lon=${tenth(lon)}" else ""
        return TendJson.decodeFromString(ListSerializer(CashPlace.serializer()), request("/api/cash/places?q=${URLEncoder.encode(q, "UTF-8")}$near"))
    }

    // --- small things for the next time

    var glance: CashGlance?
        get() = read("glance")
        set(v) { if (v != null) write("glance", v) }

    /** Where the map starts before the phone knows where it is: a rounded area, always overwritten. */
    var area: Pair<Double, Double>
        get() = savedArea() ?: (52.23 to 21.01)
        set(v) {
            fun r(d: Double) = Math.round(d * 100) / 100.0
            prefs.edit().putString("area", "${r(v.first)},${r(v.second)}").apply()
            look(v.first, v.second)
        }

    private fun savedArea() = prefs.getString("area", null)?.split(",")?.mapNotNull { it.toDoubleOrNull() }?.takeIf { it.size == 2 }?.let { it[0] to it[1] }

    companion object {
        private const val HOUR = 3_600_000L
        const val WORK = "cash-daily"
        /** Not "seq", which older versions used: they never got the ATMs, so the list has to come whole once. */
        private const val SEQ = "seq-atms"

        /** For the tile: reads one small preference, never the database. */
        fun glance(context: Context): CashGlance? = context.getSharedPreferences("cash", Context.MODE_PRIVATE).getString("glance", null)
            ?.let { runCatching { TendJson.decodeFromString<CashGlance>(it) }.getOrNull() }
    }
}

/** Far from the correction it is another place: the operator has moved the machine since. */
private fun CashPoint.put(m: Mark?) = if (m?.lat == null || m.lon == null || metres(lat, lon, m.lat, m.lon) > 3_000) this else copy(lat = m.lat, lon = m.lon, byAddress = false, apart = null)

/** The chosen bank, when the rules know it. */
fun CashRules.bank(own: Own): CashBank? = banks.firstOrNull { it.id == own.bank } ?: banks.firstOrNull()

class CashWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val cash = (applicationContext as Tend).cash
        if (!cash.inUse()) { WorkManager.getInstance(applicationContext).cancelUniqueWork(Cash.WORK); return Result.success() }
        return if (cash.sync()) Result.success() else Result.retry()
    }
}
