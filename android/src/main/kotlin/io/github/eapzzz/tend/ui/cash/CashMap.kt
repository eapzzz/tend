package io.github.eapzzz.tend.ui.cash

import android.graphics.Bitmap
import android.graphics.PointF
import android.graphics.RectF
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.gson.JsonArray
import io.github.eapzzz.tend.cash.Fix
import io.github.eapzzz.tend.cash.Where
import io.github.eapzzz.tend.ui.Motion
import io.github.eapzzz.tend.ui.Tok
import io.github.eapzzz.tend.ui.Tones
import kotlin.coroutines.resume
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import org.maplibre.android.MapLibre
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.geometry.LatLngBounds
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapLibreMapOptions
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import org.maplibre.android.offline.OfflineManager
import org.maplibre.android.style.expressions.Expression.accumulated
import org.maplibre.android.style.expressions.Expression.any
import org.maplibre.android.style.expressions.Expression.raw
import org.maplibre.android.style.expressions.Expression.concat
import org.maplibre.android.style.expressions.Expression.exponential
import org.maplibre.android.style.expressions.Expression.get
import org.maplibre.android.style.expressions.Expression.has
import org.maplibre.android.style.expressions.Expression.interpolate
import org.maplibre.android.style.expressions.Expression.literal
import org.maplibre.android.style.expressions.Expression.not
import org.maplibre.android.style.expressions.Expression.stop
import org.maplibre.android.style.expressions.Expression.sum
import org.maplibre.android.style.expressions.Expression.switchCase
import org.maplibre.android.style.expressions.Expression.toBool
import org.maplibre.android.style.expressions.Expression.toString as text
import org.maplibre.android.style.expressions.Expression.zoom
import org.maplibre.android.style.layers.FillLayer
import org.maplibre.android.style.layers.LineLayer
import org.maplibre.android.style.layers.Property
import org.maplibre.android.style.layers.PropertyFactory.fillColor
import org.maplibre.android.style.layers.PropertyFactory.fillExtrusionOpacity
import org.maplibre.android.style.layers.PropertyFactory.fillOpacity
import org.maplibre.android.style.layers.PropertyFactory.iconAllowOverlap
import org.maplibre.android.style.layers.PropertyFactory.iconAnchor
import org.maplibre.android.style.layers.PropertyFactory.iconIgnorePlacement
import org.maplibre.android.style.layers.PropertyFactory.iconImage
import org.maplibre.android.style.layers.PropertyFactory.iconOffset
import org.maplibre.android.style.layers.PropertyFactory.iconPadding
import org.maplibre.android.style.layers.PropertyFactory.iconRotate
import org.maplibre.android.style.layers.PropertyFactory.iconRotationAlignment
import org.maplibre.android.style.layers.PropertyFactory.iconSize
import org.maplibre.android.style.layers.PropertyFactory.lineCap
import org.maplibre.android.style.layers.PropertyFactory.lineColor
import org.maplibre.android.style.layers.PropertyFactory.lineJoin
import org.maplibre.android.style.layers.PropertyFactory.lineOpacity
import org.maplibre.android.style.layers.PropertyFactory.lineWidth
import org.maplibre.android.style.layers.PropertyFactory.symbolSortKey
import org.maplibre.android.style.layers.PropertyFactory.visibility
import org.maplibre.android.style.layers.SymbolLayer
import org.maplibre.android.style.light.Position
import org.maplibre.android.style.sources.GeoJsonOptions
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.geojson.Feature
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.LineString
import org.maplibre.geojson.Point
import org.maplibre.geojson.Polygon
import tend.core.Sun
import tend.core.cash.CashBank
import tend.core.cash.CashMall
import tend.core.cash.CashPlace
import tend.core.cash.Offer
import tend.core.cash.Op
import tend.core.cash.Open
import tend.core.cash.Spot
import tend.core.cash.WeekHours
import tend.core.cash.crowds
import tend.core.cash.does
import tend.core.cash.fee
import tend.core.cash.sign

/** The screen's handle on the camera. Every move the app makes goes through here; anything else was the owner. */
@Stable
class MapControl {
    internal var map: MapLibreMap? = null
    internal var view: MapView? = null
    /** Streets are on screen. */
    var ready by mutableStateOf(false)
        internal set
    /** Every street in view is painted, or it took too long to wait for. */
    var drawn by mutableStateOf(false)
        internal set
    /** The owner moved the map since the app last placed it. */
    var moved by mutableStateOf(false)
        internal set
    var bearing by mutableFloatStateOf(0f)
        internal set
    /** Counts the times the map came to rest. */
    var rested by mutableIntStateOf(0)
        internal set
    /** Screen pixels covered by controls above and the sheet below; the rest is what the owner sees. */
    var top = 0
    var bottom = 0

    val zoom get() = map?.cameraPosition?.zoom ?: 0.0
    /** The map leans and its buildings stand up. */
    var leaning by mutableStateOf(false)
        private set

    /** Leans the map or lays it flat; close enough to see single buildings. */
    fun lean(on: Boolean, ms: Int = 700) {
        val m = map ?: return
        val to = CameraPosition.Builder().tilt(if (on) LEAN else 0.0).zoom(if (on) maxOf(m.cameraPosition.zoom, 15.4) else m.cameraPosition.zoom).build()
        if (ms == 0) m.moveCamera(CameraUpdateFactory.newCameraPosition(to)) else m.animateCamera(CameraUpdateFactory.newCameraPosition(to), ms)
        if (ms == 0) city(on)
    }

    /** Raises the buildings once the map leans, by a button or under two fingers. */
    internal fun city(on: Boolean) {
        if (on == leaning) return
        val s = map?.style ?: return; val v = view ?: return
        val layer = s.getLayer(MapStyle.CITY) ?: return
        leaning = on
        if (on) {
            layer.setProperties(visibility(Property.VISIBLE)); light(s)
            // One frame apart, or there is nothing to fade in from.
            v.postDelayed({ if (leaning && view === v && map?.style === s) s.getLayer(MapStyle.CITY)?.setProperties(fillExtrusionOpacity(0.86f)) }, 32)
        } else {
            layer.setProperties(fillExtrusionOpacity(0f))
            v.postDelayed({ if (!leaning && view === v && map?.style === s) s.getLayer(MapStyle.CITY)?.setProperties(visibility(Property.NONE)) }, 550)
        }
    }

    /** Buildings are lit from where the sun really is; at night by a lamp in the north-west. */
    private fun light(s: Style) {
        val c = middle() ?: return
        val sun = Sun.at(c.first, c.second, System.currentTimeMillis())
        s.light?.apply {
            anchor = Property.ANCHOR_MAP
            position = if (sun.height > 2) Position.fromPosition(1.3f, sun.azimuth.toFloat(), (90 - sun.height).toFloat().coerceAtMost(75f)) else Position.fromPosition(1.3f, 310f, 45f)
            intensity = 0.6f
        }
    }

    /**
     * Flies along a walk, low over the street and looking ahead, with a dot that walks it. Ends
     * early, with false, when the owner takes the map in their hands.
     */
    suspend fun fly(line: DoubleArray): Boolean {
        val m = map ?: return false
        val n = line.size / 2; if (n < 2) return true
        val at = DoubleArray(n); for (i in 1 until n) at[i] = at[i - 1] + tend.core.cash.metres(line[i * 2 - 2], line[i * 2 - 1], line[i * 2], line[i * 2 + 1])
        fun place(d: Double): LatLng {
            val i = at.indexOfLast { it <= d }.coerceIn(0, n - 2)
            val t = if (at[i + 1] - at[i] < 1e-6) 0.0 else ((d - at[i]) / (at[i + 1] - at[i])).coerceIn(0.0, 1.0)
            return LatLng(line[i * 2] + (line[i * 2 + 2] - line[i * 2]) * t, line[i * 2 + 1] + (line[i * 2 + 3] - line[i * 2 + 1]) * t)
        }
        fun way(a: LatLng, b: LatLng) = Math.toDegrees(kotlin.math.atan2((b.longitude - a.longitude) * cos(a.latitude * PI / 180), b.latitude - a.latitude)).toFloat()
        val long = at.last()
        moved = false
        val start = m.cameraPosition
        val pace = long / (long / 45).coerceIn(5.0, 26.0)
        var bearing = start.bearing.toFloat(); var last = 0L; var walked = 0.0; var spent = 0f
        fill("walker", one(line[0], line[1]))
        try {
            while (true) {
                val dt = androidx.compose.runtime.withFrameNanos { now -> (if (last == 0L) 0f else ((now - last) / 1e9f).coerceAtMost(0.05f)).also { last = now } }
                if (moved || map == null) return false
                spent += dt
                // A second and a half to come down to the street, then off.
                val down = (spent / 1.5f).coerceAtMost(1f).let { it * it * (3 - 2 * it) }
                if (spent > 1.1f) walked = minOf(long, walked + pace * dt)
                val here = place(walked); val ahead = place(minOf(long, walked + 45))
                if (tend.core.cash.metres(here.latitude, here.longitude, ahead.latitude, ahead.longitude) > 6) bearing += Where.turn(bearing, way(here, ahead)) * (1 - kotlin.math.exp(-2.4f * dt))
                fun mix(a: Double, b: Double) = a + (b - a) * down
                val from = start.target ?: here
                m.moveCamera(CameraUpdateFactory.newCameraPosition(CameraPosition.Builder().target(LatLng(mix(from.latitude, here.latitude), mix(from.longitude, here.longitude)))
                    .zoom(mix(start.zoom, 17.3)).tilt(mix(start.tilt, 60.0)).bearing((bearing + 360.0) % 360).padding(0.0, top.toDouble(), 0.0, bottom.toDouble()).build()))
                fill("walker", one(here.latitude, here.longitude))
                if (walked >= long) return true
            }
        } finally { fill("walker", nothing) }
    }

    /** Middle of the visible part. */
    fun middle(): Pair<Double, Double>? {
        val m = map ?: return null; val v = view ?: return null
        return m.projection.fromScreenLocation(PointF(v.width / 2f, top + (v.height - top - bottom) / 2f)).let { it.latitude to it.longitude }
    }

    /** Metres from the middle to the side edge of the visible part. */
    fun reach(): Double {
        val m = map ?: return 0.0; val v = view ?: return 0.0
        val c = middle() ?: return 0.0
        val side = m.projection.fromScreenLocation(PointF(0f, top + (v.height - top - bottom) / 2f))
        return tend.core.cash.metres(c.first, c.second, side.latitude, side.longitude)
    }

    fun show(lat: Double, lon: Double, zoom: Double? = null, ms: Int = 700) {
        val m = map ?: return
        moved = false
        val to = CameraPosition.Builder().target(LatLng(lat, lon)).zoom(zoom ?: m.cameraPosition.zoom).padding(0.0, top.toDouble(), 0.0, bottom.toDouble()).build()
        if (ms == 0) m.moveCamera(CameraUpdateFactory.newCameraPosition(to)) else m.animateCamera(CameraUpdateFactory.newCameraPosition(to), ms)
    }

    /** Fits all [points] into the visible part, never closer than a street view. */
    fun frame(points: List<Pair<Double, Double>>, ms: Int = 800, side: Int = 0, lean: Boolean = leaning) {
        val m = map ?: return
        if (points.size < 2) { points.firstOrNull()?.let { show(it.first, it.second, 15.0, ms) }; return }
        moved = false
        val bounds = LatLngBounds.Builder().includes(points.map { LatLng(it.first, it.second) }).build()
        m.setPadding(0, 0, 0, 0)
        val fit = m.getCameraForLatLngBounds(bounds, intArrayOf(side, top + side, side, bottom + side), 0.0, if (lean) LEAN else 0.0) ?: return
        val to = CameraPosition.Builder().target(LatLng((points.minOf { it.first } + points.maxOf { it.first }) / 2, (points.minOf { it.second } + points.maxOf { it.second }) / 2))
            .zoom(minOf(fit.zoom, 16.5)).bearing(0.0).tilt(if (lean) LEAN else 0.0).padding(0.0, top.toDouble(), 0.0, bottom.toDouble()).build()
        if (ms == 0) m.moveCamera(CameraUpdateFactory.newCameraPosition(to)) else m.animateCamera(CameraUpdateFactory.newCameraPosition(to), ms)
    }

    fun north() { map?.animateCamera(CameraUpdateFactory.bearingTo(0.0), 400) }

    /** A still picture of the map for the closing animation, where a live surface cannot follow the clip. */
    suspend fun still(): Bitmap? = suspendCancellableCoroutine { wait -> map?.snapshot { wait.resume(it) } ?: wait.resume(null) }

    /** True when a place is hidden or about to be, so opening it has to move the map. */
    fun hides(lat: Double, lon: Double, margin: Float): Boolean {
        val m = map ?: return false; val v = view ?: return false
        val p = m.projection.toScreenLocation(LatLng(lat, lon))
        // The round buttons stand in the lower right corner.
        if (p.x > v.width - margin * 2f && p.y > v.height - bottom - margin * 2f) return true
        return p.x < margin || p.x > v.width - margin || p.y < top + margin * 1.4f || p.y > v.height - bottom - margin * 0.4f
    }
}

private const val LEAN = 55.0

private fun at(lat: Double, lon: Double) = Point.fromLngLat(lon, lat)
private val nothing = FeatureCollection.fromFeatures(emptyList<Feature>())
private fun MapControl.fill(source: String, data: FeatureCollection) { map?.style?.getSourceAs<GeoJsonSource>(source)?.setGeoJson(data) }
private fun one(lat: Double, lon: Double) = FeatureCollection.fromFeature(Feature.fromGeometry(at(lat, lon)))

/** Markers of machines on the same spot step aside, dp at full size: a few stand in a row, where the time over one hides no other, more in a ring. */
private const val ASIDE = 34f
private fun fan(spots: List<Spot>): Map<String, Pair<Float, Float>> = crowds(spots).flatMap { crowd ->
    val n = crowd.size; val r = ASIDE * n / (2 * PI)
    crowd.mapIndexed { i, s -> s.id to if (n < 4) (i - (n - 1) / 2f) * ASIDE to 0f else (r * sin(2 * PI * i / n)).toFloat() to (-r * cos(2 * PI * i / n)).toFloat() }
}.toMap()

private fun Feature.shift(name: String, by: Pair<Float, Float>?, up: Float = 0f) = addProperty(name, JsonArray().apply { add(by?.first ?: 0f); add((by?.second ?: 0f) - up) })
private fun shift(name: String) = iconOffset(raw("""["array","number",2,["get","$name"]]"""))

/** Markers are smaller from afar. */
private val sizes = listOf(9f to 0.55f, 14f to 0.85f, 16f to 1f)
private fun size(zoom: Double): Float = sizes.zipWithNext().firstOrNull { (_, b) -> zoom < b.first }?.let { (a, b) -> a.second + (b.second - a.second) * ((zoom.toFloat() - a.first) / (b.first - a.first)).coerceAtLeast(0f) } ?: 1f

/** The map itself: streets, machines, the owner and the chosen walk. Creating it starts the map engine. */
@Composable
fun CashMap(
    control: MapControl,
    start: Pair<Double, Double>,
    spots: List<Spot>?,
    bank: CashBank?,
    account: String,
    amount: Long?,
    answer: Answer,
    picked: Offer?,
    /** To the machine and, along the way, on to the destination. */
    line: List<DoubleArray>,
    fix: Fix?,
    heading: Flow<Float>,
    around: CashPlace?,
    towards: CashPlace?,
    calm: Boolean,
    malls: List<CashMall>,
    /** Start with the map leaning. */
    tilted: Boolean,
    modifier: Modifier = Modifier,
    onPick: (String) -> Unit,
    onMall: (CashMall) -> Unit,
    onEmpty: () -> Unit,
    onHold: (Double, Double) -> Unit,
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val pick by rememberUpdatedState(onPick)
    val empty by rememberUpdatedState(onEmpty)
    val enter by rememberUpdatedState { id: String -> malls.firstOrNull { "${it.id}" == id }?.let(onMall); Unit }
    val hold by rememberUpdatedState(onHold)
    val touch = with(density) { 22.dp.toPx() }

    val view = remember {
        MapLibre.getInstance(context)
        OfflineManager.getInstance(context).setMaximumAmbientCacheSize(150L * 1024 * 1024, null)
        val options = MapLibreMapOptions.createFromAttributes(context)
            .compassEnabled(false).logoEnabled(false).attributionEnabled(false)
            .foregroundLoadColor(MapStyle.land.toArgb())
            .camera(CameraPosition.Builder().target(LatLng(start.first, start.second)).zoom(12.5).build())
        MapView(context, options).apply { onCreate(null) }
    }
    val owner = LocalLifecycleOwner.current
    DisposableEffect(owner) {
        val art = MapArt(context)
        val watch = LifecycleEventObserver { _, e ->
            when (e) {
                Lifecycle.Event.ON_START -> view.onStart()
                Lifecycle.Event.ON_RESUME -> view.onResume()
                Lifecycle.Event.ON_PAUSE -> view.onPause()
                Lifecycle.Event.ON_STOP -> view.onStop()
                else -> Unit
            }
        }
        owner.lifecycle.addObserver(watch)
        // The engine asks for a picture the first time a machine needs it.
        view.addOnStyleImageMissingListener { id -> art.draw(id)?.let { b -> control.map?.style?.addImage(id, b) } }
        view.addOnDidFinishRenderingMapListener { whole: Boolean -> if (whole && control.ready) control.drawn = true }
        view.getMapAsync { map ->
            control.map = map; control.view = view
            map.uiSettings.isRotateGesturesEnabled = true
            map.uiSettings.isDisableRotateWhenScaling = true
            map.setMinZoomPreference(5.0); map.setMaxZoomPreference(19.0)
            map.setStyle(Style.Builder().fromJson(MapStyle.json())) { s -> layers(s); control.ready = true; if (tilted) control.lean(true, 0) }
            map.addOnCameraMoveStartedListener { why -> if (why == MapLibreMap.OnCameraMoveStartedListener.REASON_API_GESTURE) control.moved = true }
            map.addOnCameraIdleListener { control.rested++ }
            map.addOnCameraMoveListener { map.cameraPosition.let { control.bearing = it.bearing.toFloat(); if (it.tilt > 12) control.city(true) else if (it.tilt < 6) control.city(false) } }
            map.addOnMapClickListener { p ->
                val c = map.projection.toScreenLocation(p)
                val hits = map.queryRenderedFeatures(RectF(c.x - touch, c.y - touch, c.x + touch, c.y + touch), "tops-pill", "tops-dot", "dots", "clusters")
                val near = hits.minByOrNull { f ->
                    val g = f.geometry() as? Point ?: return@minByOrNull Float.MAX_VALUE
                    val s = map.projection.toScreenLocation(LatLng(g.latitude(), g.longitude()))
                    // Where the marker is drawn, not where the machine stands.
                    val aside = if (f.hasProperty("shift")) f.getProperty("shift").asJsonArray else null
                    val step = density.density * size(map.cameraPosition.zoom)
                    val dx = s.x + (aside?.get(0)?.asFloat ?: 0f) * step - c.x; val dy = s.y + (aside?.get(1)?.asFloat ?: 0f) * step - c.y
                    dx * dx + dy * dy
                }
                when {
                    near == null -> map.queryRenderedFeatures(RectF(c.x - 8, c.y - 8, c.x + 8, c.y + 8), "malls").firstOrNull()?.let { enter(it.getStringProperty("id")) } ?: empty()
                    near.hasProperty("point_count") -> {
                        val g = near.geometry() as Point
                        val deeper = map.style?.getSourceAs<GeoJsonSource>("spots")?.getClusterExpansionZoom(near)?.toDouble() ?: (map.cameraPosition.zoom + 2)
                        map.animateCamera(CameraUpdateFactory.newLatLngZoom(LatLng(g.latitude(), g.longitude()), (deeper + 0.4).coerceAtMost(17.0)), 500)
                    }
                    else -> pick(near.getStringProperty("id"))
                }
                true
            }
            map.addOnMapLongClickListener { p -> hold(p.latitude, p.longitude); true }
        }
        onDispose {
            owner.lifecycle.removeObserver(watch)
            control.map = null; control.view = null; control.ready = false; control.drawn = false
            view.onPause(); view.onStop(); view.onDestroy()
        }
    }
    AndroidView({ view }, modifier)

    if (!control.ready) return
    LaunchedEffect(Unit) { kotlinx.coroutines.delay(1_500); control.drawn = true }

    // The few that carry a time stand apart from the clusters.
    val tops = remember(answer) { (answer.offers.filter { it.usable }.filter { it.op == Op.DEPOSIT }.sortedBy { it.cost }.take(4) + listOfNotNull(answer.nearest, answer.atm?.let { a -> answer.offers.firstOrNull { it.spot.id == a.spot.id } })).distinctBy { it.spot.id } }
    val apart = remember(tops, picked?.spot?.id) { (tops.map { it.spot.id } + listOfNotNull(picked?.spot?.id)).toSet() }
    val fan by produceState(emptyMap<String, Pair<Float, Float>>(), spots) { value = withContext(Dispatchers.Default) { fan(spots.orEmpty()) } }
    LaunchedEffect(spots, apart, account, amount, fan) {
        val list = spots ?: return@LaunchedEffect
        val data = withContext(Dispatchers.Default) {
            val now = nowMinutes()
            // Thousands of machines share a few dozen timetables.
            val open = HashMap<String, Boolean>()
            FeatureCollection.fromFeatures(list.filter { it.id !in apart }.map { s ->
                val look = s.points.filter { it.does(s.op) }.ifEmpty { s.points }.minOf { p -> Look.of(bank?.fee(p, account, s.op)?.at(amount)) }
                val dim = s.points.all { p -> p.out || p.hours?.let { h -> open.getOrPut(h) { WeekHours.parse(h)?.at(now)?.open == Open.NO } } == true }
                Feature.fromGeometry(at(s.lat, s.lon)).apply {
                    addStringProperty("id", s.id); addStringProperty("icon", MapArt.dotName(look, s.points.first().sign, s.op, dim)); shift("shift", fan[s.id])
                    addNumberProperty("free", if (look == Look.FREE) 1 else 0); addNumberProperty("paid", if (look == Look.PAID) 1 else 0)
                }
            })
        }
        control.fill("spots", data)
    }
    LaunchedEffect(tops, picked?.spot?.id, answer.extra, fan) {
        control.fill("tops", FeatureCollection.fromFeatures(tops.filter { it.spot.id != picked?.spot?.id }.mapIndexed { i, o ->
            val look = Look.of(o.fee)
            Feature.fromGeometry(at(o.point.lat, o.point.lon)).apply {
                addStringProperty("id", o.point.id); addStringProperty("icon", MapArt.dotName(look, o.point.sign, o.op, !o.usable))
                shift("shift", fan[o.spot.id]); shift("lift", fan[o.spot.id], up = 18f)
                addStringProperty("pill", "pill:${look.name}:" + (answer.extra[o.spot.id]?.let { "+$it min" } ?: ((if (o.way.exact) "" else "ok. ") + "${o.minutes} min")))
                addNumberProperty("rank", i)
            }
        }))
    }
    // The chosen one swells out of its marker into a pin.
    val swell = remember { Animatable(0f) }
    LaunchedEffect(picked?.let { Triple(it.point.id, it.point.lat to it.point.lon, Look.of(it.fee)) }) {
        val o = picked
        if (o == null) { swell.animateTo(0f, tween(140)); control.fill("pick", nothing); return@LaunchedEffect }
        control.fill("pick", FeatureCollection.fromFeature(Feature.fromGeometry(at(o.point.lat, o.point.lon)).apply { addStringProperty("icon", MapArt.pinName(Look.of(o.fee), o.point.sign)) }))
        swell.snapTo(if (calm) 1f else 0.35f); swell.animateTo(1f, Motion.fastSpatial())
    }
    LaunchedEffect(Unit) { androidx.compose.runtime.snapshotFlow { swell.value }.collect { control.map?.style?.getLayer("pick")?.setProperties(iconSize(it)) } }
    // In the colour of the machine it leads to.
    val look = Look.of((picked ?: answer.best)?.fee)
    LaunchedEffect(line, look) {
        for (id in listOf("line", "onwards")) control.map?.style?.getLayer(id)?.setProperties(lineColor(look.color.toArgb()))
        listOf("line", "onwards").forEachIndexed { i, id ->
            control.fill(id, line.getOrNull(i)?.takeIf { it.size >= 4 }?.let { l -> FeatureCollection.fromFeature(Feature.fromGeometry(LineString.fromLngLats((l.indices step 2).map { at(l[it], l[it + 1]) }))) } ?: nothing)
        }
    }
    // Beyond the building, where no machine covers it. Under the pin of a machine inside, the name of the mall would only be in the way.
    LaunchedEffect(malls, picked?.spot?.id) { control.fill("malls", FeatureCollection.fromFeatures(malls.filter { picked == null || !it.holds(picked.spot.lat, picked.spot.lon) }.map { m -> Feature.fromGeometry(at(m.north, m.lon)).apply { addStringProperty("id", "${m.id}"); addStringProperty("icon", "mall:${m.name}") } })) }
    LaunchedEffect(around) { control.fill("from", around?.let { one(it.lat, it.lon) } ?: nothing) }
    LaunchedEffect(towards) { control.fill("to", towards?.let { one(it.lat, it.lon) } ?: nothing) }

    // The owner's dot glides between fixes instead of jumping.
    val last = remember { arrayOfNulls<Fix>(1) }
    LaunchedEffect(fix) {
        val to = fix
        if (to == null) { control.fill("me", nothing); control.fill("near", nothing); last[0] = null; return@LaunchedEffect }
        control.fill("near", if (to.accuracy < 25) nothing else FeatureCollection.fromFeature(Feature.fromGeometry(ring(to))))
        val from = last[0] ?: to
        fun put(t: Float) { control.fill("me", one(from.lat + (to.lat - from.lat) * t, from.lon + (to.lon - from.lon) * t)) }
        if (calm || from == to || tend.core.cash.metres(from.lat, from.lon, to.lat, to.lon) > 300) put(1f)
        else animate(0f, 1f, animationSpec = tween(900, easing = LinearOutSlowInEasing)) { v, _ -> put(v) }
        last[0] = to
    }
    LaunchedEffect(heading) { heading.collect { control.map?.style?.getLayer("cone")?.setProperties(iconRotate(it), iconSize(1f)) } }
}

/** How sure the phone is of its position. */
private fun ring(f: Fix): Polygon = Polygon.fromLngLats(listOf((0..48).map { i ->
    val a = i * 2 * PI / 48
    at(f.lat + f.accuracy * cos(a) / 111_195, f.lon + f.accuracy * sin(a) / (111_195 * cos(f.lat * PI / 180)))
}))

private fun layers(s: Style) {
    for (id in listOf("line", "onwards", "near", "me", "tops", "pick", "from", "to", "malls", "walker")) s.addSource(GeoJsonSource(id))
    s.addSource(GeoJsonSource("spots", nothing, GeoJsonOptions().withCluster(true).withClusterRadius(48).withClusterMaxZoom(13)
        .withClusterProperty("free", sum(accumulated(), get("free")), get("free"))
        .withClusterProperty("paid", sum(accumulated(), get("paid")), get("paid"))))
    val blue = Tones.fill(androidx.compose.ui.graphics.Color(0xFF3D8BFF)).toArgb()
    val small = interpolate(exponential(1f), zoom(), *sizes.map { stop(it.first, it.second) }.toTypedArray())
    s.addLayer(FillLayer("near", "near").withProperties(fillColor(blue), fillOpacity(0.14f)))
    // The walk: a dark bed under a bright line, so it reads over any street.
    s.addLayer(LineLayer("onwards", "onwards").withProperties(lineWidth(4f), lineCap(Property.LINE_CAP_ROUND), lineJoin(Property.LINE_JOIN_ROUND), lineOpacity(0.5f)))
    s.addLayer(LineLayer("line-bed", "line").withProperties(lineColor(Tok.bgTop.toArgb()), lineWidth(10f), lineCap(Property.LINE_CAP_ROUND), lineJoin(Property.LINE_JOIN_ROUND), lineOpacity(0.85f)))
    s.addLayer(LineLayer("line", "line").withProperties(lineColor(Look.FREE.color.toArgb()), lineWidth(5.5f), lineCap(Property.LINE_CAP_ROUND), lineJoin(Property.LINE_JOIN_ROUND)))
    s.addLayer(SymbolLayer("malls", "malls").withProperties(iconImage(get("icon")), iconAnchor(Property.ICON_ANCHOR_BOTTOM), iconAllowOverlap(true), iconIgnorePlacement(true)).apply { minZoom = 14.8f })
    s.addLayer(SymbolLayer("clusters", "spots").withFilter(has("point_count")).withProperties(
        iconImage(concat(literal("c:"), switchCase(toBool(get("free")), literal(Look.FREE.name), toBool(get("paid")), literal(Look.PAID.name), literal(Look.UNKNOWN.name)), literal(":"), text(get("point_count_abbreviated")))),
        iconAllowOverlap(true), iconIgnorePlacement(true)))
    s.addLayer(SymbolLayer("dots", "spots").withFilter(not(has("point_count"))).withProperties(iconImage(get("icon")), shift("shift"), iconAllowOverlap(true), iconIgnorePlacement(true), iconSize(small)))
    s.addLayer(SymbolLayer("cone", "me").withProperties(iconImage("cone"), iconSize(0f), iconAllowOverlap(true), iconIgnorePlacement(true), iconRotationAlignment(Property.ICON_ROTATION_ALIGNMENT_MAP)))
    s.addLayer(SymbolLayer("me", "me").withProperties(iconImage("me"), iconAllowOverlap(true), iconIgnorePlacement(true)))
    s.addLayer(SymbolLayer("tops-dot", "tops").withProperties(iconImage(get("icon")), shift("shift"), iconAllowOverlap(true), iconIgnorePlacement(true), iconSize(small)).apply { minZoom = 10f })
    // Times that would cover each other give way to the better one; the markers under them stay.
    s.addLayer(SymbolLayer("tops-pill", "tops").withProperties(iconImage(get("pill")), iconAnchor(Property.ICON_ANCHOR_BOTTOM), shift("lift"), iconPadding(4f), symbolSortKey(get("rank"))).apply { minZoom = 10f })
    // Placed before the times, so none of them covers the place asked about.
    s.addLayer(SymbolLayer("from", "from").withProperties(iconImage("from"), iconAllowOverlap(true)))
    s.addLayer(SymbolLayer("to", "to").withProperties(iconImage("to"), iconAllowOverlap(true)))
    s.addLayer(SymbolLayer("pick", "pick").withProperties(iconImage(get("icon")), iconAnchor(Property.ICON_ANCHOR_BOTTOM), iconOffset(arrayOf(0f, MapArt.PIN_FOOT)), iconAllowOverlap(true), iconIgnorePlacement(true)))
    s.addLayer(SymbolLayer("walker", "walker").withProperties(iconImage("walker"), iconAllowOverlap(true), iconIgnorePlacement(true)))
}
