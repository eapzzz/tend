package tend.server

import java.io.File
import java.sql.Connection
import java.sql.DriverManager
import java.time.LocalDate
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.json.JsonObject
import tend.core.PullResponse
import tend.core.SyncRecord
import tend.core.TendJson
import tend.core.wins

/** One SQLite file, one connection, serialized access: plenty for a single owner. */
class Db(path: String) {
    private val conn: Connection
    private var maxSeq: Long

    init {
        File(path).absoluteFile.parentFile?.mkdirs()
        conn = DriverManager.getConnection("jdbc:sqlite:$path")
        conn.createStatement().use {
            it.execute("PRAGMA journal_mode=WAL")
            it.execute("PRAGMA busy_timeout=5000")
            it.execute(
                """CREATE TABLE IF NOT EXISTS records (
                    kind TEXT NOT NULL, id TEXT NOT NULL, updated_at INTEGER NOT NULL,
                    deleted INTEGER NOT NULL, seq INTEGER NOT NULL, data TEXT NOT NULL,
                    PRIMARY KEY (kind, id))""",
            )
            it.execute("CREATE INDEX IF NOT EXISTS records_seq ON records(seq)")
            it.execute("CREATE TABLE IF NOT EXISTS kv (key TEXT PRIMARY KEY, value TEXT NOT NULL)")
        }
        maxSeq = conn.createStatement().use { s -> s.executeQuery("SELECT COALESCE(MAX(seq), 0) FROM records").use { it.next(); it.getLong(1) } }
    }

    private val latest = MutableStateFlow(maxSeq)
    /** The newest seq that is safely stored, for whoever waits for changes. */
    val changes: StateFlow<Long> = latest.asStateFlow()

    /** Last write wins per record; returns how many records were stored. */
    @Synchronized
    fun push(records: List<SyncRecord>): Int {
        var accepted = 0
        transaction {
            conn.prepareStatement("SELECT updated_at FROM records WHERE kind = ? AND id = ?").use { select ->
                conn.prepareStatement(
                    "INSERT OR REPLACE INTO records (kind, id, updated_at, deleted, seq, data) VALUES (?, ?, ?, ?, ?, ?)",
                ).use { upsert ->
                    for (r in records) {
                        select.setString(1, r.kind); select.setString(2, r.id)
                        val stored = select.executeQuery().use { if (it.next()) it.getLong(1) else null }
                        if (!wins(r.updatedAt, stored)) continue
                        upsert.setString(1, r.kind); upsert.setString(2, r.id); upsert.setLong(3, r.updatedAt)
                        upsert.setInt(4, if (r.deleted) 1 else 0); upsert.setLong(5, ++maxSeq)
                        upsert.setString(6, r.data.toString())
                        upsert.executeUpdate()
                        accepted++
                    }
                }
            }
        }
        latest.value = maxSeq
        return accepted
    }

    @Synchronized
    fun maxSeq(): Long = maxSeq

    @Synchronized
    fun pull(since: Long, limit: Int): PullResponse {
        val records = query("SELECT * FROM records WHERE seq > ? ORDER BY seq LIMIT ?", since, limit + 1)
        val page = records.take(limit)
        // maxSeq below the client's cursor tells it the server was restored and it must resync from 0.
        return PullResponse(page, page.lastOrNull()?.seq ?: maxSeq, records.size > limit)
    }

    @Synchronized
    fun all(kind: String? = null, includeDeleted: Boolean = false): List<SyncRecord> {
        val where = buildList {
            if (kind != null) add("kind = ?")
            if (!includeDeleted) add("deleted = 0")
        }.joinToString(" AND ").let { if (it.isEmpty()) "" else "WHERE $it" }
        return query("SELECT * FROM records $where ORDER BY seq", *listOfNotNull(kind).toTypedArray())
    }

    @Synchronized
    fun get(key: String): String? = conn.prepareStatement("SELECT value FROM kv WHERE key = ?").use { st ->
        st.setString(1, key)
        st.executeQuery().use { if (it.next()) it.getString(1) else null }
    }

    @Synchronized
    fun set(key: String, value: String) = conn.prepareStatement("INSERT OR REPLACE INTO kv (key, value) VALUES (?, ?)").use {
        it.setString(1, key); it.setString(2, value); it.executeUpdate()
    }

    /** Consistent online copy; keeps the newest [keep] files. */
    @Synchronized
    fun backup(dir: File, keep: Int = 14, today: LocalDate = LocalDate.now()): File {
        dir.mkdirs()
        val target = File(dir, "tend-$today.db")
        target.delete()
        conn.createStatement().use { it.execute("VACUUM INTO '${target.absolutePath.replace("'", "''")}'") }
        dir.listFiles { f -> f.name.matches(Regex("tend-\\d{4}-\\d{2}-\\d{2}\\.db")) }
            ?.sortedByDescending { it.name }?.drop(keep)?.forEach { it.delete() }
        return target
    }

    private fun query(sql: String, vararg args: Any): List<SyncRecord> = conn.prepareStatement(sql).use { st ->
        args.forEachIndexed { i, a -> st.setObject(i + 1, a) }
        st.executeQuery().use { rs ->
            buildList {
                while (rs.next()) add(
                    SyncRecord(
                        kind = rs.getString("kind"), id = rs.getString("id"), updatedAt = rs.getLong("updated_at"),
                        deleted = rs.getInt("deleted") == 1, seq = rs.getLong("seq"),
                        data = TendJson.parseToJsonElement(rs.getString("data")) as JsonObject,
                    ),
                )
            }
        }
    }

    private inline fun transaction(block: () -> Unit) {
        conn.autoCommit = false
        try {
            block()
            conn.commit()
        } catch (e: Throwable) {
            conn.rollback()
            throw e
        } finally {
            conn.autoCommit = true
        }
    }
}
