package tend.server

import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.client.statement.bodyAsText
import io.ktor.http.isSuccess
import java.time.LocalDate
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.slf4j.LoggerFactory
import tend.core.DayFeed
import tend.core.Exam
import tend.core.Lesson
import tend.core.LessonChange
import tend.core.SchoolDay
import tend.core.TendJson

/**
 * Read-only view of the owner's days in Home Assistant: the school timetable and agenda
 * calendars and Daybreak's wake-up plan. Only GET requests; entity names come from the
 * environment because they contain personal data.
 */
class HomeAssistant(private val http: HttpClient, private val config: Config) {
    private val log = LoggerFactory.getLogger("home-assistant")
    @Volatile private var cached: DayFeed? = null
    @Volatile private var triedAt = 0L

    suspend fun day(now: Long = System.currentTimeMillis(), today: LocalDate = LocalDate.now()): DayFeed {
        if (config.haUrl == null) return DayFeed("unconfigured")
        val last = cached
        // One question per five minutes, whether the last answer was good or not.
        if (last != null && now - triedAt < 5 * 60_000) return last
        triedAt = now
        var failed = false
        // A part that fails keeps its last good value; the whole is then marked stale.
        suspend fun <T> part(name: String, entity: String, old: T, read: suspend () -> T): T =
            if (entity.isBlank()) old else runCatching { read() }.getOrElse { failed = true; log.warn("$name: ${it::class.simpleName}"); old }
        val from = today.minusDays(7)
        val to = today.plusDays(35)
        val school = part("timetable", config.haTimetable, last?.school.orEmpty()) { schoolDays(calendar(config.haTimetable, from, to)) }
        val exams = part("agenda", config.haAgenda, last?.exams.orEmpty()) { exams(calendar(config.haAgenda, today, to)) }
        // Daybreak forgets a morning once it has rung; the days already seen stay.
        val past = last?.wakes.orEmpty().filterKeys { it <= today.toString() }
        val wakes = part("wake", config.haWake, last?.wakes.orEmpty()) { past + wakes(get("/api/states/${config.haWake}").jsonObject) }
        val feed = DayFeed(
            status = if (!failed) "ok" else if (last?.fetchedAt == null) "error" else "stale",
            fetchedAt = if (failed) last?.fetchedAt else now,
            school = school, exams = exams, wakes = wakes,
        )
        cached = feed
        return feed
    }

    private suspend fun calendar(entity: String, from: LocalDate, to: LocalDate): JsonArray =
        get("/api/calendars/$entity", "start" to "${from}T00:00:00Z", "end" to "${to}T00:00:00Z").jsonArray

    private suspend fun get(path: String, vararg query: Pair<String, String>): JsonElement {
        val res = http.get(config.haUrl!!.trimEnd('/') + path) {
            header("Authorization", "Bearer ${config.haToken}")
            query.forEach { (k, v) -> parameter(k, v) }
        }
        if (!res.status.isSuccess()) error("HTTP ${res.status.value}")
        return TendJson.parseToJsonElement(res.bodyAsText())
    }

    companion object {
        private val testKind = Regex("^(kartkówka|sprawdzian|test|praca klasowa|egzamin|poprawa|odpowied|wypracowanie|praca kontrolna)", RegexOption.IGNORE_CASE)
        private val changed = Regex("\\s*\\((odwołane|zastępstwo)\\)\\s*$", RegexOption.IGNORE_CASE)
        /** PE does not make the school day longer (C55). */
        private val skipped = Regex("^(wf|w-f|w\\.\\s*f\\.?|wychowanie fizyczne)\\b", RegexOption.IGNORE_CASE)
        private val agendaTitle = Regex("^\\[(.+?)]\\s*(?:([^:]*):\\s*)?(.*)$", RegexOption.DOT_MATCHES_ALL)

        private fun JsonObject.text(key: String) = this[key]?.jsonPrimitive?.contentOrNull?.trim()?.takeIf { it.isNotEmpty() }
        private fun JsonObject.start(edge: String, kind: String) = (this[edge] as? JsonObject)?.text(kind)

        /** One event per lesson except PE; cancelled and substituted ones say so in brackets after the subject. */
        fun schoolDays(events: JsonArray): List<SchoolDay> = events.mapNotNull { e ->
            val o = e.jsonObject
            val start = o.start("start", "dateTime") ?: return@mapNotNull null
            val end = o.start("end", "dateTime") ?: return@mapNotNull null
            val title = o.text("summary")?.takeUnless { skipped.containsMatchIn(it) } ?: return@mapNotNull null
            val change = when (changed.find(title)?.groupValues?.get(1)?.lowercase()) {
                "odwołane" -> LessonChange.CANCELLED
                "zastępstwo" -> LessonChange.SUBSTITUTION
                else -> null
            }
            // The calendar writes wall-clock time with its offset, so the text itself is the local time.
            start.take(10) to Lesson(
                start = start.substring(11, 16), end = end.substring(11, 16),
                subject = title.replace(changed, "").replaceFirstChar { it.uppercase() },
                room = o.text("location"), change = change,
                test = o.text("description")?.lines()?.firstOrNull { testKind.containsMatchIn(it) }?.trim(),
            )
        }.groupBy({ it.first }, { it.second }).map { (date, lessons) -> SchoolDay(date, lessons.sortedBy { it.start }) }.sortedBy { it.date }

        /** All-day events "[kartkówka] Subject: topic", with "14:45 · topic" in the description. */
        fun exams(events: JsonArray): List<Exam> = events.mapNotNull { e ->
            val o = e.jsonObject
            val date = o.start("start", "date") ?: o.start("start", "dateTime")?.take(10) ?: return@mapNotNull null
            val (kind, subject, short) = agendaTitle.find(o.text("summary").orEmpty())?.destructured ?: return@mapNotNull null
            if (!testKind.containsMatchIn(kind)) return@mapNotNull null
            val full = o.text("description")
            val time = full?.takeIf { Regex("^\\d{2}:\\d{2} · ").containsMatchIn(it) }?.take(5)
            Exam(date, kind.lowercase(), subject.trim().replaceFirstChar { it.uppercase() }, (if (time != null) full.drop(8) else short).trim(), time)
        }.distinctBy { Triple(it.date, it.subject, it.topic) }.sortedBy { it.date }

        /** Daybreak's status sensor lists the next week: [{date, start}], start in local time with its offset. */
        fun wakes(state: JsonObject): Map<String, String> =
            (state["attributes"]?.jsonObject?.get("plans") as? JsonArray).orEmpty()
                .mapNotNull { it.jsonObject.text("start")?.takeIf { s -> s.length >= 16 }?.let { s -> s.take(10) to s.substring(11, 16) } }.toMap()
    }
}
