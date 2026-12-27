package io.github.eapzzz.tend.ui.cash

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import io.github.eapzzz.tend.ui.Tok

/**
 * The map drawn in Tend's own dark surfaces, so it changes with the wallpaper colours like
 * everything else. Data: OpenStreetMap in the OpenMapTiles schema, served by OpenFreeMap.
 */
object MapStyle {
    val land get() = lerp(Tok.bgTop, Tok.control, 0.12f)
    private val green get() = lerp(land, Color(0xFF3F8F5F), 0.20f)
    private val water get() = lerp(Tok.bgTop, Color(0xFF3D7FB8), 0.34f)
    private val building get() = lerp(Tok.bgTop, Tok.control, 0.55f)
    private val street get() = lerp(Tok.bgTop, Tok.text3, 0.26f)
    private val road get() = lerp(Tok.bgTop, Tok.text3, 0.40f)
    private val motorway get() = lerp(Tok.bgTop, Tok.text3, 0.54f)

    private fun Color.css(alpha: Float = 1f) = toArgb().let { "\"rgba(${it shr 16 and 255},${it shr 8 and 255},${it and 255},$alpha)\"" }
    /** Buildings as blocks. */
    const val CITY = "buildings-3d"
    private fun zoom(vararg stops: Pair<Double, Double>, base: Double = 1.4) = """["interpolate",["exponential",$base],["zoom"],${stops.joinToString(",") { "${it.first},${it.second}" }}]"""
    private const val NAME = """["coalesce",["get","name:pl"],["get","name"]]"""
    private fun among(key: String, vararg values: String) = """["match",["get","$key"],[${values.joinToString(",") { "\"$it\"" }}],true,false]"""

    private fun layer(id: String, type: String, source: String, paint: String, layout: String = "", filter: String? = null, min: Double? = null, max: Double? = null) =
        """{"id":"$id","type":"$type","source":"omt","source-layer":"$source",${filter?.let { "\"filter\":$it," }.orEmpty()}${min?.let { "\"minzoom\":$it," }.orEmpty()}${max?.let { "\"maxzoom\":$it," }.orEmpty()}"layout":{$layout},"paint":{$paint}}"""

    private fun line(id: String, color: String, width: String, filter: String, min: Double? = null, dash: String? = null, source: String = "transportation") =
        layer(id, "line", source, """"line-color":$color,"line-width":$width${dash?.let { ",\"line-dasharray\":$it" }.orEmpty()}""", """"line-cap":"${if (dash == null) "round" else "butt"}","line-join":"round"""", filter, min)

    private fun label(id: String, source: String, size: String, color: Color, bold: Boolean = false, filter: String? = null, min: Double? = null, max: Double? = null, extra: String = "", text: String = NAME) =
        layer(id, "symbol", source, """"text-color":${color.css()},"text-halo-color":${land.css(0.92f)},"text-halo-width":1.4""",
            """"text-field":$text,"text-font":["Noto Sans ${if (bold) "Bold" else "Regular"}"],"text-size":$size,"text-max-width":8$extra""", filter, min, max)

    fun json(): String {
        val roads = "\"motorway\",\"trunk\",\"primary\",\"secondary\",\"tertiary\",\"minor\",\"service\""
        fun classes(vararg c: String) = """["all",["!=",["geometry-type"],"Polygon"],${among("class", *c)}]"""
        val layers = listOf(
            """{"id":"land","type":"background","paint":{"background-color":${land.css()}}}""",
            layer("green", "fill", "landcover", """"fill-color":${green.css()},"fill-opacity":0.8""", filter = among("class", "wood", "grass")),
            layer("park", "fill", "park", """"fill-color":${green.css()}"""),
            layer("landuse", "fill", "landuse", """"fill-color":${lerp(land, Tok.text3, 0.06f).css()}""", filter = among("class", "school", "university", "hospital", "cemetery", "stadium", "retail"), min = 12.0),
            layer("water", "fill", "water", """"fill-color":${water.css()}""", filter = """["!=",["get","brunnel"],"tunnel"]"""),
            line("stream", water.css(), zoom(9.0 to 0.6, 16.0 to 5.0), """["!=",["get","brunnel"],"tunnel"]""", source = "waterway"),
            layer("building", "fill", "building", """"fill-color":${building.css()},"fill-opacity":${zoom(13.5 to 0.0, 15.0 to 1.0, base = 1.0)}""", min = 13.5),
            line("rail", Tok.text3.css(0.45f), zoom(10.0 to 0.5, 18.0 to 2.5), among("class", "rail", "transit"), 10.0, "[4,3]"),
            line("path", Tok.text3.css(0.55f), zoom(14.0 to 0.7, 18.0 to 2.6), classes("path", "track"), 14.0, "[2,1.6]"),
            // A darker edge keeps crossings and parallel carriageways apart.
            line("street-edge", land.css(), zoom(12.0 to 1.5, 15.0 to 6.0, 18.0 to 24.0), classes("tertiary", "minor", "service"), 13.0),
            line("street", street.css(), zoom(12.0 to 0.5, 15.0 to 3.4, 18.0 to 18.0), classes("minor", "service"), 12.0),
            line("tertiary", street.css(), zoom(10.0 to 0.6, 15.0 to 5.0, 18.0 to 22.0), classes("tertiary"), 10.0),
            line("road-edge", land.css(), zoom(9.0 to 1.4, 15.0 to 9.5, 18.0 to 31.0), classes("motorway", "trunk", "primary", "secondary"), 11.0),
            line("road", road.css(), zoom(7.0 to 0.5, 11.0 to 1.4, 15.0 to 7.0, 18.0 to 26.0), classes("primary", "secondary"), 7.0),
            line("motorway", motorway.css(), zoom(5.0 to 0.5, 10.0 to 2.0, 15.0 to 8.0, 18.0 to 28.0), classes("motorway", "trunk"), 5.0),
            line("border", Tok.text3.css(0.6f), "1.2", """["all",["==",["get","admin_level"],2],["!=",["get","maritime"],1]]""", dash = "[4,2]", source = "boundary"),
            // Shown while the map leans, see MapControl.city.
            layer(CITY, "fill-extrusion", "building", """"fill-extrusion-color":${lerp(building, Tok.text3, 0.35f).css()},"fill-extrusion-height":["coalesce",["get","render_height"],6],"fill-extrusion-base":["coalesce",["get","render_min_height"],0],"fill-extrusion-opacity":0,"fill-extrusion-opacity-transition":{"duration":500}""", """"visibility":"none"""", min = 14.0),
            label("street-name", "transportation_name", zoom(13.0 to 10.0, 18.0 to 15.0, base = 1.0), Tok.text2, min = 13.5, filter = """["match",["get","class"],[$roads],true,false]""", extra = ""","symbol-placement":"line","text-rotation-alignment":"map","symbol-spacing":320"""),
            label("path-name", "transportation_name", "11", Tok.text3, min = 16.0, filter = among("class", "path"), extra = ""","symbol-placement":"line","text-rotation-alignment":"map""""),
            label("water-name", "water_name", "12", lerp(water, Tok.text, 0.5f)),
            label("river-name", "waterway", "12", lerp(water, Tok.text, 0.5f), min = 12.0, filter = among("class", "river"), extra = ""","symbol-placement":"line","symbol-spacing":420"""),
            label("house", "housenumber", "10", Tok.text3, min = 17.0, text = """["get","housenumber"]"""),
            // Landmarks people steer by; the machines themselves are Tend's own layer above.
            label("poi", "poi", "11", Tok.text3, min = 15.5, filter = """["all",["has","name"],["<=",["get","rank"],14],${among("class", "shop", "grocery", "school", "college", "hospital", "railway", "bus", "park", "museum", "theatre", "stadium", "town_hall", "library", "post", "place_of_worship")}]""", extra = ""","text-padding":10"""),
            label("suburb", "place", zoom(11.0 to 11.0, 15.0 to 15.0, base = 1.0), Tok.text2, bold = true, min = 11.0, max = 16.0, filter = among("class", "suburb", "quarter", "neighbourhood"), extra = ""","text-letter-spacing":0.06,"text-padding":12"""),
            label("village", "place", zoom(9.0 to 10.0, 14.0 to 15.0, base = 1.0), Tok.text2, min = 9.0, filter = among("class", "village", "hamlet")),
            label("town", "place", zoom(6.0 to 11.0, 13.0 to 18.0, base = 1.0), Tok.text, bold = true, min = 6.0, max = 15.0, filter = among("class", "town")),
            label("city", "place", zoom(4.0 to 12.0, 12.0 to 22.0, base = 1.0), Tok.text, bold = true, max = 13.5, filter = among("class", "city")),
        )
        return """{"version":8,"glyphs":"https://tiles.openfreemap.org/fonts/{fontstack}/{range}.pbf","sources":{"omt":{"type":"vector","url":"https://tiles.openfreemap.org/planet"}},"layers":[${layers.joinToString(",")}]}"""
    }
}
