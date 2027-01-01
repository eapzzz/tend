package tend.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.jsonObject
import tend.core.school.Diary
import tend.core.school.DiaryJson
import tend.core.school.DiaryLesson
import tend.core.school.FullLetter
import tend.core.school.Recipient

/** The sample comes from the library itself (scripts/librus_sample.py), so a field renamed upstream shows up here and not as an empty screen. */
class LibrusShapeTest {
    private val sample = DiaryJson.parseToJsonElement(javaClass.getResource("/librus-sample.json")!!.readText()).jsonObject

    /** Everything the app keeps of [from] must be there: reading and writing it again loses no known field. */
    private fun fields(e: JsonElement, path: String = ""): Set<String> = when (e) {
        is JsonObject -> e.flatMap { (k, v) -> setOf("$path/$k") + fields(v, "$path/$k") }.toSet()
        is JsonArray -> e.flatMap { fields(it, path) }.toSet()
        else -> emptySet()
    }

    @Test fun everyFieldTheAppReadsIsInTheAnswer() {
        val d = DiaryJson.decodeFromJsonElement<Diary>(sample.getValue("everything"))
        // A field that is missing upstream keeps its default and is therefore not written.
        val written = fields(DiaryJson.parseToJsonElement(DiaryJson.encodeToString(Diary.serializer(), d)))
        assertTrue(fields(sample.getValue("everything")).containsAll(written))
        val expected = mapOf(
            "grades" to 11, "grade_categories" to 3, "notes" to 6, "attendances" to 6, "timetable" to 10, "homeworks" to 6, "school_notices" to 6, "messages" to 7,
            "homework_assignments" to 8, "standing_timetable" to 7, "lesson_topics" to 8, "free_days" to 6, "school_class" to 5, "justifications" to 6, "point_grades" to 11,
        )
        for ((name, least) in expected) assertTrue(written.count { it.startsWith("/$name/") } >= least, "$name: " + written.filter { it.startsWith("/$name/") })
        assertEquals("7", d.grades.single().id); assertEquals("7", d.lessonSubjects["7"]); assertEquals(1, d.timetable["2026-11-18"]!!.size)
        assertTrue(d.attendanceTypes.getValue("7").isPresenceKind); assertEquals(7, d.studentNumber)
    }

    @Test fun theRestReadsToo() {
        assertEquals("topic text", DiaryJson.decodeFromJsonElement<FullLetter>(sample.getValue("letter")).topic)
        assertEquals("name text", DiaryJson.decodeFromJsonElement<Recipient>(sample.getValue("recipient")).name)
        assertEquals("08:00:00", DiaryJson.decodeFromJsonElement<Map<String, List<DiaryLesson>>>(sample.getValue("week")).values.single().single().hourFrom)
    }
}
