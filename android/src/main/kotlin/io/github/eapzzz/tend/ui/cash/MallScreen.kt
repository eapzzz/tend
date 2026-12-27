package io.github.eapzzz.tend.ui.cash

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculateCentroidSize
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateRotation
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.eapzzz.tend.ui.Glyph
import io.github.eapzzz.tend.ui.LocalUi
import io.github.eapzzz.tend.ui.Motion
import io.github.eapzzz.tend.ui.Pill
import io.github.eapzzz.tend.ui.PrimaryButton
import io.github.eapzzz.tend.ui.RoundButton
import io.github.eapzzz.tend.ui.Tok
import io.github.eapzzz.tend.ui.Tones
import io.github.eapzzz.tend.ui.Ty
import io.github.eapzzz.tend.ui.rememberHaptics
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.hypot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import tend.core.Pl
import tend.core.cash.CashMall
import tend.core.cash.CashPoint
import tend.core.cash.CashRules
import tend.core.cash.MallSpot
import tend.core.cash.RoomKind
import tend.core.cash.fee
import tend.core.cash.sign

/** A look inside a mall: for which machine, and whether the walk to it starts by itself. */
class Visit(val mall: CashMall, val id: String? = null, val walk: Boolean = false)

/**
 * The inside of a mall as a model one can turn in the fingers: its floors pulled apart, each on
 * its own, and the way from the door to the machine, step by step or as a walk. It grows out of
 * the building on the map and folds back into it.
 */
@Composable
internal fun MallScreen(state: CashState, visit: Visit, control: MapControl, rules: CashRules, heading: Flow<Float>, calm: Boolean, bar: Dp, foot: Dp, onPick: (String) -> Unit, /** The way out has begun. */ onLeave: () -> Unit, onClose: () -> Unit) {
    val ui = LocalUi.current
    var failed by remember { mutableStateOf(false) }
    val model by produceState(state.modelNow(visit.mall)) { if (value == null) { value = state.model(visit.mall); failed = value == null } }
    LaunchedEffect(failed) { if (failed) { ui.toast("Nie udało się pobrać planu galerii"); onLeave(); onClose() } }
    val m = model
    if (m == null) {
        BackHandler { onLeave(); onClose() }
        LaunchedEffect(Unit) { control.show(visit.mall.lat, visit.mall.lon, 16.8) }
        Box(Modifier.fillMaxSize().padding(top = bar + 10.dp), contentAlignment = Alignment.TopCenter) {
            Text("Wczytuję plan", style = Ty.chip, modifier = Modifier.clip(CircleShape).background(Tok.control).padding(horizontal = 18.dp, vertical = 13.dp))
        }
    } else Inside(state, m, visit, control, rules, heading, calm, bar, foot, onPick, onLeave, onClose)
}

@Composable
private fun Inside(state: CashState, m: MallModel, visit: Visit, control: MapControl, rules: CashRules, heading: Flow<Float>, calm: Boolean, bar: Dp, foot: Dp, onPick: (String) -> Unit, /** The way out has begun. */ onLeave: () -> Unit, onClose: () -> Unit) {
    val ui = LocalUi.current
    val context = LocalContext.current
    val density = LocalDensity.current
    val haptics = rememberHaptics()
    val cash = state.cash
    val plan = m.plan
    val choice by cash.choice.collectAsStateWithLifecycle()
    val marks by state.marks.collectAsStateWithLifecycle()
    val points by cash.points.collectAsStateWithLifecycle()
    val spots by state.spots.collectAsStateWithLifecycle()
    val scene = remember(m) { MallScene(m, calm, density.density) }
    val art = remember { MallArt(context) }

    // --- where from and where to
    var id by remember { mutableStateOf(visit.id) }
    /** A shop to walk to instead of a machine. */
    var shop by remember { mutableStateOf<Stop?>(null) }
    var from by remember { mutableStateOf<Stop?>(null) }
    /** Tapped on the plan, not decided yet. */
    var place by remember { mutableStateOf<Stop?>(null) }
    /** The owner is about to show on which floor the machine stands. */
    var pointing by remember { mutableStateOf(false) }
    var searching by remember { mutableStateOf(false) }
    var compass by remember { mutableStateOf(false) }
    var out by remember { mutableStateOf(false) }

    val point = remember(id, points) { points?.firstOrNull { it.id == id } }
    val spot = remember(point, marks[id]?.level) { point?.let { plan.stand(it, marks[it.id]?.level) } }
    val goal = remember(shop, spot, point) { shop ?: spot?.let { Stop(it, rules.title(point!!), point.id) } }
    val found by produceState<List<Pair<CashPoint, MallSpot?>>?>(null, m, spots, marks) {
        value = withContext(Dispatchers.Default) { state.machines(m) }
    }
    val machines = found.orEmpty()
    fun look(p: CashPoint) = Look.of(state.bank()?.fee(p, choice.now.account, state.op(p)))
    val hue = if (shop == null && point != null) look(point).color else Tok.accent

    var tour by remember { mutableStateOf<Tour?>(null) }
    var busy by remember { mutableStateOf(true) }
    var entered by remember { mutableStateOf(false) }

    val flags = remember(machines, goal, tour, place, pointing, point, choice) {
        fun index(s: MallSpot) = m.levels.indexOf(s.level)
        buildList {
            if (pointing && point != null) m.levels.indices.forEach { f -> add(Flag(MapArt.pinName(look(point), point.sign), plan.x(point.lon) / 10f, plan.y(point.lat) / 10f, f, pin = true, id = "floor:$f")) }
            else {
                tour?.from?.let { s -> add(Flag(if (s.door) "door" else "from", s.spot.x / 10f, s.spot.y / 10f, index(s.spot))) }
                for ((p, s) in machines) if (s != null && p.id != goal?.id && goal?.spot?.let { it.level == s.level && hypot((it.x - s.x).toFloat(), (it.y - s.y).toFloat()) < 45 } != true) add(Flag(MapArt.dotName(look(p), p.sign, state.op(p), dim = goal != null), s.x / 10f, s.y / 10f, index(s), id = p.id))
                goal?.let { g -> add(if (point != null && shop == null) Flag(MapArt.pinName(look(point), point.sign), g.spot.x / 10f, g.spot.y / 10f, index(g.spot), pin = true, id = g.id, up = g.spot.room?.let { m.high(it) } ?: 0f) else Flag("to", g.spot.x / 10f, g.spot.y / 10f, index(g.spot))) }
                place?.takeIf { it.spot.room == null }?.let { add(Flag("from", it.spot.x / 10f, it.spot.y / 10f, index(it.spot))) }
            }
        }.filter { it.floor >= 0 }
    }
    LaunchedEffect(flags, hue) { scene.poke() }
    fun now() = scene.look(goal?.spot?.room.takeIf { !pointing }, place?.spot?.room, hue, flags)

    // --- the picture
    var size by remember { mutableStateOf(IntSize.Zero) }
    var panel by remember { mutableIntStateOf(0) }
    LaunchedEffect(scene) { scene.run { art.moving } }
    LaunchedEffect(size, panel) { if (size.height > 0 && panel > 0 && !out) scene.room(size.width.toFloat(), size.height.toFloat(), with(density) { (bar + 74.dp).toPx() }, panel.toFloat(), with(density) { if (m.levels.size > 1) 52.dp.toPx() else 0f }) }
    LaunchedEffect(scene) {
        snapshotFlow { size.height > 0 && panel > 0 }.first { it }
        withFrame()
        scene.enter(control); haptics.click(); entered = true
    }
    // A new way starts from its first page.
    val pager = key(tour) { rememberPagerState { (tour?.steps?.size ?: 0) + 1 } }
    var first by remember { mutableStateOf(true) }
    LaunchedEffect(goal?.spot?.let { listOf(it.level, it.x, it.y) }, goal?.id, from, choice.lifts, pointing) {
        if (pointing) return@LaunchedEffect
        busy = true
        val next = goal?.let { state.tour(m, from, it) }
        snapshotFlow { entered }.first { it }
        tour = next; busy = false
        scene.go(next)
        // Straight from the street through the door; otherwise the first look is at the building as a whole.
        val play = first && visit.walk && next != null && !calm
        if (play) scene.play()
        else if (next != null && !first) scene.route()
        else if (next == null && goal != null && !first) scene.close(m.levels.indexOf(goal.spot.level), goal.spot.x / 10f, goal.spot.y / 10f)
        else scene.overview()
        first = false
    }
    LaunchedEffect(scene.arrived) { if (scene.arrived > 0) haptics.complete() }
    LaunchedEffect(compass) { if (compass) heading.collect { scene.face(it) } }

    fun leave() { if (!out) { out = true; haptics.lowTick(); onLeave(); scene.leave(choice.tilted, onClose) } }
    fun save(f: Int, x: Float, y: Float) {
        val p = point ?: return
        val together = state.offerFor(p.id)?.together ?: listOf(p)
        val before = marks[p.id]
        haptics.complete(); pointing = false
        cash.place(together, plan.lat(y * 10.0) to plan.lon(x * 10.0), m.levels[f])
        ui.undoable("Zapamiętałem: ${levelWords(m.levels[f]).lowercase()}") { cash.place(together, before?.lat?.let { it to before.lon!! }, before?.level) }
    }
    fun aim(next: String) { haptics.tick(); shop = null; place = null; id = next; onPick(next) }
    var tapped by remember { mutableStateOf(0L to Offset.Zero) }
    fun tap(at: Offset, time: Long) {
        val twice = time - tapped.first < 320 && (at - tapped.second).getDistance() < with(density) { 40.dp.toPx() }
        tapped = (if (twice) 0L else time) to at
        if (twice && !scene.apart) { place = null; scene.zoomAt(at.x, at.y, 2f); return }
        val flag = art.flagAt(m, now(), at.x, at.y)?.id
        val hit = scene.hit(at.x, at.y)
        when {
            flag != null && pointing -> save(flag.removePrefix("floor:").toInt(), plan.x(point!!.lon) / 10f, plan.y(point.lat) / 10f)
            flag != null && flag != goal?.id -> aim(flag)
            flag != null && goal != null -> scene.close(m.levels.indexOf(goal.spot.level), goal.spot.x / 10f, goal.spot.y / 10f)
            hit == null -> place = null
            scene.apart -> { haptics.tick(); scene.open(hit.first) }
            pointing -> save(hit.first, hit.second, hit.third)
            else -> {
                val room = m.roomAt(hit.first, hit.second, hit.third)
                val level = m.levels[hit.first]
                val next = if (room != null) Stop(MallSpot(level, room.middle[0], room.middle[1], room), room.name.ifEmpty { if (room.kind == RoomKind.TOILET) "Toaleta" else "Lokal bez nazwy" })
                else Stop(MallSpot(level, (hit.second * 10).toInt(), (hit.third * 10).toInt()), "Miejsce na planie")
                haptics.tick()
                place = next.takeIf { room == null || room !== place?.spot?.room }
            }
        }
    }
    // Not ::tap: references to a local function are equal however old the values it holds.
    val onTap by rememberUpdatedState { at: Offset, time: Long -> tap(at, time) }
    val goOut by rememberUpdatedState { leave() }

    BackHandler { if (pointing) pointing = false else if (place != null) place = null else leave() }

    Box(Modifier.fillMaxSize().onSizeChanged { size = it }) {
        Canvas(
            Modifier.fillMaxSize().semantics { contentDescription = "Plan galerii ${plan.name}, ${if (scene.apart) "wszystkie piętra" else levelWords(m.levels[scene.front]).lowercase()}" }
                .pointerInput(scene) { touches(scene, onTurn = { compass = false }, onTap = { at, t -> onTap(at, t) }, onLeave = { goOut() }) },
        ) {
            scene.frame
            val veil = scene.veil
            drawRect(Tok.bgTop, alpha = veil)
            drawRect(Brush.radialGradient(listOf(hue.copy(alpha = 0.13f), Color.Transparent), Offset(this.size.width / 2, this.size.height * 0.4f), this.size.width * 0.95f), alpha = veil)
            val c = drawContext.canvas.nativeCanvas
            val here = scene.here
            val layer = if (here < 1f) c.saveLayerAlpha(0f, 0f, this.size.width, this.size.height, (here * 255).toInt()) else -1
            if (here > 0f && this.size.height > 0) m.draw(c, now(), art)
            if (layer >= 0) c.restoreToCount(layer)
        }

        // --- the way back, the name, the shops
        AnimatedVisibility(entered && !out, enter = slideInVertically(Motion.spatial()) { -it } + fadeIn(), exit = slideOutVertically(tween(160)) { -it } + fadeOut(tween(120))) {
            Row(Modifier.fillMaxWidth().padding(top = bar + 10.dp, start = 12.dp, end = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                RoundButton("arrow_back", size = 52.dp, label = "Wróć na mapę") { leave() }
                Spacer(Modifier.width(8.dp))
                Row(Modifier.weight(1f).height(52.dp).clip(CircleShape).background(Tok.control).clickable(onClickLabel = "Szukaj sklepu") { haptics.tick(); scene.stop(); searching = true }.padding(start = 18.dp, end = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(plan.name, style = Ty.rowStrong, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(if (scene.apart) "Wszystkie piętra" else levelWords(m.levels[scene.front]), style = Ty.footnote, color = Tok.text2, maxLines = 1)
                    }
                    Glyph("search", size = 22.dp, tint = Tok.text2, contentDescription = "Szukaj sklepu")
                }
            }
        }

        // --- floors, like the buttons of a lift
        AnimatedVisibility(
            entered && !out, Modifier.align(Alignment.BottomEnd).graphicsLayer { translationY = -panel.toFloat() }.padding(end = 12.dp, bottom = 12.dp),
            enter = slideInHorizontally(Motion.spatial()) { it * 2 } + fadeIn(), exit = slideOutHorizontally(tween(160)) { it * 2 } + fadeOut(tween(120)),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                if (m.levels.size > 1) {
                    Floors(scene, m, tour?.route?.legs?.map { it.level }?.toSet() ?: setOfNotNull(goal?.spot?.level), hue)
                    Side("layers", "Wszystkie piętra", on = scene.apart) { scene.overview() }
                }
                Side("explore", "Obracaj plan razem z telefonem", on = compass) { compass = !compass; if (!compass) scene.north() }
            }
        }

        // --- what to do now
        AnimatedVisibility(!out, Modifier.align(Alignment.BottomCenter), enter = slideInVertically(Motion.spatial()) { it }, exit = slideOutVertically(tween(200)) { it } + fadeOut(tween(160))) {
            Box(
                Modifier.fillMaxWidth().onSizeChanged { panel = it.height }.clip(RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp)).background(Tok.sheet)
                    .clickable(interactionSource = null, indication = null) {}.padding(top = 18.dp, bottom = foot + 16.dp),
            ) {
                Column {
                    Text(
                        if (tour != null && !pointing && place == null) "Trasa orientacyjna · © OpenStreetMap" else "Plan orientacyjny · © OpenStreetMap",
                        style = Ty.footnote, color = Tok.text3, modifier = Modifier.padding(start = 20.dp, bottom = 5.dp),
                    )
                    AnimatedContent(
                        if (pointing) "point" else if (place != null) "place" else if (shop != null || point != null) "goal" else "mall", label = "panel",
                        transitionSpec = {
                            if (calm) fadeIn(tween(120)) togetherWith fadeOut(tween(90))
                            else ((slideInVertically(Motion.spatial()) { it / 6 } + fadeIn(tween(180, 50))) togetherWith fadeOut(tween(90))) using SizeTransform(clip = false) { _, _ -> Motion.spatial() }
                        },
                    ) { what ->
                        when (what) {
                            "point" -> Column(Modifier.padding(horizontal = 20.dp)) {
                                Text("Na którym piętrze stoi?", style = Ty.navTitle)
                                Text("Dotknij pinezki na właściwym piętrze. Możesz też otworzyć piętro i wskazać dokładne miejsce.", style = Ty.meta, color = Tok.text2, modifier = Modifier.padding(top = 4.dp, bottom = 14.dp))
                                PrimaryButton("Anuluj", color = Tok.secondaryContainer) { pointing = false }
                            }
                            "place" -> place?.let { p ->
                                Column(Modifier.padding(horizontal = 20.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Glyph(p.spot.room?.let { kindGlyph(it.kind) } ?: "location_on", size = 28.dp, tint = Tok.accent)
                                        Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
                                            Text(p.name, style = Ty.navTitle, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                            Text(levelWords(p.spot.level), style = Ty.meta, color = Tok.text2)
                                        }
                                        RoundButton("close", size = 44.dp, label = "Zamknij") { place = null }
                                    }
                                    Row(Modifier.padding(top = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        PrimaryButton("Prowadź tutaj", Modifier.weight(1f)) { shop = p; place = null }
                                        PrimaryButton("Stoję tutaj", Modifier.weight(1f), color = Tok.secondaryContainer) { from = p; place = null }
                                    }
                                }
                            }
                            "goal" -> Goal(
                                scene, rules, m, point.takeIf { shop == null }, spot.takeIf { shop == null }, goal, tour, busy, pager, choice.lifts, hue, point?.let { look(it) }, state,
                                onPoint = { pointing = true; tour = null; scene.go(null); scene.overview() },
                                onLifts = { haptics.tick(); cash.choose { it.copy(lifts = !it.lifts) } },
                                onDoor = { from = null },
                                onShopEnd = { shop = null; if (point == null) { tour = null; scene.go(null); scene.overview() } },
                                byDoor = from == null,
                            )
                            else -> Column {
                                Text(plan.name, style = Ty.navTitle, modifier = Modifier.padding(horizontal = 20.dp))
                                val rooms = remember(m) { plan.floors.sumOf { f -> f.rooms.count { it.name.isNotEmpty() } } }
                                Text(
                                    (if (found == null) "" else if (machines.isEmpty()) "Żadna maszyna nie pasuje do filtrów · " else "${machines.size} ${Pl.plural(machines.size.toLong(), "maszyna", "maszyny", "maszyn")} · ") + "$rooms ${Pl.plural(rooms.toLong(), "miejsce", "miejsca", "miejsc")} na planie",
                                    style = Ty.meta, color = Tok.text2, modifier = Modifier.padding(horizontal = 20.dp).padding(top = 4.dp, bottom = if (machines.isEmpty()) 0.dp else 14.dp),
                                )
                                LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    // Two of a kind side by side are one place to go to.
                                    items(machines.distinctBy { (p, s) -> if (s == null) p.id else listOf(p.sign, state.op(p), s.level, s.x, s.y) }, { it.first.id }) { (p, s) -> Pill(rules.network(p) + (s?.let { (if (m.levels.size > 1) ", " + levelWords(it.level).lowercase() else "") + (plan.beside(it, 1).firstOrNull()?.let { n -> ", obok: $n" } ?: "") } ?: ", piętro nieznane"), lead = { BrandTile(p.sign, 22.dp) }) { aim(p.id) } }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
    if (searching) Shops(m, onClose = { searching = false }) { s, start ->
        searching = false; pointing = false; place = null
        if (start) {
            from = s
            if (goal == null) scene.close(m.levels.indexOf(s.spot.level), s.spot.x / 10f, s.spot.y / 10f)
        } else shop = s
    }
}

private suspend fun withFrame() = androidx.compose.runtime.withFrameNanos { }

/** The machine or the shop, and how to get to it. */
@Composable
private fun Goal(
    scene: MallScene, rules: CashRules, m: MallModel, point: CashPoint?, spot: MallSpot?, goal: Stop?, tour: Tour?, busy: Boolean, pager: androidx.compose.foundation.pager.PagerState,
    lifts: Boolean, hue: Color, look: Look?, state: CashState, onPoint: () -> Unit, onLifts: () -> Unit, onDoor: () -> Unit, onShopEnd: () -> Unit, byDoor: Boolean,
) {
    val haptics = rememberHaptics()
    Column {
        Row(Modifier.padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically) {
            if (point != null && look != null) BrandMark(point.sign, look, state.op(point), 48.dp) else Glyph(goal?.spot?.room?.let { kindGlyph(it.kind) } ?: "flag", size = 30.dp, tint = hue)
            Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
                Text(point?.let { rules.network(it) } ?: goal?.name.orEmpty(), style = Ty.navTitle, maxLines = 1, overflow = TextOverflow.Ellipsis)
                val near = remember(goal) { goal?.let { m.plan.beside(it.spot) }.orEmpty() }
                Text(
                    if (goal == null) "Żadne źródło nie podaje piętra" else levelWords(goal.spot.level) + (if (goal.spot.sure) "" else ", prawdopodobnie") + if (near.isEmpty()) "" else " · obok: ${near.joinToString(", ")}",
                    style = Ty.meta, color = Tok.text2, maxLines = 2, overflow = TextOverflow.Ellipsis,
                )
            }
            if (point == null) RoundButton("close", size = 44.dp, label = "Zamknij") { onShopEnd() }
            else if (tour != null) Column(horizontalAlignment = Alignment.End) {
                Text(insideWords(tour.route.seconds), style = Ty.navTitle, color = hue)
                Text(if (byDoor) "od wejścia" else "stąd", style = Ty.footnote, color = Tok.text3)
            }
        }
        if (tour != null) {
            // Pages turned by hand move the camera; during a walk the camera turns the pages.
            var byHand by remember { mutableStateOf(false) }
            LaunchedEffect(pager, tour) { pager.interactionSource.interactions.collect { if (it is DragInteraction.Start) { byHand = true; scene.stop() } } }
            LaunchedEffect(pager, tour) { snapshotFlow { pager.targetPage }.collect { p -> if (byHand && !scene.playing) { haptics.tick(); if (p == 0) scene.route() else scene.show(p - 1) } } }
            LaunchedEffect(scene.playing, scene.step) { val s = scene.step; if (scene.playing) byHand = false; if (!byHand && s != null && pager.targetPage != s + 1) pager.animateScrollToPage(s + 1, animationSpec = tween(320)) }
            val scope = rememberCoroutineScope()
            HorizontalPager(pager, Modifier.padding(top = 14.dp), contentPadding = PaddingValues(horizontal = 16.dp), pageSpacing = 8.dp, beyondViewportPageCount = 1) { page ->
                val s = tour.steps.getOrNull(page - 1)
                val on by animateFloatAsState(if (page == pager.currentPage) 1f else 0f, Motion.effect(), label = "page")
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(lerp(Tok.card, Tones.container(hue), on)).clickable { byHand = true; if (page == 0) scene.route() else scene.show(page - 1); scope.launch { pager.animateScrollToPage(page) } }
                        .heightIn(min = 76.dp).padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val ink = lerp(Tok.text, Tones.onContainer(hue), on)
                    Box(Modifier.size(44.dp).clip(CircleShape).background(lerp(Tok.control, hue, on)), contentAlignment = Alignment.Center) { Glyph(s?.let { turnGlyph(it.turn) } ?: "alt_route", size = 24.dp, tint = lerp(Tok.text, Tones.on(hue), on)) }
                    Column(Modifier.weight(1f).padding(start = 14.dp)) {
                        val changes = tour.route.legs.size - 1
                        Text(if (s == null) "Cała trasa" else turnWords(s, tour), style = Ty.rowStrong, color = ink, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Text(
                            if (s == null) "${stepsWords(tour.route.metres)}, " + if (changes == 0) "bez zmiany piętra" else "$changes ${Pl.plural(changes.toLong(), "zmiana", "zmiany", "zmian")} piętra"
                            else listOfNotNull(if (page == 1) levelWords(s.level) else "po ${stepsWords(s.metres)}".replace("po kilka kroków", "zaraz potem"), s.by?.let { "obok: ${it.substringBefore(" - ")}" }).joinToString(" · "),
                            style = Ty.footnote, color = ink.copy(alpha = 0.78f), maxLines = 1, overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        } else if (!busy) Text(
            if (goal == null) "Jeśli wiesz, gdzie stoi maszyna, wskaż jej piętro i miejsce na planie."
            else if (lifts) "Plan nie pokazuje ciągłej trasy bez schodów." else "Na planie brakuje przejścia. Wskaż punkt startu bliżej celu przez „Stoję tutaj”.",
            style = Ty.meta, color = Tok.text2, modifier = Modifier.padding(horizontal = 20.dp).padding(top = 12.dp),
        )
        Row(Modifier.padding(horizontal = 16.dp).padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            if (goal == null) PrimaryButton("Wskaż piętro", Modifier.weight(1f), color = hue, glyph = "layers", onClick = onPoint)
            else {
                PrimaryButton(if (scene.playing) "Zatrzymaj" else if (scene.calm) "Pokaż cel" else "Przejdź trasę", Modifier.weight(1f), enabled = tour != null, color = hue, glyph = if (scene.playing) "stop" else "play_arrow") { scene.play() }
                if (!byDoor) Around("door_open", "Licz od wejścia", false, hue, onDoor)
                if (m.levels.size > 1) Around("elevator", "Tylko windą", lifts, hue, onLifts)
                if (point != null && m.levels.size > 1) Around("push_pin", "Popraw piętro", false, hue, onPoint)
            }
        }
    }
}

@Composable
private fun Around(glyph: String, label: String, on: Boolean, hue: Color, onClick: () -> Unit) = Box(
    Modifier.size(56.dp).clip(CircleShape).background(if (on) hue else Tok.control).clickable(onClick = onClick).semantics { selected = on }, contentAlignment = Alignment.Center,
) { Glyph(glyph, size = 25.dp, tint = if (on) Tones.on(hue) else Tok.text, contentDescription = label) }

@Composable
private fun Side(glyph: String, label: String, on: Boolean, onClick: () -> Unit) {
    val haptics = rememberHaptics()
    val corner by animateFloatAsState(if (on) 26f else 18f, Motion.fastSpatial(), label = "corner")
    Box(Modifier.size(52.dp).clip(RoundedCornerShape(corner.dp)).background(if (on) Tok.accent else Tok.control).clickable { haptics.tick(); onClick() }.semantics { selected = on }, contentAlignment = Alignment.Center) {
        Glyph(glyph, size = 24.dp, tint = if (on) Tok.onAccent else Tok.text, contentDescription = label)
    }
}

/** One button for each floor, the highest on top. A finger sliding over them rides through the building. */
@Composable
private fun Floors(scene: MallScene, m: MallModel, busy: Set<Int>, hue: Color) {
    val haptics = rememberHaptics()
    val n = m.levels.size
    val one = 48.dp
    Column(
        Modifier.width(52.dp).clip(RoundedCornerShape(26.dp)).background(Tok.control)
            .drawBehind {
                scene.frame
                val at = scene.floorAt; val below = at.toInt().coerceIn(0, n - 1); val step = size.height / n
                val color = lerp(m.hue(below), m.hue((below + 1).coerceAtMost(n - 1)), at - below)
                val pad = 4.dp.toPx()
                // Around the floor in front, or around all of them while they stand apart.
                val part = scene.soloAt.coerceIn(0f, 1f)
                val y = (n - 1 - at) * step * part; val h = size.height + (step - size.height) * part
                drawRoundRect(color.copy(alpha = 0.22f + 0.78f * part), Offset(pad, y + pad), Size(size.width - 2 * pad, h - 2 * pad), CornerRadius(22.dp.toPx()))
            }
            .pointerInput(scene) {
                detectVerticalDragGestures(onDragEnd = { scene.settle() }, onDragCancel = { scene.settle() }) { change, _ ->
                    change.consume()
                    if (scene.scrub(n - 0.5f - change.position.y / size.height * n)) haptics.click()
                }
            },
    ) {
        for (f in n - 1 downTo 0) {
            val on = !scene.apart && scene.front == f
            Box(Modifier.fillMaxWidth().height(one).clickable(interactionSource = null, indication = null) { haptics.click(); scene.open(f, stay = !scene.apart) }.semantics { contentDescription = levelWords(m.levels[f]); selected = on }, contentAlignment = Alignment.Center) {
                Text(levelShort(m.levels[f]), style = Ty.rowStrong, color = if (on) Tones.on(m.hue(f)) else Tok.text)
                if (m.levels[f] in busy) Box(Modifier.align(Alignment.CenterEnd).padding(end = 9.dp).size(5.dp).clip(CircleShape).background(if (on) Tones.on(m.hue(f)) else hue))
            }
        }
    }
}

/**
 * Fingers on the model. While the floors stand apart one finger turns them; on a single floor it
 * moves the plan. Two fingers zoom and turn, and tilt when they go up or down together. Opening
 * them over a floor goes in, closing them goes back out, in the end to the map.
 */
private suspend fun androidx.compose.ui.input.pointer.PointerInputScope.touches(scene: MallScene, onTurn: () -> Unit, onTap: (Offset, Long) -> Unit, onLeave: () -> Unit) = awaitEachGesture {
    val start = awaitFirstDown()
    val slop = viewConfiguration.touchSlop
    val speed = VelocityTracker()
    var moved = false; var tilting = false; var fingers = 1; var most = 1
    var sum = Offset.Zero; var turned = 0f; var zoomed = 1f; var at = start.position
    var time = start.uptimeMillis
    while (true) {
        val e = awaitPointerEvent()
        val down = e.changes.filter { it.pressed }
        time = e.changes.maxOf { it.uptimeMillis }
        if (down.isEmpty()) break
        // A finger that comes or goes shifts the middle between them; that is not a movement.
        if (down.size != fingers) { fingers = down.size; most = maxOf(most, fingers); speed.resetTracking(); if (!moved) { sum = Offset.Zero; turned = 0f; zoomed = 1f }; continue }
        val pan = e.calculatePan(); val zoom = e.calculateZoom(); val turn = e.calculateRotation()
        val before = e.calculateCentroid(useCurrent = false); if (before == Offset.Unspecified) continue
        at = before + pan
        speed.addPosition(time, at)
        if (!moved) {
            sum += pan; turned += turn; zoomed *= zoom
            val span = e.calculateCentroidSize(useCurrent = false)
            if (sum.getDistance() < slop && abs(1 - zoomed) * span < slop && abs(turned) * PI / 180 * span < slop) continue
            moved = true
            tilting = fingers == 2 && abs(sum.y) > abs(sum.x) * 1.5f && abs(1 - zoomed) < 0.06f && abs(turned) < 5
            continue
        }
        e.changes.forEach { it.consume() }
        when {
            tilting -> scene.tilt(pan.y)
            fingers == 1 && scene.apart -> scene.turnBy(pan.x, pan.y)
            else -> { if (fingers > 1) onTurn(); scene.drag(before.x, before.y, at.x, at.y, zoom, turn) }
        }
    }
    if (!moved) { if (most == 1 && time - start.uptimeMillis < 500) onTap(start.position, time); return@awaitEachGesture }
    if (tilting) return@awaitEachGesture
    val v = speed.calculateVelocity(); val reach = scene.reach()
    when {
        most > 1 && scene.apart && reach > 1.35f -> scene.hit(at.x, at.y)?.let { scene.open(it.first) } ?: scene.overview()
        most > 1 && scene.apart && reach < 0.68f -> onLeave()
        most > 1 && scene.apart -> scene.overview()
        most > 1 && reach < 0.68f -> if (scene.model.levels.size == 1) onLeave() else scene.overview()
        most == 1 -> scene.release(v.x, v.y)
    }
}
