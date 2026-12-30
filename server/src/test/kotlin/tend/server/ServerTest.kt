package tend.server

import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.prepareGet
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsChannel
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.server.response.respond
import io.ktor.server.response.respondText
import io.ktor.server.routing.get
import io.ktor.server.routing.routing
import io.ktor.server.testing.testApplication
import io.ktor.utils.io.readLine
import java.io.File
import java.net.InetAddress
import java.nio.file.Files
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking
import tend.core.DayFeed
import tend.core.Exam
import tend.core.Kind
import tend.core.Lesson
import tend.core.LessonChange
import tend.core.LinkPreview
import tend.core.ParsedTask
import tend.core.PullResponse
import tend.core.PushRequest
import tend.core.PushResponse
import tend.core.SyncRecord
import tend.core.Task
import tend.core.TendJson
import tend.core.decodeData
import tend.core.encodeData

class DbTest {
    private fun db() = Db(Files.createTempDirectory("tend").resolve("t.db").toString())
    private fun rec(id: String, at: Long, title: String, deleted: Boolean = false) =
        SyncRecord(Kind.TASK, id, at, deleted, data = encodeData(Task(title = title, createdAt = 1)))

    @Test fun lastWriteWinsAndRetriesAreHarmless() {
        val db = db()
        assertEquals(1, db.push(listOf(rec("a", 10, "first"))))
        assertEquals(0, db.push(listOf(rec("a", 10, "first"))), "same record again is a no-op")
        assertEquals(0, db.push(listOf(rec("a", 5, "older"))), "older edit loses")
        assertEquals(1, db.push(listOf(rec("a", 20, "newer"))))
        val all = db.pull(0, 100).records
        assertEquals(1, all.size)
        assertEquals("newer", decodeData<Task>(all.single().data).title)
    }

    @Test fun pullPagesBySeqAndKeepsTombstones() {
        val db = db()
        db.push((1..5).map { rec("t$it", it.toLong(), "t$it") })
        db.push(listOf(rec("t1", 100, "t1", deleted = true)))
        val first = db.pull(0, 3)
        // t1 was rewritten last, so it moves to the end of the seq order.
        assertTrue(first.hasMore); assertEquals(listOf("t2", "t3", "t4"), first.records.map { it.id })
        val rest = db.pull(first.maxSeq, 3)
        assertTrue(!rest.hasMore)
        assertEquals(listOf("t5", "t1"), rest.records.map { it.id })
        assertTrue(rest.records.last().deleted)
        assertEquals(4, db.all().size, "export skips tombstones")
    }

    @Test fun emptyPullRevealsRestoredServer() {
        val db = db()
        db.push(listOf(rec("a", 1, "a")))
        assertEquals(1, db.pull(500, 10).maxSeq, "cursor ahead of server comes back lower")
    }

    @Test fun backupKeepsNewestCopies() {
        val db = db()
        db.push(listOf(rec("a", 1, "a")))
        val dir = Files.createTempDirectory("bk").toFile()
        (1..4).forEach { db.backup(dir, keep = 2, today = LocalDate.of(2026, 12, it)) }
        assertEquals(listOf("tend-2026-12-03.db", "tend-2026-12-04.db"), dir.list()!!.sorted())
        assertEquals(1, Db(File(dir, "tend-2026-12-04.db").path).all().size)
    }
}

class ApiTest {
    private fun cfg(devNoAuth: Boolean = true) = Config(
        dbPath = Files.createTempDirectory("tend").resolve("t.db").toString(),
        devNoAuth = devNoAuth,
        accessTeamDomain = if (devNoAuth) null else "example.cloudflareaccess.com",
        accessAud = if (devNoAuth) null else "aud",
        webDir = "/nonexistent",
    )

    @Test fun pushThenPull() = testApplication {
        application { tend(cfg()) }
        val body = TendJson.encodeToString(PushRequest.serializer(), PushRequest(listOf(
            SyncRecord(Kind.TASK, "x", 1, data = encodeData(Task(title = "z telefonu", createdAt = 1))),
        )))
        val push = client.post("/api/sync/push") { contentType(ContentType.Application.Json); setBody(body) }
        assertEquals(PushResponse(1, 1), TendJson.decodeFromString(PushResponse.serializer(), push.bodyAsText()))
        val pull = TendJson.decodeFromString(PullResponse.serializer(), client.get("/api/sync/pull?since=0").bodyAsText())
        assertEquals("x", pull.records.single().id)
    }

    @Test fun parseEndpointUsesSharedParser() = testApplication {
        application { tend(cfg()) }
        val res = client.post("/api/parse?today=2026-12-08") { contentType(ContentType.Application.Json); setBody("""{"text":"kupić mleko jutro p1"}""") }
        val parsed = TendJson.decodeFromString(ParsedTask.serializer(), res.bodyAsText())
        assertEquals("kupić mleko", parsed.title); assertEquals("2026-12-09", parsed.plannedDate); assertEquals(1, parsed.priority)
    }

    @Test fun balanceUnconfigured() = testApplication {
        application { tend(cfg()) }
        assertTrue(client.get("/api/balance").bodyAsText().contains("unconfigured"))
    }

    @Test fun accessTokenRequired() = testApplication {
        application { tend(cfg(devNoAuth = false)) }
        assertEquals(HttpStatusCode.Unauthorized, client.get("/api/sync/pull").status)
        assertEquals(HttpStatusCode.Unauthorized, client.get("/api/sync/pull") { header("Cf-Access-Jwt-Assertion", "not-a-jwt") }.status)
        assertEquals(HttpStatusCode.OK, client.get("/healthz").status)
    }

    @Test fun refusesToStartWithoutAuthConfig() {
        assertFailsWith<IllegalArgumentException> {
            testApplication { application { tend(cfg().copy(devNoAuth = false)) }; client.get("/healthz") }
        }
    }
}

class WebTest {
    private fun cfg(dir: File) = Config(dbPath = Files.createTempDirectory("tend").resolve("t.db").toString(), devNoAuth = true, webDir = dir.path)

    @Test fun onlyPublicAddresses() {
        listOf("127.0.0.1", "10.0.0.5", "192.168.1.1", "172.16.3.4", "169.254.169.254", "100.64.0.1", "0.0.0.0", "224.0.0.1", "198.18.0.1", "::1", "::", "fd00::1", "fe80::1", "::ffff:10.0.0.5", "64:ff9b::a00:5", "2002:a00:5::1")
            .forEach { assertTrue(!isPublic(InetAddress.getByName(it)), it) }
        listOf("1.1.1.1", "100.128.0.1", "172.32.0.1", "2606:4700:4700::1111").forEach { assertTrue(isPublic(InetAddress.getByName(it)), it) }
    }

    /** A shop on this very machine: refused as it is, read once the rule allows it. */
    @Test fun readsAShopButNothingAtHome() = runBlocking {
        val shop = com.sun.net.httpserver.HttpServer.create(java.net.InetSocketAddress("127.0.0.1", 0), 0)
        var asked = 0
        shop.createContext("/item") { x -> asked++; val page = "<title>Lampka | Sklep</title><meta property=\"product:price:amount\" content=\"129.00\">".toByteArray(); x.sendResponseHeaders(200, page.size.toLong()); x.responseBody.use { it.write(page) } }
        shop.start()
        try {
            val port = shop.address.port
            for (host in listOf("127.0.0.1", "localhost", "[::ffff:127.0.0.1]")) assertEquals(null, Web().preview("http://$host:$port/item"), host)
            assertEquals(null, Web().preview("file:///etc/hostname"))
            assertEquals(0, asked)
            assertEquals(LinkPreview("Lampka | Sklep", null, 12_900, null), Web { true }.preview("http://127.0.0.1:$port/item"))
        } finally { shop.stop(0) }
    }

    @Test fun servesThePageWithItsRules() = testApplication {
        val dir = Files.createTempDirectory("site").toFile()
        File(dir, "index.html").writeText("<p>Tend</p>"); File(dir, "assets").mkdir(); File(dir, "assets/a-1.js").writeText("1")
        application { tend(cfg(dir)) }
        val page = client.get("/")
        assertEquals("<p>Tend</p>", page.bodyAsText())
        assertEquals("no-cache", page.headers["Cache-Control"])
        assertTrue(page.headers["Content-Security-Policy"]!!.contains("frame-ancestors 'none'"))
        assertTrue(client.get("/assets/a-1.js").headers["Cache-Control"]!!.contains("immutable"))
    }

    @Test fun eventsTellWhenSomethingChanged() = testApplication {
        val db = Db(Files.createTempDirectory("tend").resolve("t.db").toString())
        application { tend(cfg(File("/nonexistent")), db) }
        client.prepareGet("/api/events").execute { res ->
            assertEquals("text/event-stream", res.headers["Content-Type"]!!.substringBefore(';'))
            val lines = res.bodyAsChannel()
            assertEquals("data: 0", lines.readLine()); lines.readLine()
            db.push(listOf(SyncRecord(Kind.TASK, "a", 1, data = encodeData(Task(title = "a", createdAt = 1)))))
            assertEquals("data: 1", lines.readLine())
        }
    }
}

/** Home Assistant played by a test server; every name and subject here is made up. */
class HomeAssistantTest {
    private fun lesson(day: String, start: String, end: String, subject: String, description: String = "A. Nauczyciel") =
        """{"summary":"$subject","description":"$description","location":"12","start":{"dateTime":"${day}T$start:00+01:00"},"end":{"dateTime":"${day}T$end:00+01:00"}}"""

    private val timetable = "[" + listOf(
        lesson("2026-12-21", "08:20", "09:05", "matematyka (zastępstwo)", "B. Nauczyciel\\nZastępstwo za: Fizyka, C. Nauczyciel"),
        lesson("2026-12-21", "07:30", "08:15", "plastyka (odwołane)"),
        lesson("2026-12-21", "09:15", "10:00", "Język obcy", "A. Nauczyciel\\nKartkówka: słówka"),
        // PE is left out, so the day ends at 10:00.
        lesson("2026-12-21", "10:10", "10:55", "Wychowanie fizyczne"),
        lesson("2026-12-21", "11:10", "11:55", "wf (zastępstwo)"),
    ).joinToString(",") + "]"
    private val agenda = """[
        {"summary":"[kartkówka] Język obcy: słówka z rozdz","description":"09:15 · słówka z rozdziału: dom","start":{"date":"2026-12-21"}},
        {"summary":"[kartkówka] Język obcy: słówka z rozdz","description":"10:10 · słówka z rozdziału: dom","start":{"date":"2026-12-21"}},
        {"summary":"[wycieczka] Muzeum","start":{"date":"2026-12-22"}}]"""
    private val wake = """{"state":"ready","attributes":{"plans":[{"date":"2026-12-22","start":"2026-12-22T05:55:00+01:00"}]}}"""

    private val config = Config(haUrl = "", haToken = "t", haTimetable = "calendar.lessons", haAgenda = "calendar.tests", haWake = "sensor.wake")
    private val today = LocalDate.of(2026, 12, 21)

    @Test fun readsLessonsTestsAndWakeUps() = testApplication {
        routing {
            get("/api/calendars/calendar.lessons") {
                assertEquals("Bearer t", call.request.headers["Authorization"])
                assertEquals("2026-12-14T00:00:00Z", call.request.queryParameters["start"])
                call.respondText(timetable)
            }
            get("/api/calendars/calendar.tests") { call.respondText(agenda) }
            get("/api/states/sensor.wake") { call.respondText(wake) }
        }
        val feed = HomeAssistant(client, config).day(1_000_000, today)
        assertEquals("ok", feed.status)
        assertEquals(
            listOf(
                Lesson("07:30", "08:15", "Plastyka", "12", LessonChange.CANCELLED),
                Lesson("08:20", "09:05", "Matematyka", "12", LessonChange.SUBSTITUTION),
                Lesson("09:15", "10:00", "Język obcy", "12", test = "Kartkówka: słówka"),
            ),
            feed.school.single().lessons,
        )
        assertEquals(listOf(Exam("2026-12-21", "kartkówka", "Język obcy", "słówka z rozdziału: dom", "09:15")), feed.exams)
        assertEquals(mapOf("2026-12-22" to "05:55"), feed.wakes)
    }

    @Test fun keepsTheLastGoodAnswerAsStaleAndDoesNotHammer() = testApplication {
        var up = true
        var asked = 0
        routing {
            get("/api/calendars/calendar.lessons") { asked++; if (up) call.respondText(timetable) else call.respond(HttpStatusCode.BadGateway) }
        }
        val home = HomeAssistant(client, config.copy(haAgenda = "", haWake = ""))
        val good = home.day(1_000_000, today)
        up = false
        assertEquals(good, home.day(1_000_000 + 60_000, today), "within five minutes nothing is asked again")
        assertEquals(1, asked)
        val stale = home.day(1_000_000 + 6 * 60_000, today)
        assertEquals("stale", stale.status)
        assertEquals(good.school, stale.school)
        assertEquals(1_000_000, stale.fetchedAt)
    }

    @Test fun offByDefaultAndHonestAboutErrors() = testApplication {
        assertEquals(DayFeed("unconfigured"), HomeAssistant(client, Config()).day())
        assertEquals("error", HomeAssistant(client, config).day(1_000_000, today).status)
    }
}
