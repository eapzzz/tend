package io.github.eapzzz.tend.home

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import io.github.eapzzz.tend.Tend
import io.github.eapzzz.tend.data.Secrets
import io.github.eapzzz.tend.widget.HomeWidget
import androidx.glance.appwidget.updateAll
import kotlin.math.roundToInt
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.transformLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import tend.core.TendJson
import tend.core.home.Act
import tend.core.home.Acts
import tend.core.home.Address
import tend.core.home.Found
import tend.core.home.Kind
import tend.core.home.Pick
import tend.core.home.Room
import tend.core.home.Thing
import tend.core.home.after
import tend.core.home.meets
import tend.core.wake.beds

/** Whether what the screen shows is the house as it is. LOCKED: the house no longer knows this phone. */
enum class Line { REACHING, LIVE, AWAY, LOCKED }

/** A house this phone has signed in to. [ways] are its addresses, best first. */
@Serializable
data class House(val name: String, val ways: List<String>)

/** A login under way: the password was right, a code from the authenticator is still missing. */
class Doorstep internal constructor(internal val base: String, internal val flow: String)

/** The house as the screens see it: the real one or the made-up one of the demo. */
interface HomeSource {
    /** Null until somebody signs in. */
    val house: StateFlow<House?>
    val line: StateFlow<Line>
    /** What is at hand, already as it will be once the house has done what was asked. */
    val things: StateFlow<Map<String, Thing>>
    val picks: StateFlow<List<Pick>>
    /** Asked for something and did not do it. */
    val silent: StateFlow<Set<String>>
    /** What went wrong just now, in words. */
    val trouble: SharedFlow<HomeError>

    fun keep(picks: List<Pick>)
    fun act(act: Act)
    /** Keeps the line open for as long as somebody looks. */
    suspend fun watch(): Nothing
    /** Everything in the house that can be kept at hand. */
    suspend fun search(): List<Found>
    /** Null when the phone is in; otherwise what [code] needs. */
    suspend fun signIn(ways: List<String>, name: String, password: String): Doorstep?
    suspend fun code(at: Doorstep, code: String)
    suspend fun signOut()
}

/**
 * The owner's Home Assistant, directly. The phone signs in like Home Assistant's own app, keeps only
 * the key it got (sealed), and holds one connection while a screen, the panel or a widget needs it.
 */
@OptIn(ExperimentalCoroutinesApi::class, kotlinx.coroutines.FlowPreview::class)
class HomeHub(private val app: Tend) : HomeSource {
    private val store = app.getSharedPreferences("home", Context.MODE_PRIVATE)
    private fun <T> stored(key: String, s: kotlinx.serialization.KSerializer<T>): T? = store.getString(key, null)?.let { runCatching { TendJson.decodeFromString(s, it) }.getOrNull() }

    private val _house = MutableStateFlow(stored("house", House.serializer()))
    override val house: StateFlow<House?> = _house
    private val _line = MutableStateFlow(Line.REACHING)
    override val line: StateFlow<Line> = _line
    private val _picks = MutableStateFlow(stored("picks", ListSerializer(Pick.serializer())).orEmpty())
    override val picks: StateFlow<List<Pick>> = _picks
    private val _silent = MutableStateFlow<Set<String>>(emptySet())
    override val silent: StateFlow<Set<String>> = _silent
    private val _trouble = MutableSharedFlow<HomeError>(extraBufferCapacity = 4)
    override val trouble: SharedFlow<HomeError> = _trouble

    /** As the house last said, and, for a few seconds, as it should be after a tap. */
    private val real = MutableStateFlow(stored("seen", ListSerializer(Thing.serializer())).orEmpty().associateBy { it.id })
    private val hoped = MutableStateFlow<Map<String, Thing>>(emptyMap())
    private val waits = HashMap<String, Job>()
    /** How a light was when it last shone: Home Assistant forgets while it is off, and the light comes back just so. */
    private val lit = HashMap<String, Map<String, JsonElement>>()
    private fun shown(real: Map<String, Thing>, hoped: Map<String, Thing>) = (if (Room.of(real) != null) Room.routines.associate { it.first.id to it.first } else emptyMap()) + real + hoped
    override val things: StateFlow<Map<String, Thing>> = combine(real, hoped, ::shown).stateIn(app.scope, SharingStarted.Eagerly, shown(real.value, emptyMap()))

    /** Followed although it is not at hand, by who asked: the alarm, the night and a sheet may ask at once. */
    private val also = MutableStateFlow<Map<String, Set<String>>>(emptyMap())
    fun also(who: String, ids: Set<String>) = also.update { if (ids.isEmpty()) it - who else it + (who to ids) }

    private val watchers = MutableStateFlow(0)
    private val link = MutableStateFlow<Hass.Link?>(null)
    private var access: Access? = null
    /** Counts logins, so a house that had locked this phone out is tried anew. */
    private val logins = MutableStateFlow(0)

    init {
        // A look away of a few seconds does not hang up.
        val wanted = watchers.map { it > 0 }.distinctUntilChanged().transformLatest { on -> if (!on) delay(6_000); emit(on) }.distinctUntilChanged()
        app.scope.launch { combine(wanted, _house.map { it != null }, logins) { w, h, n -> (w && h) to n }.distinctUntilChanged().collectLatest { (on, _) -> if (on) hold() } }
    }

    override suspend fun watch(): Nothing {
        watchers.update { it + 1 }
        try { awaitCancellation() } finally { watchers.update { it - 1 } }
    }

    // --- the line

    private fun networks(): Flow<Network?> = callbackFlow {
        val m = app.getSystemService(ConnectivityManager::class.java)
        if (m.activeNetwork == null) trySend(null)
        val c = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) { trySend(network) }
            override fun onLost(network: Network) { trySend(null) }
        }
        m.registerDefaultNetworkCallback(c)
        awaitClose { m.unregisterNetworkCallback(c) }
    }.conflate().distinctUntilChanged()

    private suspend fun hold() = try {
        networks().collectLatest {
            Hass.forget()
            var pause = 1_000L
            if (_line.value != Line.LOCKED) _line.value = Line.REACHING
            while (_line.value != Line.LOCKED) {
                try { live { pause = 1_000L } } catch (e: HomeError) { if (e.kind == "locked") { access = null; _line.value = Line.LOCKED; return@collectLatest } }
                _line.value = Line.AWAY
                delay(pause); pause = (pause * 2).coerceAtMost(15_000)
            }
        }
    } finally { link.value = null; if (_line.value != Line.LOCKED) _line.value = Line.REACHING; remember() }

    private suspend fun live(onOpen: () -> Unit) {
        val base = Hass.find(_house.value?.ways.orEmpty()) ?: return
        val open = try { Hass.open(base, token(base)) } catch (e: HomeError) {
            if (e.kind != "locked") throw e
            // The short key may have been taken back early; the long one decides.
            access = null; Hass.open(base, token(base))
        }
        try {
            coroutineScope {
                val reader = launch { open.listen() }
                launch { follow(open) { onOpen(); link.value = open; _line.value = Line.LIVE } }
                launch { runCatching { learn(open) } }
                // Kept along the way too: Android may end the process without a word.
                launch { real.debounce(4_000).collect { remember() } }
                reader.join()
                coroutineContext[Job]!!.children.forEach { it.cancel() }
            }
        } finally { link.value = null; open.close() }
    }

    private suspend fun token(base: String): String = (access?.takeIf { it.until - System.currentTimeMillis() > 60_000 } ?: Hass.again(base, Secrets.open(store.getString("key", null)).ifEmpty { throw HomeError("locked") }).also { access = it }).token

    /** Name and addresses, as the house itself knows them. */
    private suspend fun learn(l: Hass.Link) {
        val c = l.ask("get_config") as? JsonObject ?: return
        // Most houses have no address of their own network written down, but know it when asked. Without it near() would never be true.
        val inside = (l.table("network/url") as? JsonObject)?.text("internal")
        val h = _house.value ?: return
        save(h.copy(name = c.text("location_name")?.takeIf { it.isNotBlank() } ?: h.name, ways = (h.ways + listOfNotNull(c.text("external_url"), c.text("internal_url"), inside).map(Address::tidy)).filter(Address::safe).distinct().sortedBy { !it.startsWith("https") }))
    }

    private fun save(h: House) { _house.value = h; store.edit().putString("house", TendJson.encodeToString(House.serializer(), h)).apply() }

    private suspend fun follow(l: Hass.Link, onFirst: () -> Unit) {
        var last: Int? = null
        combine(_picks, also) { p, more -> p.map { it.id }.filterNot(Room::isRoutine).toSet() + Room.STATE + more.values.flatten() }.distinctUntilChanged().collect { ids ->
            var fresh = true
            val now = l.follow("subscribe_entities", "entity_ids" to JsonArray(ids.map(::JsonPrimitive))) { e ->
                take(tend.core.home.Flow.apply(if (fresh) emptyMap() else real.value, e))
                if (fresh) { fresh = false; onFirst() }
            }
            last?.let { l.drop(it) }
            last = now
        }
    }

    private fun take(next: Map<String, Thing>) {
        val was = real.value
        real.value = next
        next.values.forEach { t ->
            if (was[t.id] == t) return@forEach
            if (t.kind == Kind.LIGHT && t.on) lit[t.id] = t.attrs.filterKeys { it in LIT }
            hoped.value[t.id]?.let { if (t.meets(it)) settle(t.id) }
            _silent.update { it - t.id }
        }
    }

    private fun settle(id: String) { waits.remove(id)?.cancel(); hoped.update { it - id } }

    // --- asking

    override fun act(act: Act) {
        act.id?.let { id ->
            val now = things.value[id] ?: return@let
            val hope = (if (now.on) now else now.copy(attrs = JsonObject(now.attrs + lit[id].orEmpty()))).after(act)
            if (hope == now) return@let
            hoped.update { it + (id to hope) }
            waits.remove(id)?.cancel()
            waits[id] = app.scope.launch {
                delay(if (hope.kind == Kind.COVER) 30_000 else 6_000)
                waits.remove(id)
                if (real.value[id]?.on != hope.on) _silent.update { it + id }
                hoped.update { it - id }
            }
        }
        app.scope.launch { send(act).onFailure { e -> act.id?.let(::settle); _trouble.tryEmit(e as? HomeError ?: HomeError("unreachable")) } }
    }

    /** Waits for the line if it has to; a closed screen does not take back what was asked. */
    private suspend fun send(act: Act): Result<Unit> = coroutineScope {
        if (_line.value == Line.LOCKED) return@coroutineScope Result.failure(HomeError("locked"))
        val watching = launch { watch() }
        try {
            val l = withTimeoutOrNull(9_000) { link.first { it != null } } ?: return@coroutineScope Result.failure(HomeError("unreachable"))
            l.act(Room.of(real.value)?.hand(act) ?: act)
            Result.success(Unit)
        } catch (e: HomeError) { Result.failure(e) } finally { watching.cancel() }
    }

    /** A tap from outside the app, where what is shown may be hours old: what it means is decided by the house as it is now. */
    suspend fun tap(id: String): Boolean = coroutineScope {
        val watching = launch { watch() }
        try {
            withTimeoutOrNull(6_000) { link.first { it != null } } ?: return@coroutineScope false
            val act = if (Room.isRoutine(id)) Room.run(id) else Acts.tap(real.value[id] ?: return@coroutineScope false) ?: return@coroutineScope false
            val was = real.value[act.id]
            if (send(act).isFailure) return@coroutineScope false
            // Long enough for the lamp to answer, so the widget shows what came of it.
            if (was != null) withTimeoutOrNull(2_000) { real.first { it[act.id] != was } }
            true
        } finally { watching.cancel() }
    }

    /** One thing as the house says it is now; null while it says nothing. */
    fun now(id: String): Thing? = real.value[id].takeIf { _line.value == Line.LIVE }

    /** Sets a lamp without the screens' hurry; whether the house took it. */
    suspend fun set(act: Act): Boolean = send(act).isSuccess

    /** Whether the phone is in the same network as the house. */
    suspend fun near(): Boolean = Hass.find(_house.value?.ways.orEmpty().filter { Address.near(Address.host(it)) }) != null

    /** A question to the whole house, on a line of its own if there is none yet. */
    private suspend fun <T> online(ask: suspend (Hass.Link) -> T): T = coroutineScope {
        val watching = launch { watch() }
        try { ask(withTimeoutOrNull(10_000) { link.first { it != null } } ?: throw HomeError("unreachable")) } finally { watching.cancel() }
    }
    private suspend fun Hass.Link.states() = (ask("get_states") as? JsonArray).orEmpty().mapNotNull { e -> (e as? JsonObject)?.let { o -> Thing(o.text("entity_id") ?: return@mapNotNull null, o.text("state").orEmpty(), o.sub("attributes") ?: JsonObject(emptyMap())) } }
    /** A list some houses do not give to everybody. */
    private suspend fun Hass.Link.table(type: String) = runCatching { ask(type) }.getOrElse { if (it is CancellationException) throw it; null }

    /** Sensors that could tell whether somebody lies in bed, the likeliest first. */
    suspend fun beds(): List<Thing> = online { it.states().beds() }

    /** How full the battery of the device behind [id] is, in percent; null when it has none or does not say. */
    suspend fun battery(id: String): Int? = online { l ->
        val known = ((l.table("config/entity_registry/list_for_display") as? JsonObject)?.get("entities") as? JsonArray).orEmpty().mapNotNull { it as? JsonObject }
        val device = known.firstOrNull { it.text("ei") == id }?.text("di") ?: return@online null
        val its = known.filter { it.text("di") == device }.mapNotNullTo(HashSet()) { it.text("ei") }
        l.states().firstOrNull { it.id in its && it.domain == "sensor" && it.text("device_class") == "battery" }?.state?.toDoubleOrNull()?.roundToInt()
    }

    override suspend fun search(): List<Found> = online { l ->
        val states = l.states()
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) { Census.of(states, l.table("config/entity_registry/list_for_display") as? JsonObject, l.table("config/device_registry/list") as? JsonArray, l.table("config/area_registry/list") as? JsonArray) }
    }

    override fun keep(picks: List<Pick>) { _picks.value = picks; store.edit().putString("picks", TendJson.encodeToString(ListSerializer(Pick.serializer()), picks)).apply() }

    /** The last states of what is at hand, so the next look starts from something. Pictures carry keys and stay out. */
    private fun remember() {
        val ids = _picks.value.mapTo(HashSet()) { it.id } + Room.STATE
        if (_house.value != null) store.edit().putString("seen", TendJson.encodeToString(ListSerializer(Thing.serializer()), real.value.values.filter { it.id in ids }.map { t -> t.copy(attrs = JsonObject(t.attrs.filterKeys { "picture" !in it })) })).apply()
        app.scope.launch { HomeWidget().updateAll(app) }
    }

    // --- coming in and leaving

    override suspend fun signIn(ways: List<String>, name: String, password: String): Doorstep? {
        if (ways.isEmpty()) throw HomeError("address")
        val base = Hass.find(ways) ?: throw HomeError("unreachable")
        val flow = Hass.knock(base)
        val code = Hass.enter(base, flow, mapOf("username" to name, "password" to password)) ?: return Doorstep(base, flow)
        inside(base, code)
        return null
    }

    override suspend fun code(at: Doorstep, code: String) = inside(at.base, Hass.enter(at.base, at.flow, mapOf("code" to code)) ?: throw HomeError("code"))

    private suspend fun inside(base: String, code: String) {
        val key = Hass.first(base, code)
        access = key
        store.edit().putString("key", Secrets.seal(key.refresh ?: throw HomeError("address"))).apply()
        _line.value = Line.REACHING
        save(House(_house.value?.name ?: "Dom", (listOf(base) + _house.value?.ways.orEmpty()).distinct().sortedBy { !it.startsWith("https") }))
        logins.update { it + 1 }
    }

    override suspend fun signOut() {
        val key = Secrets.open(store.getString("key", null))
        val ways = _house.value?.ways.orEmpty()
        store.edit().clear().apply()
        access = null; _house.value = null; _picks.value = emptyList(); real.value = emptyMap(); hoped.value = emptyMap(); _silent.value = emptySet(); _line.value = Line.REACHING
        if (key.isNotEmpty()) app.scope.launch { Hass.find(ways)?.let { Hass.revoke(it, key) } }
    }

    private companion object { val LIT = setOf("brightness", "rgb_color", "color_mode", "color_temp_kelvin") }

    // --- copies: what is at hand, never the key or the address

    fun kept(): JsonElement = TendJson.encodeToJsonElement(ListSerializer(Pick.serializer()), _picks.value)
    fun take(copy: JsonElement) { runCatching { TendJson.decodeFromJsonElement(ListSerializer(Pick.serializer()), copy) }.getOrNull()?.ifEmpty { null }?.let(::keep) }
}

/** What of a whole Home Assistant a person could want under the thumb, and where it stands. */
internal object Census {
    private val TELLING = setOf("temperature", "humidity", "door", "garage_door", "window", "opening", "motion", "occupancy", "presence", "power", "moisture", "smoke")

    fun of(states: List<Thing>, registry: JsonObject?, devices: JsonArray?, areas: JsonArray?): List<Found> {
        fun rows(a: JsonElement?) = (a as? JsonArray).orEmpty().mapNotNull { it as? JsonObject }
        val area = rows(areas).associate { it.text("area_id") to it.text("name") }
        val place = rows(devices).associate { it.text("id") to it.text("area_id") }
        val known = rows(registry?.get("entities")).associateBy { it.text("ei") }
        val remotes = known.values.filter { it.text("ei").orEmpty().startsWith("remote.") }.associate { it.text("di") to it.text("ei") }
        val routines = if (Room.of(states.associateBy { it.id }) != null) Room.routines.map { Found(it.first, null) } else emptyList()
        return routines + states.filter { t ->
            val r = known[t.id]
            t.kind != null && t.id != Room.STATE && r?.get("ec") == null && r?.text("hb") != "true" && (t.kind != Kind.SENSOR || t.text("device_class") in TELLING)
        }.map { t ->
            val r = known[t.id]
            Found(t, area[r?.text("ai") ?: place[r?.text("di")]], if (t.kind == Kind.MEDIA) r?.text("di")?.let(remotes::get) else null)
        }.sortedWith(compareBy({ it.area == null }, { it.area }, { it.thing.kind }, { it.thing.name.lowercase() }))
    }
}
