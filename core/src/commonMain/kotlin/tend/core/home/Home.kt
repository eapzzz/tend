package tend.core.home

import kotlin.math.roundToInt
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonObject

/** What a thing in the house is for the hand that reaches for it. */
enum class Kind { LIGHT, SWITCH, COVER, MEDIA, CLIMATE, RUN, SENSOR }

/** One entity of Home Assistant as it is now. */
@Serializable
data class Thing(val id: String, val state: String, val attrs: JsonObject = JsonObject(emptyMap())) {
    val domain get() = id.substringBefore('.')
    val kind: Kind? get() = KINDS[domain]
    val name get() = text("friendly_name") ?: id.substringAfter('.').replace('_', ' ')
    val here get() = state != "unavailable"
    val on get() = when (kind) {
        Kind.COVER -> state == "open" || state == "opening"
        Kind.MEDIA -> here && state !in setOf("off", "standby", "unknown")
        Kind.CLIMATE -> here && state != "off"
        else -> state == "on"
    }

    fun text(key: String): String? = (attrs[key] as? JsonPrimitive)?.takeIf { it !is JsonNull }?.contentOrNull
    fun num(key: String): Double? = (attrs[key] as? JsonPrimitive)?.doubleOrNull
    fun flag(key: String): Boolean? = (attrs[key] as? JsonPrimitive)?.booleanOrNull
    fun list(key: String): List<String> = (attrs[key] as? JsonArray)?.mapNotNull { (it as? JsonPrimitive)?.contentOrNull }.orEmpty()
    private fun can(bit: Int) = ((num("supported_features") ?: 0.0).toInt() and bit) != 0

    // Lights
    private val modes get() = list("supported_color_modes")
    val dims get() = kind == Kind.LIGHT && modes.any { it != "onoff" }
    val warms get() = "color_temp" in modes
    val colours get() = modes.any { it in setOf("hs", "rgb", "rgbw", "rgbww", "xy") }
    /** 0–100; a light that is on but does not say how bright counts as full. */
    val brightness: Int get() = if (!on) 0 else num("brightness")?.let { (it * 100 / 255).roundToInt().coerceIn(1, 100) } ?: 100
    val kelvin: Int? get() = if (text("color_mode") == "color_temp") num("color_temp_kelvin")?.roundToInt() else null
    val kelvins: IntRange get() = (num("min_color_temp_kelvin")?.roundToInt() ?: 2000)..(num("max_color_temp_kelvin")?.roundToInt() ?: 6500)
    /** The light's own colour, as Home Assistant works it out, also for white. */
    val rgb: Int? get() = (attrs["rgb_color"] as? JsonArray)?.mapNotNull { (it as? JsonPrimitive)?.doubleOrNull?.roundToInt() }?.takeIf { it.size == 3 }
        ?.let { (r, g, b) -> (r shl 16) or (g shl 8) or b } ?: kelvin?.let(::rgbOf)

    // Covers
    val places get() = kind == Kind.COVER && can(4)
    /** 0 is shut, 100 wide open. */
    val position: Int get() = num("current_position")?.roundToInt() ?: if (on) 100 else 0

    // Media
    val playing get() = state == "playing"
    val volume: Int? get() = num("volume_level")?.let { (it * 100).roundToInt() }
    val muted get() = flag("is_volume_muted") == true
    val volumeSet get() = can(4)
    val skips get() = can(32)
    val title get() = text("media_title")
    val under get() = text("media_artist") ?: text("media_series_title") ?: text("app_name")

    // Climate
    val target: Double? get() = num("temperature")
    val now: Double? get() = num("current_temperature")
    val step get() = num("target_temp_step") ?: 0.5

    companion object {
        private val KINDS = mapOf(
            "light" to Kind.LIGHT, "switch" to Kind.SWITCH, "input_boolean" to Kind.SWITCH, "fan" to Kind.SWITCH, "humidifier" to Kind.SWITCH,
            "cover" to Kind.COVER, "media_player" to Kind.MEDIA, "climate" to Kind.CLIMATE,
            "scene" to Kind.RUN, "script" to Kind.RUN, "button" to Kind.RUN, "input_button" to Kind.RUN,
            "sensor" to Kind.SENSOR, "binary_sensor" to Kind.SENSOR,
        )
    }
}

/** A service call; [id] is the entity it is for. */
@Serializable
data class Act(val domain: String, val service: String, val id: String? = null, val data: JsonObject = JsonObject(emptyMap()))

/** What can be asked of a thing, in Home Assistant's words. */
object Acts {
    private fun of(id: String, service: String, vararg data: Pair<String, JsonElement>) = Act(id.substringBefore('.'), service, id, JsonObject(data.toMap()))
    private fun n(v: Number) = JsonPrimitive(v)

    fun power(t: Thing, on: Boolean): Act = when (t.kind) {
        Kind.COVER -> of(t.id, if (on) "open_cover" else "close_cover")
        else -> of(t.id, if (on) "turn_on" else "turn_off")
    }
    /** The one thing a tap means. Null for what only shows. */
    fun tap(t: Thing): Act? = when (t.kind) {
        Kind.RUN -> of(t.id, if (t.domain in setOf("button", "input_button")) "press" else "turn_on")
        Kind.SENSOR, null -> null
        else -> power(t, !t.on)
    }
    fun brightness(t: Thing, percent: Int) = if (percent <= 0) power(t, false) else of(t.id, "turn_on", "brightness_pct" to n(percent.coerceAtMost(100)))
    /** [percent] of its warmest light, for eyes that were shut a moment ago. */
    fun glow(t: Thing, percent: Int) = brightness(t, percent).let { if (t.warms && percent > 0) it.copy(data = JsonObject(it.data + ("color_temp_kelvin" to n(t.kelvins.first)))) else it }
    fun warmth(t: Thing, kelvin: Int) = of(t.id, "turn_on", "color_temp_kelvin" to n(kelvin))
    fun colour(t: Thing, hue: Int, saturation: Int) = of(t.id, "turn_on", "hs_color" to JsonArray(listOf(n(hue), n(saturation))))
    fun position(t: Thing, percent: Int) = of(t.id, "set_cover_position", "position" to n(percent.coerceIn(0, 100)))
    fun halt(t: Thing) = of(t.id, "stop_cover")
    fun play(t: Thing) = of(t.id, "media_play_pause")
    fun next(t: Thing) = of(t.id, "media_next_track")
    fun previous(t: Thing) = of(t.id, "media_previous_track")
    fun volume(t: Thing, percent: Int) = of(t.id, "volume_set", "volume_level" to n(percent.coerceIn(0, 100) / 100.0))
    fun louder(t: Thing, up: Boolean) = of(t.id, if (up) "volume_up" else "volume_down")
    fun mute(t: Thing) = of(t.id, "volume_mute", "is_volume_muted" to JsonPrimitive(!t.muted))
    fun source(t: Thing, name: String) = of(t.id, "select_source", "source" to JsonPrimitive(name))
    fun warm(t: Thing, degrees: Double) = of(t.id, "set_temperature", "temperature" to n(degrees))
    fun key(remote: String, key: String) = of(remote, "send_command", "command" to JsonPrimitive(key))
}

/** How [t] will look once [act] is done, so the screen answers the finger and not the network. */
fun Thing.after(act: Act): Thing {
    if (act.id != id) return this
    fun has(k: String) = act.data[k]
    fun with(state: String, vararg more: Pair<String, JsonElement?>) = copy(state = state, attrs = JsonObject(attrs + more.mapNotNull { (k, v) -> v?.let { k to it } }))
    return when (act.service) {
        "turn_on" -> when (kind) {
            Kind.LIGHT -> with(
                "on",
                "brightness" to has("brightness_pct")?.let { JsonPrimitive(((it as JsonPrimitive).doubleOrNull!! * 255 / 100).roundToInt()) },
                "color_temp_kelvin" to has("color_temp_kelvin"),
                "color_mode" to if (has("color_temp_kelvin") != null) JsonPrimitive("color_temp") else if (has("hs_color") != null) JsonPrimitive("hs") else null,
                "rgb_color" to (has("color_temp_kelvin")?.let { rgbOf((it as JsonPrimitive).doubleOrNull!!.roundToInt()) } ?: (has("hs_color") as? JsonArray)?.let { hs -> rgbOf((hs[0] as JsonPrimitive).doubleOrNull!!, (hs[1] as JsonPrimitive).doubleOrNull!!) })
                    ?.let { c -> JsonArray(listOf(c shr 16 and 255, c shr 8 and 255, c and 255).map(::JsonPrimitive)) },
            )
            Kind.RUN -> this
            Kind.MEDIA, Kind.CLIMATE -> if (on) this else copy(state = if (kind == Kind.MEDIA) "on" else "heat")
            else -> copy(state = "on")
        }
        "turn_off" -> copy(state = "off")
        "open_cover" -> with("opening", "current_position" to if (places) JsonPrimitive(100) else null)
        "close_cover" -> with("closing", "current_position" to if (places) JsonPrimitive(0) else null)
        "set_cover_position" -> with(if ((has("position") as JsonPrimitive).doubleOrNull == 0.0) "closed" else "open", "current_position" to has("position"))
        "media_play_pause" -> copy(state = if (playing) "paused" else "playing")
        "volume_set" -> with(state, "volume_level" to has("volume_level"), "is_volume_muted" to JsonPrimitive(false))
        "volume_mute" -> with(state, "is_volume_muted" to has("is_volume_muted"))
        "select_source" -> with(state, "source" to has("source"))
        "set_temperature" -> with(state, "temperature" to has("temperature"))
        else -> this
    }
}

/** Whether the house has got as far as [hope], give or take what a device rounds. */
fun Thing.meets(hope: Thing): Boolean {
    fun near(a: Int?, b: Int?, by: Int) = a == null || b == null || kotlin.math.abs(a - b) <= by
    if (on != hope.on) return false
    return when (kind) {
        Kind.LIGHT -> !on || near(brightness, hope.brightness, 3) && near(kelvin, hope.kelvin, 150)
        Kind.COVER -> !places || near(position, hope.position, 3)
        Kind.MEDIA -> playing == hope.playing && near(volume, hope.volume, 2) && muted == hope.muted
        Kind.CLIMATE -> target == hope.target
        else -> true
    }
}

/** The states Home Assistant keeps sending (subscribe_entities): everything first, then only what changed. */
object Flow {
    fun apply(known: Map<String, Thing>, event: JsonObject): Map<String, Thing> {
        val next = known.toMutableMap()
        (event["a"] as? JsonObject)?.forEach { (id, e) -> e as JsonObject; next[id] = Thing(id, (e["s"] as? JsonPrimitive)?.contentOrNull.orEmpty(), e["a"] as? JsonObject ?: JsonObject(emptyMap())) }
        (event["c"] as? JsonObject)?.forEach { (id, e) ->
            val was = next[id] ?: return@forEach
            val plus = e.jsonObject["+"] as? JsonObject
            val minus = (e.jsonObject["-"] as? JsonObject)?.get("a") as? JsonArray
            next[id] = Thing(
                id, (plus?.get("s") as? JsonPrimitive)?.contentOrNull ?: was.state,
                JsonObject(was.attrs - minus.orEmpty().mapNotNull { (it as? JsonPrimitive)?.contentOrNull }.toSet() + (plus?.get("a") as? JsonObject).orEmpty()),
            )
        }
        (event["r"] as? JsonArray)?.forEach { (it as? JsonPrimitive)?.contentOrNull?.let(next::remove) }
        return next
    }
}

/** White of a given temperature (Tanner Helland's fit), for lights that do not say their colour. */
fun rgbOf(kelvin: Int): Int {
    val t = kelvin.coerceIn(1000, 12000) / 100.0
    fun c(v: Double) = v.roundToInt().coerceIn(0, 255)
    val r = if (t <= 66) 255 else c(329.698727446 * kotlin.math.exp(-0.1332047592 * kotlin.math.ln(t - 60)))
    val g = if (t <= 66) c(99.4708025861 * kotlin.math.ln(t) - 161.1195681661) else c(288.1221695283 * kotlin.math.exp(-0.0755148492 * kotlin.math.ln(t - 60)))
    val b = if (t >= 66) 255 else if (t <= 19) 0 else c(138.5177312231 * kotlin.math.ln(t - 10) - 305.0447927307)
    return (r shl 16) or (g shl 8) or b
}

/** Full brightness; hue in degrees, saturation in percent. */
fun rgbOf(hue: Double, saturation: Double): Int {
    val s = saturation / 100
    fun f(n: Int): Int { val k = (n + hue / 60) % 6; return ((1 - s * minOf(k, 4 - k, 1.0).coerceAtLeast(0.0)) * 255).roundToInt() }
    return (f(5) shl 16) or (f(3) shl 8) or f(1)
}

internal fun obj(vararg p: Pair<String, Any?>) = buildJsonObject {
    p.forEach { (k, v) -> when (v) { null -> Unit; is Number -> put(k, JsonPrimitive(v)); is Boolean -> put(k, JsonPrimitive(v)); is JsonElement -> put(k, v); else -> put(k, JsonPrimitive(v.toString())) } }
}
