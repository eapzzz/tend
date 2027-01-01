package tend.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject

class BackupTest {
    private fun data(t: Task) = TendJson.encodeToJsonElement(Task.serializer(), t).jsonObject
    private val rows = listOf(
        SyncRecord(Kind.TASK, "a", 5, data = data(Task("Zakupy", createdAt = 1))),
        SyncRecord(Kind.TASK, "b", 6, data = data(Task("Mleko", createdAt = 1, parentId = "a"))),
        SyncRecord(Kind.TASK, "a@2027-01-02", 7, data = data(Task("Zakupy", createdAt = 1, seriesId = "a"))),
    )

    @Test fun comesBackAsItWas() {
        val copy = assertNotNull(Backup.read(Backup.write(rows, JsonObject(mapOf("x" to JsonPrimitive(1))), 1_767_225_600_000)))
        assertEquals(rows, copy.records)
        assertEquals(1_767_225_600_000, copy.at)
        assertEquals(JsonPrimitive(1), copy.phone["x"])
        assertEquals(1, copy.count(Kind.TASK), "subtasks and days of a series are not tasks of their own")
    }

    @Test fun readsTheOtherFormats() {
        val task = data(Task("Zakupy", createdAt = 1))
        val older = """{"task":[{"id":"a","updatedAt":5,${task.toString().drop(1)}],"wish":[]}"""
        assertEquals(listOf(rows[0]), Backup.read(older)?.records)
        assertEquals(listOf(rows[0]), Backup.read("""[{"kind":"task","id":"a","updatedAt":5,"deleted":false,"seq":9,"data":$task}]""")?.records, "the server's export")
        assertEquals(listOf(rows[0]), Backup.read("""{"app":"tend","exportedAt":"2027-01-01T10:00:00.000Z","records":[{"kind":"task","id":"a","updatedAt":5,"data":$task}]}""")?.records, "the companion's")
    }

    @Test fun leavesOutWhatItCannotRead() {
        val ok = TendJson.encodeToString(SyncRecord.serializer(), rows[0])
        val copy = Backup.read("""{"app":"tend","records":[$ok,{"kind":"task","id":"z","data":{"notes":"no title"}},{"kind":"spell","id":"q","data":{}},{"kind":"task","data":{}},7]}""")
        assertEquals(listOf("a"), copy?.records?.map { it.id })
        assertNull(copy?.at)
        for (junk in listOf("", "no", "[]", "{}", """{"name":"something else"}""", """{"records":[]}""")) assertNull(Backup.read(junk), junk)
        assertEquals(0, Backup.read("""{"app":"tend","records":[]}""")?.records?.size, "an empty Tend is a Tend")
    }
}
