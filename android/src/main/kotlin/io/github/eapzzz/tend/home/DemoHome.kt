package io.github.eapzzz.tend.home

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import tend.core.home.Act
import tend.core.home.Found
import tend.core.home.Pick
import tend.core.home.Thing
import tend.core.home.after

/** A made-up flat for the demo: everything in it answers at once. */
class DemoHome(private val scope: CoroutineScope) : HomeSource {
    private fun thing(id: String, state: String, attrs: String) = Thing(id, state, Json.parseToJsonElement("{$attrs}") as JsonObject)
    private val white = """"supported_color_modes":["color_temp","hs"],"color_mode":"color_temp","min_color_temp_kelvin":2000,"max_color_temp_kelvin":6500"""
    private val all = listOf(
        "Salon" to thing("light.biurko", "on", """"friendly_name":"Lampka na biurku","brightness":170,"color_temp_kelvin":2900,$white"""),
        "Salon" to thing("light.sofa", "off", """"friendly_name":"Lampa przy sofie","brightness":90,"color_temp_kelvin":2400,$white"""),
        "Salon" to thing("media_player.tv", "playing", """"friendly_name":"Telewizor","device_class":"tv","media_title":"Nasza planeta","app_name":"Netflix","volume_level":0.32,"supported_features":20413"""),
        "Salon" to thing("cover.okno", "open", """"friendly_name":"Roleta","device_class":"blind","current_position":70,"supported_features":15"""),
        "Salon" to thing("climate.salon", "heat", """"friendly_name":"Ogrzewanie","temperature":21.5,"current_temperature":20.8,"target_temp_step":0.5"""),
        "Sypialnia" to thing("light.nocna", "off", """"friendly_name":"Lampka nocna","brightness":60,"color_temp_kelvin":2200,$white"""),
        "Kuchnia" to thing("switch.ekspres", "off", """"friendly_name":"Ekspres do kawy","device_class":"outlet""""),
        null to thing("scene.film", "", """"friendly_name":"Film""""),
        null to thing("scene.wieczor", "", """"friendly_name":"Wieczór""""),
        null to thing("scene.poranek", "", """"friendly_name":"Poranek""""),
        null to thing("script.dobranoc", "off", """"friendly_name":"Dobranoc""""),
    )
    /** What each scene does here, so the demo has something to show. */
    private val scenes = mapOf(
        "scene.film" to mapOf("light.biurko" to 0, "light.sofa" to 15, "cover.okno" to 0), "scene.wieczor" to mapOf("light.biurko" to 35, "light.sofa" to 45, "light.nocna" to 30),
        "scene.poranek" to mapOf("light.biurko" to 100, "light.sofa" to 0, "light.nocna" to 0, "cover.okno" to 100, "switch.ekspres" to 1), "script.dobranoc" to mapOf("light.biurko" to 0, "light.sofa" to 0, "light.nocna" to 12, "cover.okno" to 0, "media_player.tv" to 0),
    )

    override val house = MutableStateFlow<House?>(House("Mieszkanie", emptyList()))
    override val line = MutableStateFlow(Line.LIVE)
    override val things = MutableStateFlow(all.associate { it.second.id to it.second })
    override val picks = MutableStateFlow(
        listOf(Pick("scene.film", glyph = "movie"), Pick("scene.wieczor", glyph = "wb_twilight"), Pick("script.dobranoc", glyph = "bedtime"), Pick("scene.poranek", glyph = "sunny")) +
            listOf("light.biurko", "light.sofa", "media_player.tv", "cover.okno", "climate.salon", "switch.ekspres").map { Pick(it, remote = if (it == "media_player.tv") "remote.tv" else null) },
    )
    override val silent = MutableStateFlow<Set<String>>(emptySet())
    override val trouble = MutableSharedFlow<HomeError>()

    override fun keep(picks: List<Pick>) { this.picks.value = picks }
    override fun act(act: Act) {
        things.update { m -> (m[act.id]?.let { m + (it.id to it.after(act).settled()) } ?: m) }
        scenes[act.id]?.forEach { (id, v) ->
            val t = things.value.getValue(id)
            act(when (t.domain) { "light" -> tend.core.home.Acts.brightness(t, v); "cover" -> tend.core.home.Acts.position(t, v); else -> tend.core.home.Acts.power(t, v > 0) })
        }
    }
    private fun Thing.settled() = if (state == "opening") copy(state = "open") else if (state == "closing") copy(state = "closed") else this

    override suspend fun watch(): Nothing = awaitCancellation()
    override suspend fun search() = all.map { (area, t) -> Found(things.value.getValue(t.id), area, if (t.id == "media_player.tv") "remote.tv" else null) }
    override suspend fun signIn(ways: List<String>, name: String, password: String): Doorstep? { house.value = House("Mieszkanie", emptyList()); return null }
    override suspend fun code(at: Doorstep, code: String) {}
    override suspend fun signOut() { scope.launch { house.value = null } }
}
