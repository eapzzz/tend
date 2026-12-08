package tend.server

import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.server.testing.testApplication
import java.io.File
import java.nio.file.Files
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue
import tend.core.Kind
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
