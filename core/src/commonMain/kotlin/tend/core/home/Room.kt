package tend.core.home

import kotlin.math.roundToInt
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull

/**
 * The owner's own room controller in Home Assistant (the service bedroom_home.command). It runs
 * longer routines over the same lamps and TV, so a lamp switched behind its back would be switched
 * back by a routine in progress. Where it is there, everything it looks after goes through it, and
 * its routines stand next to scenes. Homes without it never notice.
 */
class Room(view: JsonObject) {
    private val roles: Map<String, String> = (view["entities"] as? JsonObject).orEmpty().entries.mapNotNull { (role, id) -> (id as? JsonPrimitive)?.contentOrNull?.let { it to role } }.toMap()
    private val media = view["media"] as? JsonObject
    private fun media(key: String) = (media?.get(key) as? JsonPrimitive)?.contentOrNull
    /** Which session runs on the TV: netflix, spotify, tv, or null. */
    val session: String? = media("kind")?.takeIf { it != "none" }
    val busy = session != null && media("phase") != "ready"
    /** What it looks after, in the order people reach for it. */
    val things: List<String> = listOf("desk", "back", "tv").mapNotNull { role -> roles.entries.firstOrNull { it.value == role }?.key }
    /** The remote control of the TV [id], when that is this room's TV. */
    fun remote(id: String): String? = if (roles[id] == "tv") roles.entries.firstOrNull { it.value == "remote" }?.key else null
    /** Whether the routine [id] is the one running now. */
    fun runs(id: String) = session != null && id == PREFIX + session

    /** The same wish in the controller's words, or as it was when the controller has no say in it. */
    fun hand(act: Act): Act {
        val role = roles[act.id] ?: return act
        fun n(key: String) = (act.data[key] as? JsonPrimitive)?.doubleOrNull
        return when (act.service) {
            "turn_on", "turn_off" -> when (role) {
                "desk", "back" -> if (act.data.keys.any { it != "brightness_pct" && it != "color_temp_kelvin" }) act
                else command("light", "role" to role, "on" to (act.service == "turn_on"), "brightness" to n("brightness_pct")?.roundToInt(), "kelvin" to n("color_temp_kelvin")?.roundToInt())
                "tv" -> command(if (act.service == "turn_on") "tv" else "end")
                else -> act
            }
            "volume_set" -> if (role == "tv") command("volume", "value" to (n("volume_level")!! * 100).roundToInt()) else act
            "volume_up", "volume_down" -> if (role == "tv") command("volume_delta", "direction" to if (act.service == "volume_up") 1 else -1) else act
            "volume_mute" -> if (role == "tv") command("mute") else act
            "send_command" -> if (role == "remote") KEYS[(act.data["command"] as? JsonPrimitive)?.contentOrNull]?.let { command("remote", "key" to it) } ?: act else act
            else -> act
        }
    }

    companion object {
        const val STATE = "sensor.bedroom_home"
        const val DOMAIN = "bedroom_home"
        private const val PREFIX = "$DOMAIN."

        fun of(things: Map<String, Thing>): Room? = (things[STATE]?.attrs?.get("view") as? JsonObject)?.let(::Room)

        private fun command(action: String, vararg parameters: Pair<String, Any?>) = Act(DOMAIN, "command", data = obj("action" to action, "parameters" to obj(*parameters)))

        private val KEYS = mapOf(
            "DPAD_UP" to "UP", "DPAD_DOWN" to "DOWN", "DPAD_LEFT" to "LEFT", "DPAD_RIGHT" to "RIGHT", "DPAD_CENTER" to "OK", "BACK" to "BACK", "HOME" to "HOME",
            "MENU" to "MENU", "MEDIA_REWIND" to "REWIND", "MEDIA_FAST_FORWARD" to "FORWARD",
        )

        /** Routines as things to run, so the rest of Dom needs to know nothing about them. */
        val routines: List<Pair<Thing, String>> = listOf(
            Triple("normal", "Światło", "lightbulb"), Triple("lights_off", "Ciemno", "light_off"), Triple("netflix", "Netflix", "movie"), Triple("spotify", "Spotify", "music_note"),
            Triple("tv", "Telewizor", "tv"), Triple("intermission", "Światło w kinie", "theaters"), Triple("night_light", "Nocne światło", "nightlight"),
            Triple("end_normal", "Koniec seansu", "stop"), Triple("good_night", "Dobranoc", "bedtime"), Triple("room_off", "Wychodzę", "door_open"),
        ).map { (action, name, glyph) -> Thing("$PREFIX$action", "", obj("friendly_name" to name)) to glyph }

        fun isRoutine(id: String) = id.startsWith(PREFIX)
        fun routine(id: String): Thing? = routines.firstOrNull { it.first.id == id }?.first
        fun glyph(id: String) = routines.firstOrNull { it.first.id == id }?.second
        fun run(id: String): Act = command(id.removePrefix(PREFIX))
    }
}
