package tend.core.school

import kotlin.random.Random
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.isoDayNumber
import kotlinx.datetime.minus
import kotlinx.datetime.plus

/** A made-up student around [today]: for the demo mode, for screenshots and for looking at every screen without an account. */
object DemoDiary {
    private val subjects = listOf("Matematyka", "Język polski", "Język angielski", "Fizyka", "Biologia", "Chemia", "Historia", "Geografia", "Informatyka", "Wychowanie fizyczne", "Język niemiecki", "Godzina wychowawcza")
    private val teachers = listOf("Anna Zielińska", "Marek Dąbrowski", "Ewa Lis", "Tomasz Wrona", "Joanna Sikora", "Piotr Malec", "Karolina Bąk", "Adam Grabowski", "Michał Sowa", "Paweł Kruk", "Irena Maj", "Anna Zielińska")
    private val rooms = listOf("12", "24", "7", "118", "31", "33", "20", "15", "Pracownia 2", "Sala gimn.", "9", "12")
    private val bells = listOf("08:00" to "08:45", "08:55" to "09:40", "09:50" to "10:35", "10:50" to "11:35", "11:45" to "12:30", "12:45" to "13:30", "13:40" to "14:25")
    /** Monday to Friday, by index of the subject. */
    private val week = listOf(listOf(0, 1, 3, 2, 6, 9), listOf(4, 0, 0, 1, 8, 8, 11), listOf(5, 2, 1, 3, 7, 9), listOf(6, 0, 4, 10, 1, 2), listOf(1, 5, 0, 9, 10, 7))
    private val topics = mapOf(
        0 to listOf("Funkcja kwadratowa i jej wykres", "Postać kanoniczna", "Miejsca zerowe funkcji kwadratowej", "Wzory Viète'a", "Nierówności kwadratowe", "Zadania optymalizacyjne"),
        1 to listOf("Wprowadzenie do romantyzmu", "„Oda do młodości”: młodzi i starzy", "„Romantyczność”, czyli czucie i wiara", "„Dziady” cz. III: geneza", "Mała improwizacja", "Wielka improwizacja"),
        3 to listOf("Praca i moc", "Energia potencjalna i kinetyczna", "Zasada zachowania energii", "Pęd ciała", "Zderzenia sprężyste i niesprężyste"),
        4 to listOf("Budowa DNA", "Replikacja DNA", "Kod genetyczny", "Transkrypcja i translacja", "Pierwsze prawo Mendla", "Drugie prawo Mendla"),
        6 to listOf("Kongres wiedeński", "Królestwo Polskie", "Powstanie listopadowe: przyczyny", "Przebieg powstania listopadowego", "Wielka Emigracja"),
    )

    private fun christmas(d: LocalDate) = d.toString().drop(5).let { it >= "12-23" || it == "01-01" }

    private fun id(subject: Int) = (100 + subject).toString()

    fun make(today: LocalDate): Diary {
        val dice = Random(7)
        val monday = today.minus(DatePeriod(days = today.dayOfWeek.isoDayNumber - 1))
        fun schoolDay(d: LocalDate) = d.dayOfWeek.isoDayNumber <= 5 && !christmas(d) && d.toString().drop(5) !in listOf("01-06", "11-01", "11-11")
        val past = generateSequence(today) { it.minus(DatePeriod(days = 1)) }.filter(::schoolDay).take(90).toList()
        fun ago(n: Int) = past[n]
        fun ahead(n: Int) = generateSequence(today.plus(DatePeriod(days = 1))) { it.plus(DatePeriod(days = 1)) }.filter(::schoolDay).elementAt(n)
        // The day a visitor looks at first gets the changes.
        val first = if (schoolDay(today)) today else ahead(0)

        val timetable = (-35..32).map { monday.plus(DatePeriod(days = it)) }.filter { it.dayOfWeek.isoDayNumber <= 5 }.associate { d ->
            d.toString() to if (!schoolDay(d)) emptyList() else week[d.dayOfWeek.isoDayNumber - 1].mapIndexed { i, s ->
                val (from, to) = bells[i]
                val plain = DiaryLesson(i + 1, from, to, id(s), id(s), id(s))
                when {
                    d == first && i == 2 -> plain.copy(isSubstitution = true, teacherId = id(7), classroomId = id(7), original = OriginalLesson(d.toString(), i + 1, from, to, id(s), id(s), id(s)), roomChanged = true)
                    d == first && i == week[d.dayOfWeek.isoDayNumber - 1].lastIndex -> plain.copy(isCanceled = true)
                    else -> plain
                }
            }
        }
        val kinds = listOf(
            MarkKind("1", "Sprawdzian", true, 4.0), MarkKind("2", "Kartkówka", true, 2.0), MarkKind("3", "Odpowiedź ustna", true, 2.0),
            MarkKind("4", "Aktywność", true, 1.0), MarkKind("5", "Praca domowa", true, 1.0), MarkKind("6", "Ocena bieżąca", false, 0.0),
        )
        val level = listOf(4.1, 3.9, 5.0, 2.9, 4.4, 3.6, 4.7, 4.9, 5.5, 5.4, 4.2)
        val faces = listOf("1", "1+", "2-", "2", "2+", "3-", "3", "3+", "4-", "4", "4+", "5-", "5", "5+", "6-", "6")
        var n = 1
        val marks = level.flatMapIndexed { s, mean ->
            (0 until 5 + dice.nextInt(4)).map { i ->
                val kind = kinds[dice.nextInt(5)]
                val want = (mean + (dice.nextDouble() - 0.5) * 2.2).coerceIn(1.0, 6.0)
                Mark((n++).toString(), faces.minBy { kotlin.math.abs(Marks.number(it)!! - want) }, kind.id, id(s), 1, ago(3 + i * 9 + dice.nextInt(6)).toString() + " 11:20:00", teacherId = id(s), comments = if (i == 0 && s == 3) listOf("Poprawa możliwa do końca miesiąca") else emptyList())
            }
        } + listOf(
            Mark("901", "5", "1", id(0), 1, ago(0).toString() + " 10:41:00", teacherId = id(0), comments = listOf("Funkcja kwadratowa")),
            Mark("902", "4+", "2", id(2), 1, ago(1).toString() + " 12:10:00", teacherId = id(2)),
            Mark("903", "np", "4", id(1), 1, ago(2).toString() + " 09:12:00", teacherId = id(1)),
            Mark("904", "4", null, id(6), 1, ago(1).toString() + " 14:02:00", isSemesterProposition = true, teacherId = id(6)),
        )
        val types = listOf(PresenceKind("100", "Obecność"), PresenceKind("2", "Spóźnienie"), PresenceKind("1", "Nieobecność", false), PresenceKind("3", "Nieobecność uspr.", false, true), PresenceKind("4", "Zwolnienie"))
        val ill = (22..24).map(::ago).toSet()
        val attendances = (0..70).map(::ago).flatMap { d ->
            week[d.dayOfWeek.isoDayNumber - 1].mapIndexedNotNull { i, s ->
                if (d == today) return@mapIndexedNotNull null
                val type = when {
                    d in ill -> "3"
                    d == ago(9) && i >= 4 -> "4"
                    d == ago(4) && i == 0 || d == ago(13) && i == 0 || d == ago(31) && i == 1 -> "2"
                    d == ago(6) && i >= 4 || d == ago(17) && i == 5 || d == ago(41) && i == 0 -> "1"
                    s == 3 && dice.nextInt(7) == 0 -> "1"
                    else -> "100"
                }
                Presence("$d/$i", "L$s", i + 1, d.toString(), 1, type)
            }
        }
        val lessons = topics.flatMap { (s, all) ->
            generateSequence(today.minus(DatePeriod(days = 1))) { it.minus(DatePeriod(days = 1)) }.filter { schoolDay(it) && s in week[it.dayOfWeek.isoDayNumber - 1] }.take(all.size).toList().reversed()
                .mapIndexed { i, d -> LessonTopic("T$s-$i", all[i], d.toString(), week[d.dayOfWeek.isoDayNumber - 1].indexOf(s) + 1, "L$s", false, id(s), id(s)) }
        }
        fun taught(s: Int, from: Int): LocalDate = generateSequence(today.plus(DatePeriod(days = from))) { it.plus(DatePeriod(days = 1)) }.first { schoolDay(it) && s in week[it.dayOfWeek.isoDayNumber - 1] }
        return Diary(
            me = Me("Maja Testowa"), studentNumber = 17, grades = marks, gradeCategories = kinds.associateBy { it.id },
            notes = listOf(
                Remark("1", "Pomoc w organizacji szkolnego turnieju robotyki.", "1", id(8), ago(5).toString(), "positive"),
                Remark("2", "Rozmowy podczas lekcji mimo upomnień.", "2", id(3), ago(18).toString(), "negative"),
            ),
            noteCategories = mapOf("1" to "Praca na rzecz szkoły", "2" to "Zachowanie na lekcji"),
            attendances = attendances, attendanceTypes = types.associateBy { it.id }, timetable = timetable,
            homeworks = listOf(
                AgendaItem("1", taught(4, 3).toString(), "Genetyka: od DNA do praw Mendla", "1", id(4)),
                AgendaItem("2", taught(0, 2).toString(), "Nierówności kwadratowe", "2", id(0)),
                AgendaItem("3", taught(6, 8).toString(), "Polska po kongresie wiedeńskim", "1", id(6)),
                AgendaItem("4", ahead(6).toString(), "Wyjście do teatru, zbiórka o 9:00 przed szkołą", "3", null, "09:00:00"),
                AgendaItem("5", ago(12).toString(), "Funkcja kwadratowa", "1", id(0)),
            ),
            homeworkCategories = mapOf("1" to "Sprawdzian", "2" to "Kartkówka", "3" to "Wycieczka"),
            homeworkAssignments = listOf(
                HomeworkItem("1", "Rozprawka: bunt czy rozsądek?", "Minimum 250 słów, oddajemy wydrukowane.", id(1), ago(1).toString(), taught(1, 4).toString()),
                HomeworkItem("2", "Karta pracy: zderzenia", "Zadania 1–4.", id(3), ago(2).toString(), taught(3, 2).toString()),
            ),
            schoolNotices = listOf(
                Notice("1", "Zebrania z rodzicami", "Zapraszamy na zebrania w najbliższy czwartek o 17:30. Lista sal będzie wywieszona przy wejściu.", ago(1).toString(), ahead(8).toString(), ago(1).toString() + " 08:10:00"),
                Notice("2", "Konkurs fotograficzny", "Prace na temat „Miasto po zmroku” przyjmuje biblioteka do końca miesiąca.", ago(6).toString(), ahead(14).toString(), ago(6).toString() + " 12:00:00", true),
            ),
            luckyNumber = LuckyNumber(17, first.toString()),
            subjects = subjects.mapIndexed { i, s -> id(i) to s }.toMap(), teachers = teachers.mapIndexed { i, t -> id(i) to t }.toMap(), classrooms = rooms.mapIndexed { i, r -> id(i) to r }.toMap(),
            messagesAvailable = true, unreadMessageCount = 1,
            messages = listOf(
                Letter("1", "Zielińska Anna", "Poprawa sprawdzianu", "Dzień dobry, poprawa odbędzie się w środę na siódmej lekcji w sali 12. Proszę przygotować", ago(0).toString() + " 07:48:00"),
                Letter("2", "Wrona Tomasz", "Materiały do zderzeń", "W załączniku przesyłam karty pracy oraz rozwiązania zadań z ostatniej lekcji.", ago(2).toString() + " 16:20:00", ago(2).toString() + " 18:00:00", true),
                Letter("3", "Sekretariat", "Legitymacje szkolne", "Nowe legitymacje są do odbioru w sekretariacie w godzinach 8:00–15:00.", ago(8).toString() + " 10:05:00", ago(8).toString() + " 19:00:00"),
            ),
            sentMessages = listOf(Letter("9", "", "Nieobecność na lekcji", "Dzień dobry, czy mogę napisać zaległą kartkówkę w piątek?", ago(7).toString() + " 17:31:00", mailbox = "outbox", receiverName = "Dąbrowski Marek")),
            school = SchoolInfo("Liceum Przykładowe", "Kraków"),
            schoolClass = SchoolClass("2b", id(0), today.minus(DatePeriod(days = 120)).toString(), today.plus(DatePeriod(days = 26)).toString(), today.plus(DatePeriod(days = 170)).toString()),
            freeDays = listOfNotNull(
                (-40..40).map { today.plus(DatePeriod(days = it)) }.filter(::christmas).let { if (it.isEmpty()) null else FreeDay("2", "Przerwa świąteczna", it.first().toString(), it.last().toString()) },
                FreeDay("1", "Ferie zimowe", today.plus(DatePeriod(days = 40)).toString(), today.plus(DatePeriod(days = 53)).toString())),
            justifications = listOf(Justification("1", "accept", "Choroba", ago(20).toString(), ill.min().toString(), ill.max().toString(), isAccepted = true)),
            lessonTopics = lessons, lessonSubjects = subjects.indices.associate { "L$it" to id(it) },
            standingTimetable = week.flatMapIndexed { d, all -> all.mapIndexed { i, s -> StandingLesson("$d-$i", d + 1, i + 1, null, null, rooms[s], id(s)) } },
        )
    }

    /** What "Co nowego" shows in the demo: as if the last checks had found it. */
    fun news(d: Diary, now: Long, today: LocalDate): List<News> {
        val hour = 3_600_000L
        val before = d.copy(
            grades = d.grades.filter { it.id !in setOf("901", "902", "904") }, messages = d.messages.drop(1), schoolNotices = d.schoolNotices.drop(1),
            homeworks = d.homeworks.filter { it.id != "2" }, homeworkAssignments = d.homeworkAssignments.drop(1), notes = d.notes.drop(1),
            timetable = d.timetable.mapValues { (_, l) -> l.map { it.copy(isCanceled = false, isSubstitution = false) } },
        )
        return DiaryNews.between(before, d, now, today).mapIndexed { i, n -> n.copy(at = now - i * 5 * hour - hour / 3, seen = i >= 3) }.sortedByDescending { it.at }
    }
}
