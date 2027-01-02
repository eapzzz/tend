package tend.core.home

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject

class HomeTest {
    private fun json(s: String) = Json.parseToJsonElement(s).jsonObject
    private val first = Flow.apply(
        emptyMap(),
        json("""{"a":{"light.desk":{"s":"on","a":{"friendly_name":"Lampka","brightness":128,"color_mode":"color_temp","color_temp_kelvin":2700,"min_color_temp_kelvin":2000,"max_color_temp_kelvin":6500,"supported_color_modes":["color_temp","hs"]},"c":"x","lc":1},"switch.tv_lamp":{"s":"off","a":{}}}}"""),
    )
    private val desk get() = first.getValue("light.desk")
    private val lamp get() = first.getValue("switch.tv_lamp")

    @Test fun readsALight() {
        assertEquals(Kind.LIGHT, desk.kind); assertEquals("Lampka", desk.name); assertEquals("tv lamp", lamp.name)
        assertEquals(50, desk.brightness); assertEquals(2700, desk.kelvin); assertEquals(2000..6500, desk.kelvins)
        assertTrue(desk.dims && desk.warms && desk.colours); assertFalse(lamp.dims)
    }

    @Test fun followsChanges() {
        val off = Flow.apply(first, json("""{"c":{"light.desk":{"+":{"s":"off","a":{"color_mode":null}},"-":{"a":["brightness"]}},"light.unknown":{"+":{"s":"on"}}},"r":["switch.tv_lamp"]}"""))
        assertEquals(setOf("light.desk"), off.keys)
        val d = off.getValue("light.desk")
        assertFalse(d.on); assertEquals(0, d.brightness); assertNull(d.num("brightness")); assertEquals("Lampka", d.name)
        assertEquals(desk.attrs, Flow.apply(first, json("""{"c":{"light.desk":{"+":{"lc":5}}}}""")).getValue("light.desk").attrs)
    }

    @Test fun showsTheResultBeforeItComes() {
        assertEquals(30, desk.after(Acts.brightness(desk, 30)).brightness)
        assertFalse(desk.after(Acts.brightness(desk, 0)).on)
        assertEquals(4000, desk.after(Acts.warmth(desk, 4000)).kelvin)
        assertEquals(0xFF0000, desk.after(Acts.colour(desk, 0, 100)).rgb)
        assertEquals(0x00FF00, rgbOf(120.0, 100.0)); assertEquals(0x0000FF, rgbOf(240.0, 100.0)); assertEquals(0xFFFFFF, rgbOf(77.0, 0.0))
        assertEquals(desk, desk.after(Acts.power(lamp, true)), "somebody else's action")
        val blind = Thing("cover.b", "open", json("""{"current_position":40,"supported_features":15}"""))
        assertEquals(0, blind.after(Acts.tap(blind)!!).position); assertEquals(70, blind.after(Acts.position(blind, 70)).position)
        val tv = Thing("media_player.tv", "playing", json("""{"volume_level":0.2,"supported_features":4}"""))
        assertEquals("paused", tv.after(Acts.play(tv)).state); assertEquals(35, tv.after(Acts.volume(tv, 35)).volume)
        assertNull(Acts.tap(Thing("sensor.t", "21")))
        assertEquals("press", Acts.tap(Thing("button.pc", "unknown"))?.service)
    }

    @Test fun leavesTheRoomToItsController() {
        val room = Room(json("""{"entities":{"desk":"light.desk","back":"switch.tv_lamp","tv":"media_player.tv","remote":"remote.tv"},"media":{"kind":"netflix","phase":"ready"}}"""))
        fun said(a: Act) = room.hand(a).let { it.domain to it.data.toString() }
        assertEquals("bedroom_home" to """{"action":"light","parameters":{"role":"desk","on":true,"brightness":30}}""", said(Acts.brightness(desk, 30)))
        assertEquals("bedroom_home" to """{"action":"light","parameters":{"role":"back","on":true}}""", said(Acts.tap(lamp)!!))
        assertEquals("light", said(Acts.colour(desk, 20, 90)).first, "it knows no colours")
        val tv = Thing("media_player.tv", "on", json("""{"volume_level":0.2}"""))
        assertEquals("""{"action":"volume","parameters":{"value":35}}""", said(Acts.volume(tv, 35)).second)
        assertEquals("""{"action":"end","parameters":{}}""", said(Acts.power(tv, false)).second)
        assertEquals("""{"action":"remote","parameters":{"key":"OK"}}""", said(Acts.key("remote.tv", "DPAD_CENTER")).second)
        assertEquals("remote", said(Acts.key("remote.tv", "POWER")).first)
        assertEquals("light", said(Acts.power(Thing("light.hall", "off"), true)).first)
        assertEquals("netflix", room.session); assertFalse(room.busy)
        assertEquals("""{"action":"good_night","parameters":{}}""", Room.run("bedroom_home.good_night").data.toString())
    }

    @Test
    fun anAddressGoesOutUnencryptedOnlyInsideTheHouse() {
        listOf("192.168.1.20", "10.0.2.2", "172.20.0.5", "100.90.1.2", "homeassistant.local", "ha", "fd12::1", "[fe80::1]").forEach { assertTrue(Address.near(it), it) }
        listOf("8.8.8.8", "172.32.0.1", "192.169.1.1", "ha.example.com", "local.example.com", "2001:db8::1", "").forEach { assertFalse(Address.near(it), it) }
        assertEquals(listOf("https://ha.example.com"), Address.tries(" ha.example.com/lovelace/0 "))
        assertEquals("http://192.168.1.20:8123", Address.tries("192.168.1.20").first())
        assertEquals(listOf("http://192.168.1.20:80", "https://192.168.1.20:80"), Address.tries("192.168.1.20:80"))
        assertEquals(listOf("https://ha.example.com:8443"), Address.tries("HTTPS://ha.example.com:8443/"))
        assertEquals(listOf("http://192.168.1.20", "http://192.168.1.20:8123", "https://ha.example.com:80"), listOf("http://192.168.1.20:80/", "http://192.168.1.20:8123", "https://ha.example.com:80").map(Address::tidy))
        listOf("http://ha.example.com", "http://192.168.1.20@evil.example", "http://192.168.1.20.evil.example", "", "a b", "ftp://192.168.1.20").forEach { assertEquals(emptyList(), Address.tries(it), it) }
    }

    @Test
    fun theLineTellsWhatIsGoingOn() {
        fun light(n: Int, on: Boolean) = Thing("light.l$n", if (on) "on" else "off")
        assertEquals("Światła zgaszone", told(listOf(light(1, false))))
        assertEquals("Świeci 1 światło · gra Mewy", told(listOf(light(1, true), Thing("media_player.tv", "playing", obj("media_title" to "Mewy")))))
        assertEquals("Świecą 2 światła", told((1..2).map { light(it, true) }))
        assertEquals("Świeci 5 świateł", told((1..5).map { light(it, true) }))
        assertEquals("", told(emptyList()))
        fun plug(name: String, more: String = "") = json("""{"friendly_name":"$name"$more}""").let { Thing("switch.x", "on", it) }
        listOf("Bedroom · Back Lamp", "Światło w szafie", "Lampka", "LED taśma", "Christmas lights").forEach { assertTrue(plug(it).shines, it) }
        listOf("Ekspres", "Flight mode", "Ledger", "Pralka").forEach { assertFalse(plug(it).shines, it) }
        assertEquals("Świeci 1 światło", told(listOf(plug("Lampka"), plug("Ekspres"))))
    }
}
