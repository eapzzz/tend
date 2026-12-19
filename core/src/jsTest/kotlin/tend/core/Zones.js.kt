package tend.core

@JsModule("@js-joda/timezone")
@JsNonModule
external object JsJodaTimeZoneModule

actual fun loadTimeZones() {
    JsJodaTimeZoneModule
}
