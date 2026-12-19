package tend.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ModelTest {
    @Test fun legacyRecordsRoundTrip() {
        val task = """{"title":"Odkurzyć","notes":"pod łóżkiem","projectId":"p1","priority":2,"plannedDate":"2026-12-08","plannedTime":"17:00","createdAt":1,"tags":["dom"],"emoji":"🧹","durationMin":30}"""
        assertEquals(task, TendJson.encodeToString(Task.serializer(), TendJson.decodeFromString(Task.serializer(), task)))
        val project = """{"name":"Dom","hue":"mint","emoji":"🏠"}"""
        assertEquals(project, TendJson.encodeToString(Project.serializer(), TendJson.decodeFromString(Project.serializer(), project)))
    }

    @Test fun newFieldsRoundTrip() {
        val task = Task(
            title = "Siłownia", createdAt = 1, color = "leaf", icon = "fitness_center", energy = 2,
            checklist = listOf(Check("c1", "Rozgrzewka")),
            alerts = listOf(Alert(Anchor.START, -5)),
            repeat = Repeat(Freq.WEEKLY, 2, listOf(1, 3)),
        )
        assertEquals(task, decodeData<Task>(encodeData(task)))
    }

    @Test fun defaultsAreNotEncoded() =
        assertEquals(setOf("title", "createdAt"), encodeData(Task(title = "x", createdAt = 1)).keys)

    @Test fun legacyHueMapsToPalette() {
        val table = mapOf(
            "coral" to "coral", "peach" to "orange", "marigold" to "yellow", "lime" to "leaf",
            "mint" to "leaf", "teal" to "forest", "sky" to "night", "periwinkle" to "night",
            "lilac" to "deepblue", "rose" to "coral", "sand" to "yellow", "slate" to "night",
        )
        table.forEach { (old, new) -> assertEquals(new, Palette.key(old), old) }
        Palette.keys.forEach { assertEquals(it, Palette.key(it)) }
        assertNull(Palette.key("bogus"))
        assertNull(Palette.key(null))
    }

    @Test fun colorFallsBackToProjectThenAccent() {
        val project = Project(name = "Dom", hue = "teal")
        assertEquals("red", colorKeyOf(Task(title = "a", createdAt = 1, color = "red"), project, "night"))
        assertEquals("forest", colorKeyOf(Task(title = "a", createdAt = 1), project, "night"))
        assertEquals("yellow", colorKeyOf(Task(title = "a", createdAt = 1), null, "yellow"))
    }

    @Test fun appPrefsDefaults() {
        assertEquals("{}", TendJson.encodeToString(AppPrefs.serializer(), AppPrefs()))
        assertEquals(AppPrefs(), TendJson.decodeFromString(AppPrefs.serializer(), "{}"))
    }
}
