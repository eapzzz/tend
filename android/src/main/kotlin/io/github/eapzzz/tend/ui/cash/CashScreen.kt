@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package io.github.eapzzz.tend.ui.cash

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Bitmap
import android.location.LocationManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.PredictiveBackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.produceState
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.flowWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import io.github.eapzzz.tend.cash.Where
import io.github.eapzzz.tend.ui.BigButton
import io.github.eapzzz.tend.ui.CardGroup
import io.github.eapzzz.tend.ui.CardRow
import io.github.eapzzz.tend.ui.Dates
import io.github.eapzzz.tend.ui.EmptyState
import io.github.eapzzz.tend.ui.Glyph
import io.github.eapzzz.tend.ui.Hue
import io.github.eapzzz.tend.ui.LocalUi
import io.github.eapzzz.tend.ui.Motion
import io.github.eapzzz.tend.ui.Pill
import io.github.eapzzz.tend.ui.PrimaryButton
import io.github.eapzzz.tend.ui.Tok
import io.github.eapzzz.tend.ui.Tones
import io.github.eapzzz.tend.ui.Ty
import io.github.eapzzz.tend.ui.draft
import io.github.eapzzz.tend.ui.grownTitle
import io.github.eapzzz.tend.ui.mini.MiniHome
import io.github.eapzzz.tend.ui.mini.MiniNav
import io.github.eapzzz.tend.ui.mini.MiniSheet
import io.github.eapzzz.tend.ui.mini.MiniSheetState
import io.github.eapzzz.tend.ui.mini.Rest
import io.github.eapzzz.tend.ui.reducedMotion
import io.github.eapzzz.tend.ui.rememberHaptics
import io.github.eapzzz.tend.ui.segment
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import tend.core.Pl
import tend.core.cash.CashFilter
import tend.core.cash.CashMall
import tend.core.cash.CashPlace
import tend.core.cash.Offer
import tend.core.cash.Op
import tend.core.cash.metres
import tend.core.cash.reason

/** May the phone say where it is, and how well. */
private enum class Access { NONE, OFF, COARSE, FINE }

private fun access(context: Context) = when {
    !Where.allowed(context) -> Access.NONE
    !Where.on(context) -> Access.OFF
    !Where.precise(context) -> Access.COARSE
    else -> Access.FINE
}

/** What the sheet has to say before there is a list to show. */
private enum class Stage { LOADING, NO_SERVER, FAILED, WHERE, SEEKING, EMPTY, READY }

/**
 * Wpłatomaty: the map under everything, the answer on a sheet. The map moves on its own only
 * once, to show the first answer; after that only the owner moves it, or asks for it.
 */
@Composable
internal fun CashScreen(nav: MiniNav) {
    val ui = LocalUi.current
    val context = LocalContext.current
    val density = LocalDensity.current
    val haptics = rememberHaptics()
    val calm = reducedMotion()
    val cash = ui.app.cash
    val scope = rememberCoroutineScope()
    val state = remember { CashState(cash, scope) }
    LaunchedEffect(Unit) { cash.open() }

    val points by cash.points.collectAsStateWithLifecycle()
    val rules by cash.rules.collectAsStateWithLifecycle()
    val sources by cash.sources.collectAsStateWithLifecycle()
    val choice by cash.choice.collectAsStateWithLifecycle()
    val status by cash.status.collectAsStateWithLifecycle()
    val server by ui.app.settings.server.collectAsStateWithLifecycle()
    val answer by state.answer.collectAsStateWithLifecycle()
    val spots by state.spots.collectAsStateWithLifecycle()
    val marks by state.marks.collectAsStateWithLifecycle()
    val origin by state.origin.collectAsStateWithLifecycle()
    val fix by state.fix.collectAsStateWithLifecycle()
    val around by state.around.collectAsStateWithLifecycle()
    val towards by state.towards.collectAsStateWithLifecycle()
    val picked by state.picked.collectAsStateWithLifecycle()
    val filter by state.filter.collectAsStateWithLifecycle()
    val order by state.order.collectAsStateWithLifecycle()
    val amount by state.amount.collectAsStateWithLifecycle()
    val malls by cash.malls.collectAsStateWithLifecycle()
    val changes by state.changes.collectAsStateWithLifecycle(emptyList())

    // --- where the owner is, only while this screen is in front
    var access by remember { mutableStateOf(access(context)) }
    LifecycleResumeEffect(Unit) {
        access = access(context)
        // The switch in the notification shade does not pause the screen.
        val switched = object : BroadcastReceiver() { override fun onReceive(c: Context, i: Intent) { access = access(context) } }
        context.registerReceiver(switched, IntentFilter(LocationManager.MODE_CHANGED_ACTION), Context.RECEIVER_NOT_EXPORTED)
        onPauseOrDispose { context.unregisterReceiver(switched) }
    }
    var askedAt by remember { mutableLongStateOf(0L) }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        access = access(context)
        // Android answers at once, without a dialog, when it was refused for good; then only its settings help.
        if (System.currentTimeMillis() - askedAt < 400 && (access == Access.NONE || access == Access.COARSE)) context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null)))
    }
    fun askWhere() {
        if (access == Access.OFF) context.startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
        else { askedAt = System.currentTimeMillis(); ask.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)) }
    }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(access) {
        if (access == Access.NONE) state.fix.value = null
        else lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) { Where.fixes(context).collect { f -> if (state.fix.value == null) cash.area = f.lat to f.lon; state.fix.value = f } }
    }
    val heading = remember(fix != null) { if (fix == null) emptyFlow() else Where.heading(context).flowWithLifecycle(lifecycle) }

    // --- layout numbers
    val bar = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val foot = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val sheet = remember { MiniSheetState(Rest.HALF) }
    val control = remember { MapControl() }
    val list = rememberLazyListState()
    var searching by remember { mutableStateOf(false) }
    var settings by remember { mutableStateOf(false) }
    var pricing by remember { mutableStateOf(false) }
    /** The machine being put in its right place. */
    var placing by remember { mutableStateOf<Offer?>(null) }

    /** The flight along a walk, while it lasts. */
    var flying by remember { mutableStateOf<Job?>(null) }
    /** The mall the owner looks into. */
    var visiting by remember { mutableStateOf<Visit?>(null) }

    // Most answers come within a blink; words about waiting would only flash.
    var late by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { delay(900); late = true }

    val shown = remember(picked, answer, spots, marks, amount, points) { picked?.let(state::offerFor) }
    /** The machine the map draws the walk to: the open one, else the recommended one. */
    val aim = shown ?: answer.best
    /** The mall around that machine; the last one stays until the next is known. */
    val room by produceState<CashState.Room?>(null, aim?.point?.let { Triple(it.id, it.lat, it.lon) }, malls, aim?.point?.id?.let { marks[it]?.level }, answer.routed, origin, choice.lifts) {
        val p = aim?.point
        if (value?.id != p?.id) value = null
        value = p?.let { state.room(it) }
    }

    fun edges() {
        control.top = with(density) { (bar + 116.dp).roundToPx() }
        // Behind a full sheet nobody sees the map; it is framed for the middle position.
        control.bottom = (sheet.room - sheet.stop(if (sheet.rest == Rest.PEEK) Rest.PEEK else Rest.HALF)).toInt()
    }
    fun pick(id: String) { flying?.cancel(); haptics.tick(); state.picked.value = id; if (sheet.rest != Rest.HALF) sheet.go(Rest.HALF) }
    fun unpick() { flying?.cancel(); state.picked.value = null }
    fun lookAround(p: CashPlace) { flying?.cancel(); state.picked.value = null; state.towards.value = null; state.around.value = p; sheet.go(Rest.HALF) }
    fun go(o: Offer) { if (!context.navigate(o.point)) ui.toast("Nie ma aplikacji, która pokaże drogę") }

    // A link from a task, a shortcut or a note.
    LaunchedEffect(nav.path, points) {
        val id = nav.path ?: return@LaunchedEffect
        if (points.isNullOrEmpty()) return@LaunchedEffect
        nav.path = null
        if (points!!.any { it.id == id }) pick(id) else ui.toast("Tej maszyny nie ma już na liście")
    }

    // Below its full height the sheet shows the answer, not wherever the list was left.
    LaunchedEffect(sheet.rest) { if (sheet.rest != Rest.FULL && list.firstVisibleItemIndex > 0) list.animateScrollToItem(0) }

    // --- the camera
    class Framed(val around: CashPlace?, val towards: CashPlace?, val lat: Double, val lon: Double, val aims: List<Pair<Double, Double>>, val routed: Boolean, val at: Long = System.currentTimeMillis())
    var framed by remember { mutableStateOf<Framed?>(null) }
    LaunchedEffect(control.ready, answer, towards, around, sheet.room) {
        val o = answer.origin ?: return@LaunchedEffect
        if (!control.ready || sheet.room == 0f || answer.loading || visiting != null || flying != null) return@LaunchedEffect
        if (around != null && (o.lat != around?.lat || o.lon != around?.lon) || around == null && o.name != null) return@LaunchedEffect // still the previous answer
        val last = framed
        val asked = last?.around != around || last?.towards != towards
        val aims = listOfNotNull(answer.best, answer.nearest).filter { it.way.metres < 40_000 }.map { it.point.lat to it.point.lon } + listOfNotNull(towards?.let { it.lat to it.lon })
        // The first answer can come from an old position and guessed walks; it corrects itself within seconds.
        val early = last != null && (!last.routed && answer.routed || System.currentTimeMillis() - last.at < 15_000)
        val shift = if (last == null) 0.0 else metres(last.lat, last.lon, o.lat, o.lon)
        if (last != null && !asked && shift < 1_500 && !(early && (shift > 150 || aims != last.aims))) return@LaunchedEffect
        framed = Framed(around, towards, o.lat, o.lon, aims, answer.routed)
        // Not asked for and the map is already in the owner's hands: leave it where they put it.
        if (!asked && (control.moved || picked != null)) return@LaunchedEffect
        edges()
        control.frame(listOf(o.lat to o.lon) + aims, side = with(density) { 68.dp.roundToPx() })
    }
    LaunchedEffect(shown?.point?.id, control.ready) {
        val s = shown?.point ?: return@LaunchedEffect
        if (!control.ready || visiting != null || flying != null) return@LaunchedEffect
        snapshotFlow { sheet.room }.first { it > 0f }
        edges()
        val far = control.zoom < 13
        if (!far && !control.hides(s.lat, s.lon, with(density) { 48.dp.toPx() })) return@LaunchedEffect
        val o = origin
        if (o != null && metres(o.lat, o.lon, s.lat, s.lon) < 2_500) control.frame(listOf(o.lat to o.lon, s.lat to s.lon), side = with(density) { 68.dp.roundToPx() })
        else control.show(s.lat, s.lon, if (far) 15.0 else null)
    }
    var line by remember { mutableStateOf(emptyList<DoubleArray>()) }
    LaunchedEffect(aim?.point?.let { Triple(it.id, it.lat, it.lon) }, answer.routed, origin, towards, room) {
        val s = aim?.point
        line = if (s == null || !answer.routed) emptyList() else withContext(Dispatchers.Default) { state.line(s.lat, s.lon, room?.takeIf { it.id == s.id }) }
    }
    fun visit(mall: CashMall, id: String? = null, walk: Boolean = false) { if (!walk) flying?.cancel(); haptics.tick(); sheet.go(Rest.PEEK); visiting = Visit(mall, id, walk) }
    // Zooming on into a mall goes inside.
    var before by remember { mutableStateOf(0.0) }
    LaunchedEffect(control.rested) {
        val z = control.zoom; val near = z >= INSIDE && before < INSIDE; before = z
        if (near && control.moved && visiting == null && placing == null) control.middle()?.let { (y, x) -> malls.firstOrNull { it.holds(y, x) } }?.let { visit(it, shown?.point?.takeIf { p -> it.holds(p.lat, p.lon) }?.id) }
    }
    fun flyTo(o: Offer) {
        val destination = room?.takeIf { it.id == o.point.id }
        val path = state.approach(o.point.lat, o.point.lon, destination)
        if (path == null) { ui.toast("Brakuje drogi do tego miejsca"); return }
        haptics.click(); sheet.go(Rest.PEEK); flying?.cancel()
        val job = scope.launch {
            control.top = with(density) { (bar + 60.dp).roundToPx() }; control.bottom = (sheet.room - sheet.stop(Rest.PEEK)).toInt()
            val done = control.fly(path)
            val r = destination
            if (done && r?.tour != null) visit(r.mall, o.point.id, walk = true)
            else if (done) { haptics.complete(); delay(900); if (!control.moved) sheet.go(Rest.HALF) }
        }
        flying = job
        job.invokeOnCompletion { if (flying === job) { flying = null; edges() } }
    }
    fun stopFlight() {
        flying?.cancel()
        sheet.go(Rest.HALF)
        // Back to the whole walk instead of the middle of a street.
        val s = shown?.point; val o = origin
        edges()
        if (s != null && o != null) control.frame(listOf(o.lat to o.lon, s.lat to s.lon), if (calm) 0 else 800, with(density) { 68.dp.roundToPx() }, choice.tilted)
        else control.lean(choice.tilted, if (calm) 0 else 500)
    }
    /** The owner looks at another area than the one the list is about. */
    val elsewhere = remember(control.rested, control.moved, origin) {
        val m = control.middle()
        control.moved && m != null && control.zoom >= 11.5 && (origin?.let { metres(it.lat, it.lon, m.first, m.second) > maxOf(500.0, control.reach() * 0.9) } ?: true)
    }

    // --- leaving: a picture stands in for the live map, which cannot shrink
    var still by remember { mutableStateOf<Bitmap?>(null) }
    nav.freeze = { still = control.still() }
    LaunchedEffect(nav.leaving) { if (!nav.leaving) still = null }

    Box(Modifier.fillMaxSize().background(MapStyle.land)) {
        val start = remember { cash.area }
        if (nav.settled) CashMap(
            control, start, spots, state.bank(), choice.now.account, amount, answer, shown.takeIf { placing == null }, if (placing == null) line else emptyList(), fix, heading, around, towards, calm, malls, choice.tilted, Modifier.fillMaxSize(),
            onMall = { if (placing == null) visit(it) },
            onPick = { id -> if (placing == null) pick(id) }, onEmpty = { if (placing != null) Unit else if (picked != null) unpick() else if (sheet.rest != Rest.PEEK) sheet.go(Rest.PEEK) },
            onHold = { lat, lon -> if (placing == null) { haptics.long(); lookAround(CashPlace("Punkt na mapie", "", lat, lon)) } },
        )
        val veil by animateFloatAsState(if (control.drawn) 0f else 1f, tween(350), label = "veil")
        if (veil > 0f) Box(Modifier.fillMaxSize().graphicsLayer { alpha = veil }.background(MapStyle.land))
        still?.let { Image(it.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.FillBounds) }

        // Riding on the sheet's edge, but never higher than its middle position.
        fun edge() = maxOf(sheet.y, sheet.stop(Rest.HALF)) - sheet.room
        Text(
            "© OpenMapTiles © OpenStreetMap", style = Ty.footnote.copy(fontSize = Ty.hour.fontSize), color = Tok.text3,
            modifier = Modifier.align(Alignment.BottomStart).offset { IntOffset(0, edge().toInt()) }.clickable { context.browse("https://www.openstreetmap.org/copyright") }.padding(horizontal = 16.dp, vertical = 6.dp),
        )
        Column(Modifier.align(Alignment.BottomEnd).offset { IntOffset(0, edge().toInt()) }.padding(end = 12.dp, bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            AnimatedVisibility(kotlin.math.abs(Where.turn(0f, control.bearing)) > 2f, enter = scaleIn(Motion.fastSpatial()) + fadeIn(), exit = scaleOut() + fadeOut()) {
                MapButton("navigation", "Obróć mapę na północ", Modifier.graphicsLayer { rotationZ = -control.bearing }) { control.north() }
            }
            MapButton("view_in_ar", if (control.leaning) "Połóż mapę płasko" else "Pokaż budynki w 3D", tint = if (control.leaning) Tok.accent else Tok.text) { val on = !control.leaning; flying?.cancel(); control.lean(on, if (calm) 0 else 700); cash.choose { it.copy(tilted = on) } }
            MapButton(if (fix == null) "location_off" else "my_location", "Pokaż, gdzie jestem", tint = if (fix != null && !control.moved) Tok.accent else Tok.text) {
                val f = fix
                if (access == Access.NONE || access == Access.OFF) askWhere()
                else if (f == null) ui.toast("Jeszcze szukam twojej pozycji")
                else {
                    edges()
                    if (around != null) { state.around.value = null; state.picked.value = null } else control.show(f.lat, f.lon, maxOf(control.zoom, 15.0))
                }
            }
        }

        MiniSheet(sheet, "Lista wpłatomatów", peek = 118.dp + foot, half = 0.45f, top = bar + 120.dp) {
            // The answer rises into the sheet once the screen is in its place.
            val come by animateFloatAsState(if (nav.arriving) 1f else 0f, if (calm) tween(0) else tween(260, easing = LinearOutSlowInEasing), label = "come")
            if (nav.arriving) AnimatedContent(
                shown, modifier = Modifier.graphicsLayer { alpha = come; translationY = (1 - come) * 28.dp.toPx() }, contentKey = { it?.point?.id }, label = "pane",
                transitionSpec = {
                    if (calm) fadeIn(tween(120)) togetherWith fadeOut(tween(90))
                    else (slideInHorizontally(Motion.spatial()) { if (targetState == null) -it / 8 else it / 8 } + fadeIn(tween(180, 40))) togetherWith fadeOut(tween(90))
                },
            ) { o ->
                if (o != null) Details(
                    state, o, answer, rules, sources, marks[o.point.id], amount, placed = origin != null, peek = sheet::lowered, onGo = { go(o) }, onPick = ::pick,
                    onAmount = { pricing = true },
                    onBroken = {
                        val next = state.broken(o)
                        if (next != null) pick(next.point.id) else unpick()
                        ui.undoable(if (next != null) "Ukryty na dobę. Następny: ${rules.title(next.point)}" else "Ukryty na dobę. W pobliżu nie ma innego") { cash.mark(o.point.id) { it.copy(brokenUntil = null) }; state.picked.value = o.point.id }
                    },
                    onPlan = {
                        ui.add(draft(title = if (o.op == Op.WITHDRAW) "Wypłać gotówkę" else "Wpłać gotówkę").copy(
                            notes = listOf(rules.title(o.point), o.point.where()).filter { it.isNotBlank() }.joinToString(", ") + if (origin != null && around == null) "\n${walkWords(o)} pieszo" else "", icon = "payments", link = "mini/cash/${o.point.id}",
                            // The walk there and a few minutes at the machine.
                            durationMin = if (origin != null && around == null && o.minutes <= FAR) (o.minutes + 5 + 4) / 5 * 5 else 15,
                        ))
                    },
                    onPlace = { placing = o; sheet.go(Rest.PEEK) },
                    room = room?.takeIf { it.id == o.point.id }, onInside = { room?.let { visit(it.mall, o.point.id) } },
                    onFly = if (calm || !answer.routed || o.way.metres > 6_000 || around != null || towards != null) null else ({ flyTo(o) }),
                ) else {
                    val stage = when {
                        points == null -> Stage.LOADING
                        points!!.isEmpty() -> if (server == null) Stage.NO_SERVER else if (status.error != null && !status.running) Stage.FAILED else Stage.LOADING
                        origin == null -> if (access == Access.NONE || access == Access.OFF) Stage.WHERE else Stage.SEEKING
                        answer.loading || answer.origin == null -> Stage.SEEKING
                        answer.offers.isEmpty() -> Stage.EMPTY
                        else -> Stage.READY
                    }
                    LazyColumn(state = list, contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = foot + 32.dp)) {
                        val best = answer.best
                        items(changes, { "changed" + it.was.id }) { c -> Box(Modifier.animateItem().padding(bottom = 8.dp)) { Notice("star", c.was.place, c.words, "Rozumiem") { state.noticed(c) } } }
                        // Worth a row of its own only when it is not the recommended one.
                        val nearest = answer.nearest?.takeIf { it.spot.id != best?.spot?.id && towards == null }
                        // The fee is the price of a shorter walk; say how short, and let the owner decide.
                        val free = if (best?.fee?.free != false || towards != null) null
                            else answer.offers.filter { it.usable && it.fee?.free == true && it.spot.id != nearest?.spot?.id && it.minutes - best.minutes in 0..20 }.minByOrNull { it.cost }
                        val atm = answer.atm?.takeIf { it.spot.id != best?.spot?.id }
                        when (stage) {
                            Stage.READY -> {
                                if (best != null) item("hero") {
                                    Hero(
                                        best, rules, answer.now, amount, answer.extra[best.spot.id], fromHere = answer.origin?.name == null, peek = sheet::lowered,
                                        title = if (towards != null) "Po drodze" else if (nearest == null) "Najbliższy i najlepszy" else "Polecam",
                                        reason = nearest?.let { reason(best, it) },
                                        onOpen = { pick(best.point.id) }, onGo = { go(best) },
                                        actions = {
                                            HeroAction("star", if (best.favourite) "Usuń z ulubionych" else "Zapisz w ulubionych", Look.of(best.fee), on = best.favourite) { cash.favourite(best.point, !best.favourite) }
                                            HeroAction("more_horiz", "Szczegóły", Look.of(best.fee)) { pick(best.point.id) }
                                        },
                                        more = { if (answer.atm?.spot?.id == best.spot.id) Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                                            Glyph("local_atm", size = 20.dp, tint = Look.of(best.fee).color); Spacer(Modifier.width(8.dp))
                                            Text("Stąd też najlepiej wypłacisz", style = Ty.meta, color = Tones.onContainer(Look.of(best.fee).color))
                                        } },
                                    )
                                } else if (answer.nearest == null) item("none") { Notice("payments", "Nie ma tu wpłatomatu", "Żaden w okolicy nie spełnia warunków. Poniżej są same bankomaty.") }
                                else item("none") { Notice("schedule", "Nic otwartego w pobliżu", "Poniżej są najbliższe wpłatomaty z godziną otwarcia.") }
                                if (nearest != null) item("nearest") {
                                    OfferRow(nearest, rules, answer.now, amount, null, RoundedCornerShape(24.dp), Modifier.padding(top = 8.dp).animateItem(), label = "Najbliższy") { pick(nearest.point.id) }
                                }
                                if (free != null) item("free") {
                                    val more = free.minutes - best!!.minutes
                                    OfferRow(free, rules, answer.now, amount, null, RoundedCornerShape(24.dp), Modifier.padding(top = 8.dp).animateItem(), label = if (more == 0) "Tak samo blisko i bez prowizji" else "$more min dalej i bez prowizji") { pick(free.point.id) }
                                }
                                if (atm != null) item("atm") {
                                    OfferRow(atm, rules, answer.now, amount, answer.extra[atm.spot.id], RoundedCornerShape(24.dp), Modifier.padding(top = 8.dp).animateItem(), label = "Najlepszy bankomat") { pick(atm.point.id) }
                                }
                                if (answer.origin?.vague == true) item("vague") {
                                    Notice("near_me", "Czasy na oko", "Telefon zna tylko okolicę.", if (access == Access.COARSE) "Włącz dokładną" else null) { askWhere() }
                                }
                            }
                            Stage.SEEKING -> if (late) item("seeking") { Waiting("Ustalam, gdzie jesteś", "Na zewnątrz pójdzie szybciej. Możesz też wpisać adres albo przytrzymać palec na mapie.") }
                            Stage.LOADING -> if (late) item("loading") { Waiting("Pobieram listę wpłatomatów", "Tylko za pierwszym razem. Potem lista jest w telefonie, także bez internetu.") }
                            Stage.WHERE -> item("where") {
                                Column {
                                    Notice("near_me", if (access == Access.OFF) "Lokalizacja w telefonie jest wyłączona" else "Skąd mam liczyć drogę?", "Pozycji używam tylko, gdy ten ekran jest otwarty. Nie zapisuję jej i nie wysyłam.")
                                    Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        PrimaryButton(if (access == Access.OFF) "Włącz" else "Użyj pozycji", Modifier.weight(1f), color = Look.FREE.color, glyph = "my_location") { askWhere() }
                                        PrimaryButton("Wpisz adres", Modifier.weight(1f), color = Tok.secondaryContainer) { searching = true }
                                    }
                                }
                            }
                            Stage.NO_SERVER -> item("server") { EmptyState("wifi_off", "Połącz Tend z serwerem", "Listę wpłatomatów zbiera twój serwer Tend. Adres wpiszesz w Ustawieniach.") }
                            Stage.FAILED -> item("failed") { EmptyState("wifi_off", "Nie mam jeszcze listy", status.error ?: "") { BigButton("Spróbuj ponownie") { ui.launch { cash.sync() } } } }
                            Stage.EMPTY -> item("empty") {
                                EmptyState("payments", "Nic nie pasuje", "W tej okolicy żaden wpłatomat nie spełnia wszystkich warunków.") { if (filter != CashFilter()) BigButton("Wyczyść filtry") { state.filter.value = CashFilter() } }
                            }
                        }
                        if (stage == Stage.READY || stage == Stage.EMPTY) {
                            if (status.error != null && !status.running) item("stale") { Notice("wifi_off", status.error!!, status.at?.let { "Pokazuję listę sprawdzoną ${Dates.relativeTime(it)}." } ?: "Pokazuję listę z telefonu.") }
                        }
                        if (stage == Stage.READY) {
                            val rest = answer.offers.filter { it.spot.id != best?.spot?.id && it.spot.id != nearest?.spot?.id && it.spot.id != free?.spot?.id && (it.op == Op.DEPOSIT || it.spot.id != atm?.spot?.id) }
                            item("order") {
                                Row(Modifier.padding(top = 18.dp, bottom = 10.dp, start = 8.dp), horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                                    Order.entries.forEach { v ->
                                        Text(v.label, style = Ty.section, color = if (v == order) Tok.accent else Tok.text3, modifier = Modifier.clip(CircleShape).clickable { haptics.tick(); state.order.value = v }.padding(vertical = 6.dp))
                                    }
                                }
                            }
                            itemsIndexed(rest, { _, it -> it.spot.id }) { i, it ->
                                OfferRow(it, rules, answer.now, amount, answer.extra[it.spot.id], segment(i, rest.size), Modifier.animateItem().padding(bottom = 2.dp)) { pick(it.point.id) }
                            }
                            item("hint") { Text("Przytrzymaj palec na mapie, aby szukać wokół dowolnego miejsca.", style = Ty.footnote, color = Tok.text3, modifier = Modifier.padding(horizontal = 8.dp, vertical = 14.dp)) }
                        }
                    }
                }
            }
        }

        // --- over everything: the way home and the search; they step aside while a place is being corrected
        AnimatedVisibility(placing == null && visiting == null, enter = fadeIn(), exit = fadeOut(tween(120))) { Box(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth().padding(top = bar + 10.dp, start = 12.dp, end = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            MiniHome(nav)
            Spacer(Modifier.width(8.dp))
            Row(Modifier.weight(1f).height(52.dp).clip(CircleShape).background(Tok.control).clickable { flying?.cancel(); haptics.tick(); searching = true }.padding(start = 16.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                val place = towards ?: around
                Glyph(if (towards != null) "alt_route" else if (around != null) "location_on" else "search", size = 22.dp, tint = if (place != null) Tok.accent else Tok.text2)
                Spacer(Modifier.width(10.dp))
                Text(if (towards != null) "Po drodze: ${towards!!.name}" else around?.name ?: "Szukaj miejsca", style = Ty.row, color = if (place != null) Tok.text else Tok.text2, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f).grownTitle(null))
                if (place != null) IconSpot("close", "Wróć do mojej pozycji") { state.around.value = null; state.towards.value = null }
                IconSpot("tune", "Bank, konto i dane") { settings = true }
            }
        }
        LazyRow(Modifier.padding(top = bar + 70.dp), contentPadding = PaddingValues(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            fun flip(change: (CashFilter) -> CashFilter) { haptics.tick(); state.filter.value = change(filter) }
            // Two or more banks: whose machines these are.
            if (choice.mine.size > 1) itemsIndexed(choice.mine) { i, own ->
                Pill(rules.banks.firstOrNull { it.id == own.bank }?.name ?: own.bank, selected = i == choice.active, lead = { BrandTile(own.bank, 22.dp) }) { haptics.tick(); cash.choose { it.copy(active = i) } }
            }
            item { Pill("Bankomaty", selected = choice.atms, glyph = "local_atm") { haptics.tick(); cash.choose { it.copy(atms = !it.atms) } } }
            item { Pill("Bez prowizji", selected = filter.free, glyph = "payments") { flip { it.copy(free = !it.free) } } }
            item { Pill("Otwarte", selected = filter.open, glyph = "schedule") { flip { it.copy(open = !it.open) } } }
            item { Pill("Do 10 min", selected = filter.maxMinutes != null, glyph = "directions_walk") { flip { it.copy(maxMinutes = if (it.maxMinutes == null) 10 else null) } } }
            item { Pill(amount?.let { Pl.money(it) } ?: "Kwota", selected = amount != null, glyph = "calculate") { haptics.tick(); pricing = true } }
            item { Pill("Całą dobę", selected = filter.always, glyph = "history") { flip { it.copy(always = !it.always) } } }
            item { Pill("Telefonem", selected = filter.phone, glyph = "contactless") { flip { it.copy(phone = !it.phone) } } }
        }
        } }
        AnimatedVisibility(
            elsewhere && flying == null && !searching && placing == null && visiting == null, Modifier.align(Alignment.TopCenter).padding(top = bar + 118.dp),
            enter = slideInVertically(Motion.spatial()) { -it / 2 } + fadeIn(), exit = slideOutVertically(tween(120)) { -it / 2 } + fadeOut(tween(100)),
        ) {
            Row(
                Modifier.height(44.dp).clip(CircleShape).background(Tok.accent).clickable { haptics.click(); control.middle()?.let { lookAround(CashPlace("Wybrana okolica", "", it.first, it.second)) } }.padding(horizontal = 18.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) { Glyph("search", size = 20.dp, tint = Tok.onAccent); Spacer(Modifier.width(8.dp)); Text("Szukaj w tej okolicy", style = Ty.chip, color = Tok.onAccent) }
        }

        // Back, from the outermost level in: the last one enabled goes first.
        BackHandler(around != null || towards != null) { state.around.value = null; state.towards.value = null }
        SheetBack(sheet.rest == Rest.FULL, sheet)
        BackHandler(shown != null) { unpick() }
        BackHandler(flying != null) { stopFlight() }
        if (flying != null) {
            Row(
                Modifier.align(Alignment.TopCenter).padding(top = bar + 118.dp).height(48.dp)
                    .clip(CircleShape).background(Tok.accent).clickable { stopFlight() }.padding(horizontal = 18.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Glyph("stop", size = 22.dp, tint = Tok.onAccent)
                Spacer(Modifier.width(8.dp))
                Text("Zatrzymaj przelot", style = Ty.chip, color = Tok.onAccent)
            }
        }

        AnimatedVisibility(searching, enter = fadeIn(tween(140)) + slideInVertically(Motion.spatial()) { it / 12 }, exit = fadeOut(tween(120))) {
            CashSearch(
                state, onClose = { searching = false }, onMachine = { searching = false; pick(it) }, onAround = { searching = false; lookAround(it) },
                onMall = { mall ->
                    searching = false
                    val p = shown?.point?.takeIf { mall.holds(it.lat, it.lon) }
                    state.picked.value = p?.id
                    visit(mall, p?.id)
                },
                onTowards = { searching = false; state.picked.value = null; state.around.value = null; state.towards.value = it; sheet.go(Rest.HALF) },
            )
        }
    }
    placing?.let { o ->
        fun done() { placing = null; edges(); control.show(o.point.lat, o.point.lon, 16.0); sheet.go(Rest.HALF) }
        BackHandler { done() }
        Placing(o, control, fix, bar, foot, onClose = ::done) { at ->
            val before = marks[o.point.id]
            cash.place(o.together, at); haptics.click()
            placing = null; edges(); control.show(at.first, at.second, 16.0); sheet.go(Rest.HALF)
            ui.undoable("Zapamiętałem miejsce") { cash.place(o.together, before?.lat?.let { it to before.lon!! }, before?.level) }
        }
    }
    visiting?.let { v ->
        key(v) {
            MallScreen(state, v, control, rules, heading, calm, bar, foot, onPick = { state.picked.value = it }, onLeave = { sheet.go(Rest.HALF) }) {
                visiting = null; edges()
                val p = shown?.point?.takeIf { v.mall.holds(it.lat, it.lon) }
                control.show(p?.lat ?: v.mall.lat, p?.lon ?: v.mall.lon, 16.8)
            }
        }
    }
    if (settings) CashSettings(state) { settings = false }
    if (pricing) AmountSheet(state) { pricing = false }
}

/** So close that a mall fills the screen. */
private const val INSIDE = 18.3

/** Back on a full sheet lowers it, leaning after the finger first. */
@Composable
private fun SheetBack(on: Boolean, sheet: MiniSheetState) = PredictiveBackHandler(on) { held ->
    try { held.collect { sheet.lean(Rest.HALF, it.progress) }; sheet.go(Rest.HALF) } catch (e: CancellationException) { sheet.go(Rest.FULL); throw e }
}

@Composable
private fun MapButton(glyph: String, label: String, modifier: Modifier = Modifier, tint: androidx.compose.ui.graphics.Color = Tok.text, onClick: () -> Unit) {
    val haptics = rememberHaptics()
    Box(Modifier.size(52.dp).clip(RoundedCornerShape(18.dp)).background(Tok.control).clickable { haptics.tick(); onClick() }.semantics { contentDescription = label }, contentAlignment = Alignment.Center) { Glyph(glyph, modifier, size = 24.dp, tint = tint) }
}

@Composable
private fun IconSpot(glyph: String, label: String, onClick: () -> Unit) =
    Box(Modifier.size(44.dp).clip(CircleShape).clickable(onClick = onClick).semantics { contentDescription = label }, contentAlignment = Alignment.Center) { Glyph(glyph, size = 22.dp, tint = Tok.text2) }

/** One line of news with a symbol and at most one thing to do about it. */
@Composable
private fun Notice(glyph: String, title: String, body: String, action: String? = null, onAction: () -> Unit = {}) {
    Row(Modifier.padding(top = 8.dp).fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Tok.card).heightIn(min = 72.dp).padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Glyph(glyph, size = 26.dp, tint = Tok.accent)
        Column(Modifier.weight(1f).padding(start = 14.dp)) { Text(title, style = Ty.rowStrong); Text(body, style = Ty.footnote, color = Tok.text2) }
        if (action != null) Text(action, style = Ty.chip, color = Tok.accent, modifier = Modifier.clip(CircleShape).clickable(onClick = onAction).padding(10.dp))
    }
}

@Composable
private fun Waiting(title: String, body: String) {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(Tok.card).padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
        LoadingIndicator(Modifier.size(56.dp), color = Look.FREE.color)
        Column(Modifier.padding(start = 14.dp)) { Text(title, style = Ty.navTitle); Text(body, style = Ty.meta, color = Tok.text2) }
    }
}
