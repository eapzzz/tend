package io.github.eapzzz.tend.ui.home

import android.app.StatusBarManager
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.graphics.drawable.Icon
import android.os.Build
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.eapzzz.tend.R
import io.github.eapzzz.tend.home.HomeError
import io.github.eapzzz.tend.ui.Glyph
import io.github.eapzzz.tend.ui.Group
import io.github.eapzzz.tend.ui.GroupDivider
import io.github.eapzzz.tend.ui.GroupRow
import io.github.eapzzz.tend.ui.Hue
import io.github.eapzzz.tend.ui.LocalUi
import io.github.eapzzz.tend.ui.Motion
import io.github.eapzzz.tend.ui.RoundButton
import io.github.eapzzz.tend.ui.SectionTitle
import io.github.eapzzz.tend.ui.SoftField
import io.github.eapzzz.tend.ui.Tok
import io.github.eapzzz.tend.ui.Tones
import io.github.eapzzz.tend.ui.Ty
import io.github.eapzzz.tend.ui.mini.StatusShade
import io.github.eapzzz.tend.ui.rememberHaptics
import io.github.eapzzz.tend.ui.segment
import io.github.eapzzz.tend.widget.HomeTile
import io.github.eapzzz.tend.widget.HomeWidgetReceiver
import kotlinx.coroutines.launch
import tend.core.foldPl
import tend.core.home.Found
import tend.core.home.Pick
import tend.core.home.glyph
import tend.core.wake.Off

private val ROW = 66.dp

/** What lies at hand, in which order, and the shorter ways to it. */
@Composable
fun HomeSetup(h: Hand, onBack: () -> Unit, onEdit: (Pick) -> Unit) {
    val ui = LocalUi.current
    val context = LocalContext.current
    val haptics = rememberHaptics()
    val house by h.source.house.collectAsStateWithLifecycle()
    var found by remember { mutableStateOf<List<Found>?>(null) }
    var failed by remember { mutableStateOf<String?>(null) }
    var query by remember { mutableStateOf("") }
    var sure by remember { mutableStateOf(false) }
    var again by remember { mutableStateOf(0) }
    LaunchedEffect(again) { failed = null; try { found = h.source.search() } catch (e: HomeError) { failed = words(e) } }

    fun put(f: Found) { haptics.click(); h.source.keep(h.picks + Pick(f.thing.id, remote = f.remote)) }
    fun drop(p: Pick) { val was = h.picks; haptics.thud(); h.source.keep(was - p); ui.undoable("${h.name(p)}: zdjęte z wierzchu") { h.source.keep(was) } }

    val chosen = h.picks.mapTo(HashSet()) { it.id }
    val q = query.trim().foldPl()
    val rooms = found.orEmpty().any { it.area != null }
    val list = rememberLazyListState()
    val scrolled by remember { derivedStateOf { list.firstVisibleItemIndex > 0 || list.firstVisibleItemScrollOffset > 40 } }
    val free = found.orEmpty().filter { it.thing.id !in chosen && (q.isEmpty() || q in it.thing.name.foldPl() || q in it.area.orEmpty().foldPl()) }
        .sortedBy { !isScene(it.thing.id) }
        .groupBy { if (isScene(it.thing.id)) "Sceny i skrypty" else it.area ?: if (rooms) "Bez pokoju" else "W domu" }

    LazyColumn(Modifier.fillMaxSize().background(Tok.bgTop).imePadding(), list) {
        item(key = "head") {
            Row(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                RoundButton("arrow_back", 52.dp, label = "Wstecz", onClick = onBack)
                Text("Co pod ręką", style = Ty.navTitle, modifier = Modifier.padding(start = 16.dp))
            }
        }
        arranged("Sceny", h.scenes, h, onEdit, ::drop) { h.source.keep(it + h.devices) }
        arranged("Urządzenia", h.devices, h, onEdit, ::drop) { h.source.keep(h.scenes + it) }
        item(key = "more") {
            Column(Modifier.padding(horizontal = 16.dp).animateItem()) {
                SectionTitle("Dodaj z domu")
                if (found == null) Text(failed ?: "Rozglądam się po domu…", style = Ty.meta, color = if (failed != null) Tok.danger else Tok.text2, modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp).then(if (failed != null) Modifier.clickable { again++ } else Modifier))
                else SoftField(query, { query = it }, "Szukaj po nazwie lub pokoju")
            }
        }
        free.forEach { (place, things) ->
            item(key = "place/$place") { Text(place, style = Ty.chip, color = Tok.text2, modifier = Modifier.padding(start = 26.dp, top = 18.dp, bottom = 8.dp).animateItem()) }
            itemsIndexed(things, key = { _, f -> "free/${f.thing.id}" }) { i, f ->
                Row(
                    Modifier.padding(horizontal = 16.dp).padding(bottom = 2.dp).animateItem().fillMaxWidth().height(ROW - 2.dp).clip(segment(i, things.size)).background(Tok.card).clickable(onClickLabel = "Dodaj") { put(f) }.padding(start = 14.dp, end = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.size(40.dp).clip(CircleShape).background(Tok.control), contentAlignment = Alignment.Center) { Glyph(f.thing.glyph, size = 22.dp, tint = Tok.text2, fill = 0f) }
                    Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
                        Text(f.thing.name, style = Ty.rowStrong, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        if (!isScene(f.thing.id)) Text(if (f.thing.here) said(f.thing, f.thing.level) else "niedostępne", style = Ty.footnote, color = Tok.text2, maxLines = 1)
                    }
                    Glyph("add_circle", size = 26.dp, tint = Tok.accent)
                }
            }
        }
        if (found != null && free.isEmpty()) item(key = "none") { Text(if (q.isEmpty()) "Wszystko, co się da, jest już na wierzchu." else "Nic takiego tu nie ma.", style = Ty.meta, color = Tok.text2, modifier = Modifier.padding(horizontal = 26.dp, vertical = 12.dp)) }
        item(key = "ways") {
            Column(Modifier.padding(horizontal = 16.dp).animateItem()) {
                SectionTitle("Jeszcze szybciej")
                Group {
                    GroupRow("Przytrzymaj „Więcej”", sub = "Ten sam Dom wysunie się z dołu, z każdego miejsca w Tend", glyph = "grid_view")
                    if (!ui.data.demo) {
                        if (Build.VERSION.SDK_INT >= 33) { GroupDivider(); GroupRow("Kafelek w szybkich ustawieniach", sub = "Dom nad każdą inną aplikacją", glyph = "expand_more") { addTile(context) } }
                        GroupDivider()
                        GroupRow("Widżet na ekranie głównym", sub = "Pierwsze sceny i światła bez otwierania Tend", glyph = "widgets") { AppWidgetManager.getInstance(context).requestPinAppWidget(ComponentName(context, HomeWidgetReceiver::class.java), null, null) }
                    }
                }
                SectionTitle("Połączenie")
                Group {
                    GroupRow(house?.name ?: "Dom", sub = house?.ways?.joinToString(", ") { it.substringAfter("://") }?.ifEmpty { null }, glyph = "home", iconHue = Hue.of("yellow"))
                    GroupDivider()
                    GroupRow(if (sure) "Na pewno? Stuknij jeszcze raz" else "Wyloguj", sub = "Oddaje klucz i zapomina ten dom", glyph = "logout", iconHue = Hue.of("red"), chevron = false) {
                        // The bed speaks through the house: signing out would end the watch.
                        if (ui.app.wake.held && ui.app.wake.ring.value?.off == Off.BED) ui.toast("Najpierw niech skończy się budzik: pilnuje łóżka przez ten dom")
                        else if (sure) { onBack(); ui.launch { h.source.signOut() } } else sure = true
                    }
                }
                Spacer(Modifier.height(32.dp).navigationBarsPadding())
            }
        }
    }
    StatusShade(scrolled)
}

/** Rows that change places under the finger; the order is saved once it is let go. */
private fun LazyListScope.arranged(title: String, picks: List<Pick>, h: Hand, onEdit: (Pick) -> Unit, onDrop: (Pick) -> Unit, onOrder: (List<Pick>) -> Unit) {
    if (picks.isEmpty()) return
    item(key = "title/$title") { Column(Modifier.padding(horizontal = 16.dp).animateItem()) { SectionTitle(title) } }
    item(key = "rows/$title") { Box(Modifier.padding(horizontal = 16.dp).animateItem()) { Arranged(picks, h, onEdit, onDrop, onOrder) } }
}

@Composable
private fun Arranged(picks: List<Pick>, h: Hand, onEdit: (Pick) -> Unit, onDrop: (Pick) -> Unit, onOrder: (List<Pick>) -> Unit) {
    val haptics = rememberHaptics()
    val step = with(LocalDensity.current) { ROW.toPx() }
    /** The one in the hand, where it started and how far it has been carried. */
    var held by remember { mutableStateOf<String?>(null) }
    var from by remember { mutableStateOf(0) }
    var by by remember { mutableFloatStateOf(0f) }
    /** It is already where it belongs when the new order comes. */
    var last by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val high by animateDpAsState(ROW * picks.size, Motion.spatial(), label = "high")
    val to = (from + Math.round(by / step)).coerceIn(0, picks.lastIndex)
    val now by rememberUpdatedState(picks)
    Box(Modifier.fillMaxWidth().height(high)) {
        picks.forEachIndexed { i, p ->
            key(p.id) {
                val mine = held == p.id
                // The others make room for it.
                val slot = if (held == null || mine) i else if (i in (from + 1)..to) i - 1 else if (i in to until from) i + 1 else i
                val y: Dp by animateDpAsState(ROW * slot, if (p.id == last) snap() else Motion.spatial(), label = "slot")
                val lift by animateFloatAsState(if (mine) 1f else 0f, Motion.fastSpatial(), label = "lift")
                Row(
                    Modifier.zIndex(if (mine) 1f else 0f).graphicsLayer { translationY = if (mine) from * step + by else y.toPx(); scaleX = 1f + 0.03f * lift; scaleY = scaleX }
                        .shadow((10 * lift.coerceAtLeast(0f)).dp, segment(slot, picks.size)).fillMaxWidth().height(ROW - 2.dp).clip(if (lift > 0.01f) RoundedCornerShape(20.dp) else segment(slot, picks.size))
                        .background(lerp(Tok.card, Tok.control, lift.coerceIn(0f, 1f))).clickable(onClickLabel = "Nazwa i ikona") { onEdit(p) }
                        .semantics {
                            customActions = listOfNotNull(
                                if (i > 0) CustomAccessibilityAction("Przenieś wyżej") { onOrder(now.toMutableList().apply { add(i - 1, removeAt(i)) }); true } else null,
                                if (i < picks.lastIndex) CustomAccessibilityAction("Przenieś niżej") { onOrder(now.toMutableList().apply { add(i + 1, removeAt(i)) }); true } else null,
                            )
                        }.padding(start = 14.dp, end = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val own = h.thing(p)?.colour() ?: Tok.accent
                    Box(Modifier.size(40.dp).clip(CircleShape).background(Tones.container(own)), contentAlignment = Alignment.Center) { Glyph(h.glyph(p), size = 22.dp, tint = Tones.onContainer(own)) }
                    Text(h.name(p), style = Ty.rowStrong, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f).padding(horizontal = 14.dp))
                    Box(Modifier.size(44.dp).clip(CircleShape).clickable(onClickLabel = "Zdejmij z wierzchu") { onDrop(p) }, contentAlignment = Alignment.Center) { Glyph("close", size = 20.dp, tint = Tok.text3, contentDescription = "Zdejmij ${h.name(p)}") }
                    Box(
                        Modifier.size(44.dp).semantics { contentDescription = "Przeciągnij, żeby zmienić kolejność" }.pointerInput(p.id) {
                            detectDragGestures(
                                onDragStart = { haptics.long(); from = now.indexOfFirst { it.id == p.id }; by = 0f; held = p.id; last = p.id },
                                onDragCancel = { held = null },
                                onDragEnd = {
                                    val end = (from + Math.round(by / step)).coerceIn(0, now.lastIndex)
                                    haptics.lowTick()
                                    scope.launch {
                                        animate(by, (end - from) * step, animationSpec = Motion.fastEffect()) { v, _ -> by = v }
                                        if (held != p.id) return@launch
                                        val next = now.toMutableList().apply { add(end, removeAt(from)) }
                                        held = null; by = 0f
                                        if (end != from) onOrder(next)
                                    }
                                },
                            ) { c, d -> c.consume(); val was = Math.round(by / step); by = (by + d.y).coerceIn(-from * step, (now.lastIndex - from) * step); if (Math.round(by / step) != was) haptics.tick() }
                        },
                        contentAlignment = Alignment.Center,
                    ) { Glyph("drag_indicator", size = 24.dp, tint = Tok.text2) }
                }
            }
        }
    }
}

/** Android itself asks whether the tile may be added. */
private fun addTile(context: Context) {
    if (Build.VERSION.SDK_INT < 33) return
    context.getSystemService(StatusBarManager::class.java).requestAddTileService(ComponentName(context, HomeTile::class.java), context.getString(R.string.home), Icon.createWithResource(context, R.drawable.ic_home), context.mainExecutor) { }
}
