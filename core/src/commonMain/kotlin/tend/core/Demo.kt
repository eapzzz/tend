package tend.core

import kotlin.time.Instant
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atTime
import kotlinx.datetime.isoDayNumber
import kotlinx.datetime.plus
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject

/** Everything a client shows, as the server would send it. */
@Serializable
data class DemoData(val records: List<SyncRecord>, val balance: BalanceSnapshot, val feed: DayFeed)

/** A made-up life for showing Tend to others, the same on the phone and on the web. Nobody's real data. */
object Demo {
    fun data(now: Long, zone: TimeZone): DemoData = Script(now, zone).run()

    private class Script(private val now: Long, private val zone: TimeZone) {
        private val records = mutableListOf<SyncRecord>()
        private val today = Instant.fromEpochMilliseconds(now).toLocalDateTime(zone).date

        private fun day(n: Int): LocalDate = today.plus(n, DateTimeUnit.DAY)
        private fun ms(n: Int, minute: Int = 0): Long = day(n).atTime(LocalTime(minute / 60, minute % 60)).toInstant(zone).toEpochMilliseconds()

        private fun put(kind: String, data: JsonObject, at: Long = now, id: String = "demo-${records.size}"): String {
            records += SyncRecord(kind, id, at, data = data)
            return id
        }

        private fun project(name: String, hue: String) = put(Kind.PROJECT, encodeData(Project(name, order = records.size, hue = hue)))

        private fun task(title: String, base: Task = Task("", createdAt = now)) =
            base.copy(title = title).let { put(Kind.TASK, encodeData(it), it.completedAt ?: now) }

        /** A plain task; [on] counts days from today. */
        private fun t(on: Int? = null, time: String? = null, min: Int? = null, project: String? = null, color: String? = null, priority: Int = 4, due: Int? = null) = Task(
            title = "", createdAt = now, plannedDate = on?.let { day(it).toString() }, plannedTime = time, durationMin = min,
            projectId = project, color = color, priority = priority, deadline = due?.let { day(it).toString() },
        )

        /** Done on time, if that time has already come. */
        private fun Task.doneByNow(): Task {
            val end = LocalDate.parse(plannedDate!!).atTime(LocalTime.parse(plannedTime!!)).toInstant(zone).toEpochMilliseconds() + (durationMin ?: 0) * 60_000L
            return if (end <= now) copy(completedAt = end) else this
        }

        /** Kept up without a miss so far. */
        private fun series(title: String, start: Task, repeat: Repeat) {
            val template = start.copy(title = title, repeat = repeat)
            val id = put(Kind.TASK, encodeData(template))
            Recurrence.virtual(id, template, emptyList(), LocalDate.parse(start.plannedDate!!), today).map { (key, t) -> key to t.doneByNow() }
                .forEach { (key, t) -> t.completedAt?.let { put(Kind.TASK, encodeData(t), it, key) } }
        }

        fun run(): DemoData {
            val home = project("Dom", "leaf")
            val uni = project("Biologia", "forest")
            val band = project("Zespół", "coral")
            val trip = project("Wyjazd w góry", "yellow")

            series("Poranna kawa i plan dnia", t(-7, "07:30", 20, color = "orange"), Repeat(Freq.DAILY))
            series("Spacer z psem", t(-7, "18:30", 40, color = "leaf"), Repeat(Freq.DAILY))
            series("Trening", t(-14, "20:00", 60, color = "coral"), Repeat(Freq.WEEKLY, weekdays = listOf(1, 2, 4, 5)))
            task("Śniadanie i podcast", t(0, "08:00", 30, color = "orange").doneByNow())
            task(
                "Notatki z genetyki",
                t(0, "09:00", 90, uni, priority = 1, due = 1).copy(
                    checklist = listOf(Check("a", "Przeczytać rozdział 4", true), Check("b", "Wypisać pojęcia", true), Check("c", "Zrobić fiszki"), Check("d", "Powtórka na głos")),
                    notes = "Podręcznik jest na półce obok biurka.\nPytania z zeszłego roku: https://example.org/pytania",
                ),
            )
            task("Zadzwonić do dentysty", t(0, "11:00", priority = 2))
            task("Obiad u Ani", t(0, "13:00", 60, color = "yellow").doneByNow())
            task("Próba zespołu", t(0, "14:30", 120, band).doneByNow())
            task("Pranie pościeli", t(0, min = 15, project = home))
            task("Kupić struny do basu", t(0, project = band, priority = 3))
            task("Oddać książki", t(0, due = 0))
            task("Odpisać Marcie", t(-1, priority = 2))
            task("Wynieść szkło", t(-2, project = home))

            task("Wykład: ewolucja", t(1, "10:00", 90, uni))
            task("Basen", t(1, "17:00", 60, color = "night"))
            task("Zakupy na tydzień", t(1, project = home))
            task("Montaż półek", t(2, "11:00", 90, home))
            task("Kolacja z rodzicami", t(2, "19:15", 45, color = "red"))
            task("Kino", t(3, "21:00", 90, color = "deepblue"))
            task("Kolokwium z genetyki", t(4, "12:00", 90, uni, priority = 1))
            task("Koncert w klubie", t(5, "21:00", 90, band))
            task("Pakowanie plecaka", t(-1, "16:00", 45, trip))
            task("Przegląd roweru", t(-2, "15:00", 60, color = "orange"))
            task("Esej o mchach", t(min = 120, project = uni, due = 5))
            task("Zarezerwować schronisko", t(project = trip, priority = 1, due = 2))
            task("Sprawdzić prognozę", t(project = trip))
            task("Nowe buty trekkingowe", t(project = trip))
            task("Setlista na koncert", t(project = band, priority = 2))
            task("Naprawić klamkę", t(project = home))
            task("Pomysł: playlista na drogę")
            task("Zapytać o wolny termin u fryzjera")
            task("Przeczytać artykuł o sieciach grzybni", t().copy(tags = listOf("czytanie")))
            task("Podziękować Kubie za pomoc")

            // Two months of history, uneven like a real one.
            val chores = listOf("Nauka", "Porządki", "Ćwiczenia na basie", "Telefon do babci", "Zakupy", "Gotowanie")
            for (i in 1 until 60) repeat(listOf(2, 4, 1, 3, 5, 0, 2, 6, 3)[i % 9]) { j ->
                task(chores[(i + j) % 6], t(-i, "${9 + j * 2}:00".padStart(5, '0'), listOf(25, 45, 60, 90)[i * j % 4], listOf(uni, home, band, null)[(i + j) % 4]).doneByNow())
            }

            rhythm("Podlewanie kwiatów", "leaf", "🪴", 9, 16, 24, 31, 38, 45, 53)
            rhythm("Fryzjer", "coral", "💈", 31, 62, 95, 128)
            rhythm("Zmiana pościeli", "night", "🛏️", 6, 20, 35, 48, 62)
            rhythm("Telefon do babci", "red", "☎️", 3, 9, 17, 24, 30, 38, reminder = 7)
            rhythm("Czyszczenie klawiatury", "yellow", "⌨️", 80)

            wish(Wish("Słuchawki studyjne", now, 549_00, link = "https://example.org/sluchawki", emoji = "🎧", hue = "night"))
            wish(Wish("Lampka na biurko", now, 129_00, emoji = "💡", hue = "yellow"))
            wish(Wish("Plecak 40 l", now, 420_00, note = "Szary, z pokrowcem", emoji = "🎒", hue = "leaf"))
            wish(Wish("Pedał przesteru", now, 699_00, emoji = "🎸", hue = "coral"))
            wish(Wish("Kubek termiczny", now, 89_00, purchasedAt = ms(-10), emoji = "☕", hue = "orange"))

            game("Wyspa Wiatraków", GameStatus.PLAYING, "Trzeci wiatrak, klucz jest w studni", started = -12)
            game("Ostatni Pociąg", GameStatus.PLAYING, "Rozdział 5, wagon restauracyjny", started = -3)
            listOf("Mchy i Porosty", "Latarnik", "Sad za Rzeką", "Kosmiczna Poczta", "Szósty Peron").forEach { game(it, GameStatus.QUEUED) }
            game("Kraina Kopalni", GameStatus.PAUSED, "Poziom 40")
            put(Kind.GAME, encodeData(Game("Mały Kartograf", now, GameStatus.COMPLETED, rating = 5, finishedAt = ms(-20), platform = "PC")))

            put(Kind.PREFS, encodeData(AppPrefs(day = DayBounds(on = true, wake = List(7) { "07:00" }, sleepMin = 480))), id = PREFS_ID)

            return DemoData(records, BalanceSnapshot("ok", 612_50, "PLN", "Konto", now - 240_000), school())
        }

        private fun rhythm(name: String, hue: String, emoji: String, vararg daysAgo: Int, reminder: Int? = null) {
            val id = put(Kind.RHYTHM, encodeData(Rhythm(name, ms(-130), reminder, hue = hue, emoji = emoji)))
            daysAgo.forEach { put(Kind.RHYTHM_EVENT, encodeData(RhythmEvent(id, ms(-it, 11 * 60)))) }
        }

        private fun wish(w: Wish) = put(Kind.WISH, encodeData(w))

        private fun game(title: String, status: GameStatus, leftOff: String? = null, started: Int? = null) =
            put(Kind.GAME, encodeData(Game(title, now, status, leftOff = leftOff, startedAt = started?.let { ms(it) }, platform = "PC")))

        /** Two school days late enough to leave the hand-made week alone. */
        private fun school(): DayFeed {
            val days = (6..10).map(::day).filter { it.dayOfWeek.isoDayNumber < 6 }.take(2)
            val lessons = listOf(
                Lesson("08:00", "08:45", "Matematyka", "12"),
                Lesson("08:55", "09:40", "Biologia", "4", test = "Sprawdzian"),
                Lesson("09:50", "10:35", "Historia", change = LessonChange.CANCELLED),
                Lesson("10:45", "11:30", "Angielski", "21", LessonChange.SUBSTITUTION),
            )
            return DayFeed("ok", now, days.map { SchoolDay(it.toString(), lessons) }, listOf(Exam(days[1].toString(), "Sprawdzian", "Biologia", "Genetyka")))
        }
    }
}
