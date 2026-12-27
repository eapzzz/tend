package tend.server.cash

import java.io.File
import java.sql.Connection
import java.sql.DriverManager
import java.sql.PreparedStatement
import java.sql.ResultSet
import tend.core.TendJson
import tend.core.cash.CashPoint

/** Machines with numbered changes, footpath tiles, plans of malls and small notes. A cache: deleting the file loses nothing that cannot be loaded again. */
class CashDb(path: String) {
    private val conn: Connection
    private var last: Long

    /** Numbers begin at the moment the file was made, so a phone can tell a rebuilt list from the one it knows. */
    val start: Long

    init {
        if (path != ":memory:") File(path).absoluteFile.parentFile?.mkdirs()
        conn = DriverManager.getConnection("jdbc:sqlite:$path")
        conn.createStatement().use {
            it.execute("PRAGMA journal_mode=WAL")
            it.execute("PRAGMA busy_timeout=5000")
            it.execute("CREATE TABLE IF NOT EXISTS points (id TEXT PRIMARY KEY, seq INTEGER NOT NULL, gone INTEGER NOT NULL, missing_since INTEGER, data TEXT NOT NULL)")
            it.execute("CREATE INDEX IF NOT EXISTS points_seq ON points(seq)")
            it.execute("CREATE TABLE IF NOT EXISTS tiles (x INTEGER, y INTEGER, at INTEGER NOT NULL, data BLOB NOT NULL, PRIMARY KEY (x, y))")
            it.execute("CREATE TABLE IF NOT EXISTS plans (id INTEGER PRIMARY KEY, at INTEGER NOT NULL, data BLOB NOT NULL)")
            it.execute("CREATE TABLE IF NOT EXISTS addresses (key TEXT PRIMARY KEY, data TEXT NOT NULL)")
            it.execute("CREATE TABLE IF NOT EXISTS kv (key TEXT PRIMARY KEY, value TEXT NOT NULL)")
        }
        start = get("start")?.toLong() ?: (System.currentTimeMillis() / 1000).also { set("start", it.toString()) }
        last = maxOf(start, query("SELECT COALESCE(MAX(seq), 0) FROM points") { it.getLong(1) }.single())
    }

    @Synchronized fun seq(): Long = last

    data class Applied(val added: Int, val changed: Int, val gone: Int)

    /**
     * Makes [points] the current set. A machine that is no longer in it goes away only when it
     * was already missing [patience] ago: one odd load must not remove anything.
     */
    @Synchronized
    fun apply(points: List<CashPoint>, now: Long, patience: Long = 12 * 3_600_000L): Applied {
        class Row(val gone: Boolean, val missing: Long?, val data: String)
        val old = query("SELECT id, gone, missing_since, data FROM points") {
            it.getString(1) to Row(it.getInt(2) == 1, it.getLong(3).takeUnless { _ -> it.wasNull() }, it.getString(4))
        }.toMap()
        var added = 0; var changed = 0; var gone = 0
        transaction {
            conn.prepareStatement("INSERT OR REPLACE INTO points (id, seq, gone, missing_since, data) VALUES (?, ?, 0, NULL, ?)").use { put ->
                for (p in points) {
                    val data = TendJson.encodeToString(p)
                    val was = old[p.id]
                    when {
                        was == null || was.gone -> added++
                        was.data != data -> changed++
                        was.missing != null -> { update("UPDATE points SET missing_since = NULL WHERE id = ?", p.id); continue }
                        else -> continue
                    }
                    put.setString(1, p.id); put.setLong(2, ++last); put.setString(3, data); put.executeUpdate()
                }
            }
            val here = points.mapTo(HashSet()) { it.id }
            for ((id, was) in old) if (!was.gone && id !in here) when {
                was.missing == null -> update("UPDATE points SET missing_since = ? WHERE id = ?", now, id)
                now - was.missing >= patience -> { update("UPDATE points SET gone = 1, seq = ? WHERE id = ?", ++last, id); gone++ }
            }
        }
        return Applied(added, changed, gone)
    }

    class Page(val points: List<CashPoint>, val gone: List<String>, val seq: Long, val hasMore: Boolean)

    /** Changes after [since]; from the very start only what exists. */
    @Synchronized
    fun page(since: Long, limit: Int): Page {
        val rows = query("SELECT id, seq, gone, data FROM points WHERE seq > ? ${if (since == 0L) "AND gone = 0" else ""} ORDER BY seq LIMIT ?", since, limit + 1) {
            Triple(it.getLong(2), it.getString(1).takeIf { _ -> it.getInt(3) == 1 }, it.getString(4))
        }
        val page = rows.take(limit)
        val more = rows.size > limit
        return Page(
            page.filter { it.second == null }.map { TendJson.decodeFromString<CashPoint>(it.third) },
            page.mapNotNull { it.second },
            if (more) page.last().first else last,
            more,
        )
    }

    @Synchronized fun get(key: String): String? = query("SELECT value FROM kv WHERE key = ?", key) { it.getString(1) }.singleOrNull()
    @Synchronized fun set(key: String, value: String) { update("INSERT OR REPLACE INTO kv (key, value) VALUES (?, ?)", key, value) }

    @Synchronized fun tile(x: Int, y: Int): Pair<Long, ByteArray>? = query("SELECT at, data FROM tiles WHERE x = ? AND y = ?", x, y) { it.getLong(1) to it.getBytes(2) }.singleOrNull()
    @Synchronized fun setTile(x: Int, y: Int, at: Long, data: ByteArray) { update("INSERT OR REPLACE INTO tiles (x, y, at, data) VALUES (?, ?, ?, ?)", x, y, at, data) }

    @Synchronized fun plan(id: Long): Pair<Long, ByteArray>? = query("SELECT at, data FROM plans WHERE id = ?", id) { it.getLong(1) to it.getBytes(2) }.singleOrNull()
    @Synchronized fun setPlan(id: Long, at: Long, data: ByteArray) { update("INSERT OR REPLACE INTO plans (id, at, data) VALUES (?, ?, ?)", id, at, data) }

    /** What the register of addresses said, for good: houses do not move. Empty when it does not know one. */
    @Synchronized fun addresses(): Map<String, List<List<Double>>> = query("SELECT key, data FROM addresses") { it.getString(1) to TendJson.decodeFromString<List<List<Double>>>(it.getString(2)) }.toMap()
    @Synchronized fun setAddress(key: String, at: List<List<Double>>) { update("INSERT OR REPLACE INTO addresses (key, data) VALUES (?, ?)", key, TendJson.encodeToString(at)) }

    private fun PreparedStatement.bind(args: Array<out Any>) = args.forEachIndexed { i, a -> setObject(i + 1, a) }
    private fun update(sql: String, vararg args: Any) = conn.prepareStatement(sql).use { it.bind(args); it.executeUpdate() }
    private fun <T> query(sql: String, vararg args: Any, read: (ResultSet) -> T): List<T> = conn.prepareStatement(sql).use { st ->
        st.bind(args)
        st.executeQuery().use { rs -> buildList { while (rs.next()) add(read(rs)) } }
    }

    private inline fun transaction(block: () -> Unit) {
        conn.autoCommit = false
        val before = last
        try { block(); conn.commit() } catch (e: Throwable) { conn.rollback(); last = before; throw e } finally { conn.autoCommit = true }
    }
}
