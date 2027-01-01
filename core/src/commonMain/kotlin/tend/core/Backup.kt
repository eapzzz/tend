package tend.core

import kotlin.time.Instant
import kotlinx.serialization.DeserializationStrategy
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put

/** Everything in one file. The companion and the server export the same records. */
object Backup {
    private val kinds: Map<String, DeserializationStrategy<*>> = mapOf(
        Kind.TASK to Task.serializer(), Kind.PROJECT to Project.serializer(), Kind.RHYTHM to Rhythm.serializer(), Kind.RHYTHM_EVENT to RhythmEvent.serializer(),
        Kind.WISH to Wish.serializer(), Kind.GAME to Game.serializer(), Kind.PREFS to AppPrefs.serializer(),
    )

    /** [at] is null in exports that do not say when they were made; [phone] holds what only the phone keeps. */
    class Copy(val at: Long?, val records: List<SyncRecord>, val phone: JsonObject) {
        /** What the owner would count: no days of a series, no subtasks, nothing invisible. */
        fun count(kind: String) = records.count { r ->
            r.kind == kind && "@" !in r.id && (r.data["parentId"] as? JsonPrimitive)?.contentOrNull == null
        }
    }

    fun write(records: List<SyncRecord>, phone: JsonObject, at: Long): String = buildJsonObject {
        put("app", "tend")
        put("exportedAt", Instant.fromEpochMilliseconds(at).toString())
        put("records", TendJson.encodeToJsonElement(kotlinx.serialization.builtins.ListSerializer(SyncRecord.serializer()), records))
        put("phone", phone)
    }.toString()

    /**
     * Reads a copy made by the phone, the companion or the server, and the phone's older ones
     * ({ kind: [ { id, updatedAt, ...record } ] }). Null when it is none of them. Records this
     * version cannot read are left out, so nothing broken gets into the database.
     */
    fun read(text: String): Copy? {
        val root = runCatching { TendJson.parseToJsonElement(text) }.getOrNull()
        val whole = root as? JsonObject
        val found = when {
            root is JsonArray -> root.mapNotNull(::record)
            whole?.get("records") is JsonArray -> (whole["records"] as JsonArray).mapNotNull(::record)
            whole != null && whole.keys.any { it in kinds } -> kinds.keys.flatMap { kind ->
                (whole[kind] as? JsonArray).orEmpty().mapNotNull { e -> (e as? JsonObject)?.let { record(kind, it, JsonObject(it - "id" - "updatedAt")) } }
            }
            else -> return null
        }
        if (found.isEmpty() && (whole?.get("app") as? JsonPrimitive)?.contentOrNull != "tend") return null
        val at = (whole?.get("exportedAt") as? JsonPrimitive)?.contentOrNull?.let { runCatching { Instant.parse(it).toEpochMilliseconds() }.getOrNull() }
        return Copy(at, found.distinctBy { it.kind to it.id }, whole?.get("phone") as? JsonObject ?: JsonObject(emptyMap()))
    }

    private fun record(e: JsonElement): SyncRecord? {
        val o = e as? JsonObject ?: return null
        if ((o["deleted"] as? JsonPrimitive)?.contentOrNull == "true") return null
        return record((o["kind"] as? JsonPrimitive)?.contentOrNull ?: return null, o, o["data"] as? JsonObject ?: return null)
    }

    private fun record(kind: String, o: JsonObject, data: JsonObject): SyncRecord? {
        val id = (o["id"] as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() } ?: return null
        val reader = kinds[kind] ?: return null
        if (runCatching { TendJson.decodeFromJsonElement(reader, data) }.isFailure) return null
        return SyncRecord(kind, id, (o["updatedAt"] as? JsonPrimitive)?.longOrNull ?: 0, data = data)
    }
}
