package tend.core.home

import kotlinx.serialization.Serializable
import tend.core.IconCatalog
import tend.core.Pl
import tend.core.foldPl

/** A thing the owner keeps at hand, with a name and a symbol of its own if they gave it one. */
@Serializable
data class Pick(val id: String, val name: String? = null, val glyph: String? = null, /** The remote control that belongs to this TV. */ val remote: String? = null)

/** Something in the house that could be kept at hand. */
data class Found(val thing: Thing, val area: String?, val remote: String? = null)

private val LAMP = Regex("(^|[^a-z])(lamp|light|ledy?(?![a-z])|swiatl|zarowk|kinkiet|girland)")
/** A light, or a plug with a lamp in it: to the eye they are the same. */
val Thing.shines: Boolean get() = kind == Kind.LIGHT || kind == Kind.SWITCH && text("device_class") != "outlet" && LAMP.containsMatchIn(name.foldPl())

/** The symbol of a thing nobody chose one for. */
val Thing.glyph: String get() {
    Room.glyph(id)?.let { return it }
    val what = text("device_class")
    val word = IconCatalog.guess(name)
    return when (kind) {
        Kind.LIGHT -> word?.takeIf { it in LAMPS } ?: "lightbulb"
        Kind.SWITCH -> when { shines -> "lightbulb"; domain == "fan" -> "mode_fan"; domain == "humidifier" -> "water_drop"; what == "outlet" -> "outlet"; else -> word ?: "power_settings_new" }
        Kind.COVER -> when (what) { "garage" -> "garage"; "door", "gate" -> "door_open"; "window" -> "window"; "curtain" -> "curtains"; else -> "blinds" }
        Kind.MEDIA -> if (what == "tv" || name.lowercase().split(' ', '-', '_').any { it == "tv" || it.startsWith("telewizor") }) "tv" else "speaker"
        Kind.CLIMATE -> "thermostat"
        Kind.RUN -> word ?: if (domain == "scene") "auto_awesome" else "play_arrow"
        Kind.SENSOR, null -> when (what) { "temperature" -> "thermostat"; "humidity", "moisture" -> "water_drop"; "door", "garage_door", "opening" -> "door_open"; "window" -> "window"; "motion", "occupancy", "presence" -> "sensors"; "power", "energy", "battery", "voltage" -> "bolt"; else -> word ?: "sensors" }
    }
}
private val LAMPS = setOf("bed", "nightlight", "kitchen", "bathtub", "light", "table_lamp")

/** What is going on among [things], for a line under the name of the house. */
fun told(things: Collection<Thing>): String {
    val lights = things.filter { it.shines && it.on }
    val open = things.count { it.kind == Kind.COVER && it.on }
    val plays = things.firstOrNull { it.kind == Kind.MEDIA && it.playing }
    return listOfNotNull(
        when (lights.size) { 0 -> if (things.any { it.shines }) "Światła zgaszone" else null; 1 -> "Świeci 1 światło"; else -> "${Pl.plural(lights.size.toLong(), "Świeci", "Świecą", "Świeci")} ${lights.size} ${Pl.plural(lights.size.toLong(), "światło", "światła", "świateł")}" },
        plays?.let { "gra ${it.title ?: it.name}" },
        if (open > 0) "$open ${Pl.plural(open.toLong(), "roleta otwarta", "rolety otwarte", "rolet otwartych")}" else null,
    ).joinToString(" · ").replaceFirstChar { it.uppercase() }
}

/** What to put at hand before the owner has chosen anything: enough to be useful, little enough to fit under a thumb. */
fun suggest(found: List<Found>, room: Room?): List<Pick> {
    val by = found.associateBy { it.thing.id }
    val own = room?.things.orEmpty().filter { it in by }.map { Pick(it, remote = room?.remote(it)) }
    if (own.isNotEmpty()) return Room.routines.map { Pick(it.first.id) } + own
    fun some(kind: Kind, n: Int) = found.filter { it.thing.kind == kind && it.thing.here }.take(n).map { Pick(it.thing.id, remote = it.remote) }
    return found.filter { it.thing.domain == "scene" }.take(6).map { Pick(it.thing.id) } + some(Kind.LIGHT, 6) + some(Kind.MEDIA, 2)
}
